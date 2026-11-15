#!/usr/bin/env python3
"""File-length gate: every Kotlin file must stay within 500 lines.

Files that were already longer when the gate was introduced are recorded in
``config/quality/file-length-baseline.json`` with their current length. Such a file may shrink
but never grow, and any file that is not in the baseline must be <= 500 lines.
(The 60-line function limit is enforced by detekt ``LongMethod`` with its own baseline.)

Usage
  python3 scripts/check_file_length.py                    # check (CI)
  python3 scripts/check_file_length.py --update-baseline  # lock in improvements
"""

from __future__ import annotations

import argparse
import sys
from pathlib import Path
from typing import Dict, List

import quality_lib as q

MAX_LINES = 500
RULE = "max-file-lines"
BASELINE_FILE = q.BASELINE_DIR / "file-length-baseline.json"
BASELINE_ABOUT = (
    "Ratchet baseline for scripts/check_file_length.py: Kotlin files longer than 500 lines and their current length. "
    "A listed file may shrink but not grow. Regenerate with: python3 scripts/check_file_length.py --update-baseline"
)


def collect(root: Path) -> Dict[str, int]:
    return {src.rel: q.line_count(q.read_text(src.path)) for src in q.kotlin_sources(root)}


def run(root: Path, update: bool = False, allow_increase: bool = False) -> int:
    baseline_path = root / BASELINE_FILE
    lengths = collect(root)
    long_files = {path: n for path, n in lengths.items() if n > MAX_LINES}
    baseline = q.load_baseline(baseline_path).get(RULE, {})

    failures = 0
    for path, n in sorted(long_files.items()):
        allowed = baseline.get(path, MAX_LINES)
        if n > allowed:
            failures += 1
            reason = "new file" if path not in baseline else f"grew past its baseline of {allowed}"
            q.annotate("error", f"{n} lines ({reason}); the limit is {MAX_LINES}. Split the file instead of growing it.", path)

    stale: List[str] = []
    for path, allowed in sorted(baseline.items()):
        n = lengths.get(path)
        if n is None or n <= MAX_LINES or n < allowed:
            stale.append(path)
            if not update:
                now = "deleted" if n is None else f"{n} lines"
                q.annotate(
                    "warning",
                    f"baseline entry can be tightened ({allowed} -> {now}). "
                    "Run: python3 scripts/check_file_length.py --update-baseline",
                    path,
                )

    if update:
        if failures and not allow_increase:
            print("Refusing to raise the baseline: split the files above (or pass --allow-increase).", file=sys.stderr)
            return 1
        q.write_baseline(baseline_path, BASELINE_ABOUT, {RULE: long_files})
        print(f"Baseline written to {BASELINE_FILE} ({len(long_files)} file(s) over {MAX_LINES} lines).")
        return 0

    print(
        f"File length check: {len(long_files)} file(s) over {MAX_LINES} lines are baseline debt; "
        f"{failures} new violation(s); {len(stale)} baseline entr(y/ies) can be tightened."
    )
    return 1 if failures else 0


def main(argv: List[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--update-baseline", action="store_true", help="rewrite the baseline from the current state")
    parser.add_argument("--allow-increase", action="store_true", help="with --update-baseline, accept growth")
    parser.add_argument("--root", type=Path, default=q.ROOT, help=argparse.SUPPRESS)
    args = parser.parse_args(argv)
    return run(args.root.resolve(), update=args.update_baseline, allow_increase=args.allow_increase)


if __name__ == "__main__":
    sys.exit(main())
