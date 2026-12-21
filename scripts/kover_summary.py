#!/usr/bin/env python3
"""Turn the Kover XML report into a short markdown summary (job summary + PR comment).

Informational only: it always exits 0. The real gate is ``koverVerify`` (``minBound`` in the root
``build.gradle.kts``); this script just makes the number visible on every pull request and tells you
when the threshold can be raised (the "ratchet").

Usage
  python3 scripts/kover_summary.py build/reports/kover/report.xml \
      --threshold-from build.gradle.kts --out build/reports/kover/summary.md
"""

from __future__ import annotations

import argparse
import math
import os
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Dict, List, Optional, Tuple

MARKER = "<!-- kover-coverage-summary -->"
LABELS = (("LINE", "Lines"), ("BRANCH", "Branches"), ("INSTRUCTION", "Instructions"), ("METHOD", "Methods"), ("CLASS", "Classes"))


def read_counters(report: Path) -> Dict[str, Tuple[int, int]]:
    """Return ``{type: (covered, missed)}`` from the report-level counters."""
    root = ET.parse(report).getroot()
    return {c.get("type", ""): (int(c.get("covered", "0")), int(c.get("missed", "0"))) for c in root.findall("counter")}


def read_threshold(build_file: Optional[Path]) -> Optional[int]:
    if build_file is None or not build_file.is_file():
        return None
    m = re.search(r"minBound\(\s*(\d+)", build_file.read_text(encoding="utf-8"))
    return int(m.group(1)) if m else None


def percent(covered: int, missed: int) -> float:
    total = covered + missed
    return 100.0 * covered / total if total else 100.0


def build_summary(counters: Dict[str, Tuple[int, int]], threshold: Optional[int]) -> str:
    lines: List[str] = [MARKER, "### Test coverage (Kover)", "", "| Metric | Covered | Total | Coverage |", "| --- | ---: | ---: | ---: |"]
    for key, label in LABELS:
        if key in counters:
            covered, missed = counters[key]
            lines.append(f"| {label} | {covered} | {covered + missed} | {percent(covered, missed):.1f}% |")
    line_cov = percent(*counters["LINE"]) if "LINE" in counters else None
    if line_cov is not None and threshold is not None:
        verdict = "passes" if line_cov >= threshold else "is BELOW the gate"
        lines += ["", f"Gate: line coverage must be at least **{threshold}%**. Current **{line_cov:.1f}%** {verdict}."]
        if line_cov >= threshold + 2:
            lines.append(f"Ratchet: coverage has room, consider raising `minBound` in `build.gradle.kts` to {math.floor(line_cov) - 1}.")
    return "\n".join(lines) + "\n"


def main(argv: Optional[List[str]] = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("report", type=Path)
    parser.add_argument("--threshold-from", type=Path, default=None)
    parser.add_argument("--out", type=Path, default=None)
    args = parser.parse_args(argv)

    if not args.report.is_file():
        text = f"{MARKER}\n### Test coverage (Kover)\n\nNo coverage report was produced (a test or `koverVerify` failed first).\n"
    else:
        try:
            text = build_summary(read_counters(args.report), read_threshold(args.threshold_from))
        except (ET.ParseError, ValueError) as error:
            text = f"{MARKER}\n### Test coverage (Kover)\n\nThe coverage report could not be read: {error}\n"

    print(text)
    if args.out is not None:
        args.out.parent.mkdir(parents=True, exist_ok=True)
        args.out.write_text(text, encoding="utf-8")
    summary_file = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary_file:
        with open(summary_file, "a", encoding="utf-8") as handle:
            handle.write(text + "\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
