"""Verify Elib's distributed translations against each owning mod's English catalog."""

import argparse
from collections import Counter
import json
from pathlib import Path
import re
import sys


LANG_ROOT = Path("common/src/main/resources/assets/elib")
FORMAT = re.compile(r"%(?:(\d+)\$)?([A-Za-z%]|$)")


def catalog(path):
    def unique(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError(f"{path}: duplicate key {key}")
            result[key] = value
        return result

    values = json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique)
    if not isinstance(values, dict) or not values:
        raise ValueError(f"{path}: expected a nonempty object")
    for key, value in values.items():
        if not isinstance(value, str) or not value.strip():
            raise ValueError(f"{path}: {key} must have nonempty text")
    return values


def format_arguments(value):
    arguments = Counter()
    implicit = 1
    for index, kind in FORMAT.findall(value):
        if kind == "%" and not index:
            continue
        if kind != "s" or (index and int(index) < 1):
            raise ValueError(f"unsupported Minecraft translation format in {value!r}")
        if index:
            arguments[int(index)] += 1
        else:
            arguments[implicit] += 1
            implicit += 1
    return arguments


def validate(reference, localized, code):
    if localized.keys() != reference.keys():
        missing = ", ".join(sorted(reference.keys() - localized.keys()))
        extra = ", ".join(sorted(localized.keys() - reference.keys()))
        raise ValueError(f"{code}: missing keys [{missing}]; extra keys [{extra}]")
    for key, english in reference.items():
        try:
            if format_arguments(english) != format_arguments(localized[key]):
                raise ValueError("format argument indexes differ from English")
        except ValueError as error:
            raise ValueError(f"{code}: {key}: {error}") from error


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--freecam", type=Path, required=True)
    parser.add_argument("--piechart", type=Path, required=True)
    args = parser.parse_args(argv)
    locales = {path.stem for path in (LANG_ROOT / "lang").glob("*.json")} - {"en_us"}
    try:
        for namespace, file in (("easy-freecam", args.freecam), ("piechart", args.piechart)):
            reference = catalog(file)
            directory = LANG_ROOT / "translations" / namespace
            if {path.stem for path in directory.glob("*.json")} != locales:
                raise ValueError(f"{namespace}: locale files must match Elib's non-English catalog")
            for locale in sorted(locales):
                validate(reference, catalog(directory / f"{locale}.json"), f"{namespace}/{locale}")
            print(f"{namespace}: verified {len(reference)} keys in {len(locales)} translations")
    except (OSError, ValueError) as error:
        print(error, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
