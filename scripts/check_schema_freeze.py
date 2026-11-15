#!/usr/bin/env python3
"""Room schema freeze policy (plan 4.3).

Once a schema version is *frozen* its exported JSON (``app/schemas/<db>/<version>.json``) is immutable: the
sha256 is recorded in ``config/quality/schema-freeze.json`` and the check fails if the file changes. Any
schema change after the freeze therefore needs a NEW version + an explicit ``Migration``.

Rules
  frozen-schema-immutable   every frozen version has its JSON and the recorded sha256 still matches.
  migration-chain           for every frozen version v below the current version, a ``Migration(v, v+1)`` (or
                            ``MIGRATION_v_{v+1}``) exists in production sources.
  current-schema-exported   the JSON of the current ``@Database(version = N)`` is committed.
  no-destructive-fallback   ``fallbackToDestructiveMigration`` never appears in production sources.

Usage
  python3 scripts/check_schema_freeze.py            # check (CI)
  python3 scripts/check_schema_freeze.py --freeze   # record the current version's sha256 (do this at the freeze point)
"""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
from pathlib import Path
from typing import Dict, List

import quality_lib as q

FREEZE_FILE = q.BASELINE_DIR / "schema-freeze.json"
ABOUT = (
    "Frozen Room schema versions (plan 4.3): sha256 of app/schemas/<db>/<version>.json. A frozen version may never "
    "change; raise the database version and add a Migration instead. Record with: python3 scripts/check_schema_freeze.py --freeze"
)
DATABASE_FILE = Path("app/src/main/java/com/moamen/pos/data/AppDatabase.kt")
SCHEMAS_DIR = Path("app/schemas")
PRODUCTION_SRC = Path("app/src/main")


def sha256_of(path: Path) -> str:
    """Hash with LF line endings so a Windows checkout does not look like a schema change."""
    return hashlib.sha256(path.read_bytes().replace(b"\r\n", b"\n")).hexdigest()


def database_version(root: Path) -> int | None:
    text = (root / DATABASE_FILE).read_text(encoding="utf-8")
    match = re.search(r"@Database\((?:.|\n)*?\bversion\s*=\s*(\d+)", text)
    return int(match.group(1)) if match else None


def schema_files(root: Path) -> Dict[int, Path]:
    found: Dict[int, Path] = {}
    base = root / SCHEMAS_DIR
    if base.is_dir():
        for path in base.glob("*/*.json"):
            if path.stem.isdigit():
                found[int(path.stem)] = path
    return found


def production_text(root: Path) -> str:
    return "\n".join(p.read_text(encoding="utf-8") for p in sorted((root / PRODUCTION_SRC).rglob("*.kt")))


def load_frozen(root: Path) -> Dict[int, str]:
    path = root / FREEZE_FILE
    if not path.exists():
        return {}
    data = json.loads(path.read_text(encoding="utf-8"))
    return {int(k): v for k, v in data.get("frozen", {}).items()}


def check(root: Path) -> List[str]:
    """Return the list of violations (empty = OK)."""
    errors: List[str] = []
    current = database_version(root)
    files = schema_files(root)
    frozen = load_frozen(root)
    source = production_text(root)

    if current is None:
        return [f"{DATABASE_FILE}: cannot find @Database(version = N)"]
    if current not in files:
        errors.append(f"current-schema-exported: app/schemas/*/{current}.json is not committed (build once and commit it).")
    for version, expected in sorted(frozen.items()):
        path = files.get(version)
        if path is None:
            errors.append(f"frozen-schema-immutable: schema v{version} is frozen but its JSON is missing.")
        elif sha256_of(path) != expected:
            errors.append(
                f"frozen-schema-immutable: {path.relative_to(root).as_posix()} changed but v{version} is frozen. "
                f"Raise the database version to {version + 1} and add Migration({version}, {version + 1}) instead."
            )
    for version in sorted(frozen):
        if version < current:
            nxt = version + 1
            if not re.search(rf"Migration\(\s*{version}\s*,\s*{nxt}\s*\)|MIGRATION_{version}_{nxt}\b", source):
                errors.append(f"migration-chain: no Migration({version}, {nxt}) found although v{version} is frozen and the database is at v{current}.")
    if "fallbackToDestructiveMigration" in re.sub(r"//.*|/\*(?:.|\n)*?\*/", "", source):
        errors.append("no-destructive-fallback: fallbackToDestructiveMigration is forbidden (it silently wipes store data).")
    return errors


def freeze(root: Path) -> int:
    current = database_version(root)
    path = schema_files(root).get(current) if current is not None else None
    if path is None:
        print(f"Cannot freeze: schema JSON for v{current} is not committed.", file=sys.stderr)
        return 1
    frozen = load_frozen(root)
    frozen[current] = sha256_of(path)
    out = root / FREEZE_FILE
    out.write_text(
        json.dumps({"_about": ABOUT, "frozen": {str(k): v for k, v in sorted(frozen.items())}}, indent=2, ensure_ascii=False) + "\n",
        encoding="utf-8",
    )
    print(f"Frozen schema v{current} ({frozen[current][:12]}...) in {FREEZE_FILE}.")
    return 0


def main(argv: List[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--freeze", action="store_true", help="record the current schema version as frozen")
    parser.add_argument("--root", type=Path, default=q.ROOT, help=argparse.SUPPRESS)
    args = parser.parse_args(argv)
    root = args.root.resolve()
    if args.freeze:
        return freeze(root)
    errors = check(root)
    for message in errors:
        q.annotate("error", message)
    frozen = sorted(load_frozen(root))
    print(f"Schema freeze check: database v{database_version(root)}, frozen versions {frozen or 'none yet'}; {len(errors)} violation(s).")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
