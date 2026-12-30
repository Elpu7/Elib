"""Prepare and publish validated Elib releases from GitHub Actions."""

import argparse
from dataclasses import dataclass, field
import hashlib
import html
from io import BytesIO
import json
import os
from pathlib import Path
import re
import shutil
import sys
import time
from urllib.parse import quote
import xml.etree.ElementTree as ET
from zipfile import BadZipFile

from modrinth_api import FABRIC_API_ID, MOD_MENU_ID, PROJECT_ID, Modrinth, RequestError, fetch, version_id
from validate_jars import METADATA, RELEASE, VERSION, read_properties, validate_jar, validate_neo_minecraft_range


MAVEN_URL = "https://maven.elpu7.dev/releases"
MAVEN_GROUP = "dev.elpu7"
REPOSITORY = "Elpu7/Elib"
DEPENDENCIES = {
    "fabric": {FABRIC_API_ID: "required", MOD_MENU_ID: "optional"},
    "quilt": {MOD_MENU_ID: "optional"},
    "neoforge": {},
}
RELEASE_BRANCHES = {
    "refs/heads/release/26.4.1": "26.4.1",
    "refs/heads/release/26.4": "26.4",
    "refs/heads/release/26.3": "26.3",
}
CHECK_ERRORS = (ValueError, OSError, TypeError, KeyError, AttributeError, BadZipFile,
                RequestError, ET.ParseError)


@dataclass(frozen=True)
class Release:
    mode: str
    sha: str
    version: str
    minecraft: str
    channel: str
    changelog: str
    archive_name: str
    loaders: tuple

    @classmethod
    def from_env(cls, env, properties):
        mode = env["RELEASE_MODE"]
        if mode not in ("preview", "publish"):
            raise ValueError("Select preview or publish")
        branch_version = RELEASE_BRANCHES.get(env.get("GITHUB_REF"))
        if mode == "publish" and (
            env.get("GITHUB_EVENT_NAME") != "workflow_dispatch"
            or env.get("GITHUB_REPOSITORY", "").lower() != REPOSITORY.lower()
            or branch_version is None
        ):
            raise ValueError(f"Publishing requires a manual run on an approved release branch of {REPOSITORY}")
        if branch_version is not None and (
            properties["minecraft_version"] != branch_version
            or env["RELEASE_MINECRAFT"] != branch_version
            or not properties["mod_version"].endswith("+" + branch_version)
        ):
            raise ValueError(
                f"Release branch requires Minecraft {branch_version} in the build and release inputs "
                f"and mod version suffix +{branch_version}"
            )
        loaders = tuple(loader for loader in METADATA if env.get(f"RELEASE_{loader.upper()}") == "true")
        if not loaders:
            raise ValueError("Select at least one loader")
        if not re.fullmatch(VERSION, env["RELEASE_MINECRAFT"]):
            raise ValueError("Enter one Minecraft version")
        if env["RELEASE_CHANNEL"] not in ("release", "beta", "alpha"):
            raise ValueError("Select a release, beta or alpha channel")
        if not re.fullmatch(r"[a-f0-9]{40}", env["GITHUB_SHA"]):
            raise ValueError("Invalid source commit SHA")
        changelog = env["RELEASE_CHANGELOG"].replace("\r\n", "\n")
        return cls(mode, env["GITHUB_SHA"], properties["mod_version"], env["RELEASE_MINECRAFT"],
                   env["RELEASE_CHANNEL"], changelog if changelog.strip() else "",
                   properties["archives_base_name"], loaders)

    def filename(self, loader):
        return f"{self.archive_name}-{self.version}-{loader}.jar"

    def metadata(self, loader):
        return {
            "project_id": PROJECT_ID,
            "name": f"Elib {self.version}",
            "version_number": self.version,
            "version_type": self.channel,
            "game_versions": [self.minecraft],
            "loaders": [loader],
            "changelog": self.changelog,
            "status": "listed",
            "featured": False,
            "dependencies": [{"project_id": project, "dependency_type": kind}
                             for project, kind in DEPENDENCIES[loader].items()],
        }


@dataclass
class Target:
    loader: str
    path: Path
    restriction: str = ""
    sha256: str = ""
    sha512: str = ""
    maven: str = "Not checked"
    result: str = "Not checked"
    identifier: str = ""
    errors: list = field(default_factory=list)


def numeric_version(value):
    return tuple(map(int, value.split(".")))


def compare_numeric(left, right):
    width = max(len(left), len(right))
    left = left + (0,) * (width - len(left))
    right = right + (0,) * (width - len(right))
    return (left > right) - (left < right)


def allows_minecraft(loader, restriction, minecraft):
    if loader != "neoforge":
        if not restriction.startswith("~"):
            return restriction.removeprefix("=") == minecraft
        minimum = restriction[1:]
        if minimum == minecraft:
            return True
        if not all(re.fullmatch(RELEASE, value) for value in (minimum, minecraft)):
            return False
        current, lower = numeric_version(minecraft), numeric_version(minimum)
        return current[:2] == lower[:2] and compare_numeric(current, lower) >= 0

    validate_neo_minecraft_range(restriction)
    if not re.fullmatch(RELEASE, minecraft):
        return False
    current = numeric_version(minecraft)
    if "," not in restriction:
        return compare_numeric(current, numeric_version(restriction[1:-1])) == 0
    minimum, maximum = restriction[1:-1].split(",")
    if minimum:
        relation = compare_numeric(current, numeric_version(minimum))
        if relation < 0 or (relation == 0 and restriction.startswith("(")):
            return False
    if maximum:
        relation = compare_numeric(current, numeric_version(maximum))
        if relation > 0 or (relation == 0 and restriction.endswith(")")):
            return False
    return True


def verify_maven(release, loader, properties):
    artifact = f"{release.archive_name}-{loader}"
    coordinate = f"{MAVEN_GROUP}:{artifact}:{release.version}"
    version = quote(release.version, safe="")
    base = f"{MAVEN_URL}/{MAVEN_GROUP.replace('.', '/')}/{artifact}/{version}/{artifact}-{version}"
    pom = ET.fromstring(fetch(base + ".pom", label=f"Maven POM {coordinate}"))
    fields = ("groupId", "artifactId", "version")
    values = tuple(pom.findtext(f"{{*}}{field}") for field in fields)
    if values != (MAVEN_GROUP, artifact, release.version):
        raise ValueError(f"Maven POM does not describe {coordinate}")
    jar = fetch(base + ".jar", label=f"Maven JAR {coordinate}")
    validate_jar(BytesIO(jar), loader, properties)
    return coordinate


def dependency_keys(dependencies):
    return sorted((entry["project_id"] or "", entry.get("version_id") or "",
                   entry.get("file_name") or "", entry["dependency_type"])
                  for entry in dependencies)


def matching_file(release, target, version):
    expected = release.metadata(target.loader)
    for key, value in expected.items():
        if key == "dependencies":
            matches = dependency_keys(version[key]) == dependency_keys(value)
        elif key == "changelog":
            matches = not value or (version[key] or "").replace("\r\n", "\n") == value
        else:
            matches = version[key] == value
        if not matches:
            raise ValueError(f"Existing Modrinth version conflicts on {key}")
    files = version["files"]
    if len(files) != 1 or files[0]["primary"] is not True:
        raise ValueError("Expected exactly one primary Modrinth JAR")
    file = files[0]
    if file["filename"] != target.path.name or file["hashes"]["sha512"] != target.sha512:
        raise ValueError("Existing Modrinth JAR differs from the validated build")
    return file


def find_existing(release, target, api, versions):
    candidates = [version for version in versions if version["version_number"] == release.version
                  and target.loader in version["loaders"]]
    if len(candidates) > 1:
        raise ValueError("Multiple existing Modrinth versions match this release and loader")
    if candidates:
        version = candidates[0]
    else:
        version = api.version_by_hash(target.sha512)
        if version is None:
            return None
    if version["project_id"] != PROJECT_ID:
        raise ValueError("This JAR already belongs to a different Modrinth project")
    target.identifier = version_id(version)
    matching_file(release, target, version)
    return target.identifier


def record_error(errors, message):
    errors.append(" ".join(str(message).split()))


def preflight(release, properties, api, bundle=None):
    targets, errors = [], []
    try:
        if release.minecraft not in api.game_versions():
            errors.append(f"Minecraft {release.minecraft} is not registered on Modrinth")
        if "fabric" in release.loaders and not api.fabric_api_available(release.minecraft):
            errors.append(f"No listed Fabric API release for Minecraft {release.minecraft}")
    except CHECK_ERRORS as error:
        record_error(errors, error)
    try:
        versions = api.project_versions()
        if not isinstance(versions, list):
            raise ValueError("Invalid Modrinth version list")
    except CHECK_ERRORS as error:
        record_error(errors, error)
        versions = None

    for loader in release.loaders:
        directory = bundle if bundle is not None else Path(loader, "build", "libs")
        target = Target(loader, directory / release.filename(loader))
        targets.append(target)
        try:
            contents = target.path.read_bytes()
            target.sha256 = hashlib.sha256(contents).hexdigest()
            target.sha512 = hashlib.sha512(contents).hexdigest()
            target.restriction = validate_jar(BytesIO(contents), loader, properties)
            if not allows_minecraft(loader, target.restriction, release.minecraft):
                raise ValueError(f"Minecraft {release.minecraft} is outside the JAR range {target.restriction}")
        except CHECK_ERRORS as error:
            record_error(target.errors, error)
        try:
            target.maven = f"Available ({verify_maven(release, loader, properties)})"
        except CHECK_ERRORS as error:
            target.maven = "Unavailable or invalid"
            record_error(target.errors, error)
        if versions is not None and target.sha512:
            try:
                exists = find_existing(release, target, api, versions)
                target.result = "Already published" if exists else "Ready to upload"
            except CHECK_ERRORS as error:
                target.result = "Conflict or lookup failure"
                record_error(target.errors, error)
    return targets, errors


def manifest(release, targets):
    return {"commit": release.sha, "version": release.version, "minecraft": release.minecraft,
            "channel": release.channel, "changelog": release.changelog,
            "files": {target.loader: {"name": target.path.name, "sha256": target.sha256}
                      for target in targets}}


def save_bundle(release, targets, bundle):
    bundle.mkdir()
    for target in targets:
        shutil.copyfile(target.path, bundle / target.path.name)
    (bundle / "manifest.json").write_text(json.dumps(manifest(release, targets)), encoding="utf-8")


def verify_bundle(release, targets, bundle):
    actual = json.loads((bundle / "manifest.json").read_text(encoding="utf-8"))
    if actual != manifest(release, targets):
        raise ValueError("Artifact bundle differs from the prepared commit, inputs or validated JARs")
    expected = {"manifest.json", *(target.path.name for target in targets)}
    if {path.name for path in bundle.iterdir()} != expected:
        raise ValueError("Artifact bundle contains missing or unexpected files")


def verify_published(release, target, api, identifier):
    target.identifier = identifier
    version = api.version(identifier)
    if version_id(version) != identifier:
        raise ValueError("Modrinth returned the wrong version")
    file = matching_file(release, target, version)
    api.verify_download(file, target.sha256)


def reconcile_upload(release, target, api, original_error):
    # A missing read after a timeout does not prove the POST failed.
    # Poll the version list and hash lookup, then stop rather than repeat a POST.
    last_error = original_error
    for delay in (0, 1, 3):
        if delay:
            time.sleep(delay)
        try:
            identifier = find_existing(release, target, api, api.project_versions())
            if identifier:
                verify_published(release, target, api, identifier)
                return
        except RequestError as error:
            last_error = error
    raise RequestError(f"Upload result could not be verified ({last_error}). "
                       "Check Modrinth before running publish again.")


def publish(release, targets, api):
    for target in targets:
        if target.result == "Already published":
            continue
        try:
            try:
                identifier = api.create(release.metadata(target.loader), target.path)
                verify_published(release, target, api, identifier)
                target.result = "Published and verified"
            except RequestError as error:
                if error.status in (401, 403):
                    raise
                reconcile_upload(release, target, api, error)
                target.result = "Published and verified after API error"
        except CHECK_ERRORS as error:
            target.result = "Publication stopped"
            record_error(target.errors, error)
            break
    for target in targets:
        if target.result == "Ready to upload":
            target.result = "Not uploaded"


def summary(release, targets, errors, phase):
    lines = [f"## Elib Modrinth release {phase}", "",
             f"- **Project** [Elib](https://modrinth.com/mod/{PROJECT_ID})",
             f"- **Commit** {release.sha}", f"- **Mod version** {release.version}",
             f"- **Minecraft version** {release.minecraft}", f"- **Release type** {release.channel}",
             f"- **Selected loaders** {', '.join(release.loaders)}", "",
             "### Changelog", ""]
    lines.extend(["    " + line for line in release.changelog.splitlines()] or ["Managed manually in Modrinth."])
    lines.extend(["", "| Loader | JAR | Declared Minecraft range | SHA-256 | Maven | Modrinth dependencies | Result |",
                  "| --- | --- | --- | --- | --- | --- | --- |"])
    blocked = errors or any(target.errors for target in targets)
    for target in targets:
        dependencies = ", ".join(
            f"[{'Fabric API' if project == FABRIC_API_ID else 'Mod Menu'}]"
            f"(https://modrinth.com/mod/{project}) ({kind})"
            for project, kind in DEPENDENCIES[target.loader].items()) or "None"
        result = target.result
        if blocked and result == "Ready to upload":
            result = "Blocked"
        if target.identifier:
            result = f"[{result}](https://modrinth.com/mod/{PROJECT_ID}/version/{target.identifier})"
        lines.append(f"| {target.loader} | {target.path.name} | {target.restriction or '—'} | "
                     f"{target.sha256 or '—'} | {target.maven} | {dependencies} | {result} |")
    lines.extend(["", *(f"- {html.escape(error)}" for error in errors)])
    for target in targets:
        lines.extend(f"- **{target.loader}** {html.escape(error)}" for error in target.errors)
    return "\n".join(lines) + "\n"


def write_summary(text):
    if path := os.environ.get("GITHUB_STEP_SUMMARY"):
        with Path(path).open("a", encoding="utf-8") as file:
            file.write(text)
    else:
        print(text)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("phase", choices=("check", "prepare", "publish"))
    parser.add_argument("--bundle", type=Path)
    args = parser.parse_args()
    try:
        properties = read_properties()
        release = Release.from_env(os.environ, properties)
        if args.phase == "check":
            return 0
        if args.phase == "publish" and release.mode != "publish":
            raise ValueError("Publishing requires publish mode")
        if release.mode == "publish" and not args.bundle:
            raise ValueError("Publish mode requires an artifact bundle path")
        token = os.environ.get("MODRINTH_TOKEN") if args.phase == "publish" else None
        if args.phase == "publish":
            if not token:
                raise ValueError("MODRINTH_TOKEN is missing from the modrinth environment")
            if not re.fullmatch(r"[A-Za-z0-9._~-]+", token):
                raise ValueError("MODRINTH_TOKEN contains invalid characters")
        api = Modrinth(token)
        targets, errors = preflight(release, properties, api,
                                    bundle=args.bundle if args.phase == "publish" else None)
        if not errors and not any(target.errors for target in targets):
            try:
                if args.phase == "publish":
                    verify_bundle(release, targets, args.bundle)
                    publish(release, targets, api)
                elif release.mode == "publish":
                    save_bundle(release, targets, args.bundle)
            except CHECK_ERRORS as error:
                record_error(errors, error)
        write_summary(summary(release, targets, errors, "preview" if args.phase == "prepare" else "publish"))
        if errors or any(target.errors for target in targets):
            print("Release stopped. See the job summary for details.", file=sys.stderr)
            return 1
        return 0
    except CHECK_ERRORS as error:
        print(f"Release stopped: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
