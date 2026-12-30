![Elib banner](https://raw.githubusercontent.com/Elpu7/Elib/refs/heads/master/common/src/main/resources/assets/elib/elib_banner.png)

<p align="center">
  <img alt="Fabric supported" height="56" src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/supported/fabric_vector.svg">
  <img alt="NeoForge supported" height="56" src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/supported/neoforge_vector.svg">
  <img alt="Quilt supported" height="56" src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/supported/quilt_vector.svg">
</p>

<p align="center">
  <a href="https://github.com/Elpu7/Elib/actions/workflows/ci.yml"><img alt="CI status" src="https://github.com/Elpu7/Elib/actions/workflows/ci.yml/badge.svg"></a>
</p>

Elib is a tiny client-side configuration library for mods. Used specifically in my (Elpu's) mods.

## Features

- Shared configuration tools for Minecraft mods
- Quick access from Minecraft’s Options menu
- ModMenu support
- Centralized translations for supported mods, with 20 languages
- Elib also provides some QoL features (configurable):
  - **Fog** has separate visibility controls for distance, environment, water, lava, and powder snow.
  - **Effects** lets you hide the visuals from Darkness and the carved pumpkin mask.
- Client-side only

## Requirements

### Fabric

- [Fabric API](https://modrinth.com/mod/fabric-api)
- [Mod Menu](https://modrinth.com/mod/modmenu) (optional)

### NeoForge

- None

### Quilt

- [Mod Menu](https://modrinth.com/mod/modmenu) (optional)

## For Developers
See [the documentation](https://github.com/Elpu7/Elib/wiki)

### Testing with Easy Freecam and PieChart

Keep the three checkouts next to one another as `Elib`, `Easy-freecam` and `PieChart`. From Elib, run `./gradlew :fabric:runClient -PwithCompanionMods`. Use `:quilt:runClient` or `:neoforge:runClient` for the other loaders.

Gradle builds the matching local JARs and loads them together with Elib. If the run's `mods` folder contains manually installed copies of these mods, move those copies out before running.

### Publishing to Maven

Set `Elpu7Username` and `Elpu7Password` in the Elib checkout’s ignored `maven.local.properties` file. Use your Maven publishing token as the password and restrict the file to your account with `chmod 600 maven.local.properties`.

Run `./gradlew --no-daemon build publishAllPublicationsToElpu7Repository` from the Elib checkout. The `ELPU7_MAVEN_USER` and `ELPU7_MAVEN_TOKEN` environment variables can still supply credentials for a single session. Local `file:` staging requires no credentials.

## Verifying JAR provenance

GitHub provides attestations for JARs from successful default-branch CI pushes and Modrinth publish runs. Sign in with `gh auth login`, then verify the downloaded JAR with the [GitHub CLI](https://cli.github.com/manual/gh_attestation_verify). Extract the JAR first if you downloaded a CI artifact ZIP.

```sh
gh attestation verify path/to/elib.jar --repo Elpu7/Elib
```

Add `--source-digest COMMIT_SHA` to check a specific commit. Use `--signer-workflow Elpu7/Elib/.github/workflows/release.yml` to require the Modrinth release workflow, or use `ci.yml` in the same path for a CI artifact.

## For Developers
See [the documentation](https://github.com/Elpu7/Elib/wiki)

### Testing with Easy Freecam and PieChart

Keep the three checkouts next to one another as `Elib`, `Easy-freecam` and `PieChart`. From Elib, run `./gradlew :fabric:runClient -PwithCompanionMods`. Use `:quilt:runClient` or `:neoforge:runClient` for the other loaders.

Gradle builds the matching local JARs and loads them together with Elib. If the run's `mods` folder contains manually installed copies of these mods, move those copies out before running.

### Publishing to Maven

Set `Elpu7Username` and `Elpu7Password` in the Elib checkout’s ignored `maven.local.properties` file. Use your Maven publishing token as the password and restrict the file to your account with `chmod 600 maven.local.properties`.

Run `./gradlew --no-daemon build publishAllPublicationsToElpu7Repository` from the Elib checkout. The `ELPU7_MAVEN_USER` and `ELPU7_MAVEN_TOKEN` environment variables can still supply credentials for a single session. Local `file:` staging requires no credentials.

## Branches and releases

| Branch | Minecraft | Modrinth |
| --- | --- | --- |
| `master` | Latest development target | Preview |
| `release/26.4.1` | 26.4.1 | Preview and publish |
| `release/26.4` | 26.4 | Preview and publish |
| `release/26.3` | 26.3 | Preview and publish |

Develop on `master` and port fixes to the matching release branches. CI runs
on branch pushes and pull requests. CodeQL also runs on pushes to the four
branches above. CI creates JAR attestations after a successful push to one of
these four branches in the canonical repository.

1. Run **Modrinth Release** in **preview** mode with the Minecraft version, loaders
   and changelog for the release. Preview makes public read requests.
2. On the matching release branch, select **publish** after the preview passes.
   The workflow checks the branch, Gradle version suffix and each selected JAR's
   Minecraft range. Select only loaders tested on that version. The current
   NeoForge JAR for the 26.4.1 line declares Minecraft 26.4, so use
   `release/26.4` for NeoForge 26.4 releases.
3. The publishing job verifies the validated JARs' GitHub attestations against the
   release workflow, commit and branch. Reruns verify existing releases and stop
   on conflicts.

Publish the matching Elib JAR and POM for each selected loader to the public Maven
repository manually before running Modrinth preview or publish.

In GitHub, restrict the `modrinth` Environment to the three exact release-branch
names above and store `MODRINTH_TOKEN` as an environment secret. Protect
`master` and the three release branches with required CI, actionlint, dependency
review and CodeQL checks, and block force pushes and branch deletion.
