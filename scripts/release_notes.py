#!/usr/bin/env python3
"""Extract the version-specific section of CHANGELOG.md for GitHub Releases."""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

SEMVER = re.compile(
    r"(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)(?:-[0-9A-Za-z.-]+)?(?:\+[0-9A-Za-z.-]+)?"
)


def extract_release_notes(changelog: str, tag: str) -> str:
    version = tag[1:] if tag.startswith("v") else tag
    if not SEMVER.fullmatch(version):
        raise ValueError(f"Release tag {tag!r} must use SemVer.")

    heading = re.compile(rf"^## \[{re.escape(version)}\](?:\s+-.*)?\s*$", re.MULTILINE)
    match = heading.search(changelog)
    if match is None:
        raise ValueError(f"CHANGELOG.md has no section for version {version}.")

    section_start = match.end()
    next_heading = re.search(r"^## ", changelog[section_start:], re.MULTILINE)
    section_end = section_start + next_heading.start() if next_heading else len(changelog)
    notes = changelog[section_start:section_end].strip()
    if not notes:
        raise ValueError(f"CHANGELOG.md section for version {version} is empty.")
    return notes


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("tag", help="SemVer release tag, with or without a leading v")
    parser.add_argument("changelog", type=Path, help="Path to CHANGELOG.md")
    args = parser.parse_args()

    try:
        print(extract_release_notes(args.changelog.read_text(encoding="utf-8"), args.tag))
    except (OSError, ValueError) as error:
        print(error, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
