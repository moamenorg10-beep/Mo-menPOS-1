#!/usr/bin/env python3
"""Condense Gradle/CI logs into a short list of the lines that matter (compiler errors, detekt, lint, spotless, test failures).

Used by .github/workflows/android.yml on failure: the digest is written to the job summary so it can be pasted as-is.

Usage: python3 scripts/ci_error_digest.py LOG [LOG ...] [--max-lines N]
"""

from __future__ import annotations

import re
import sys
from pathlib import Path
from typing import Iterable, List

MAX_LINES_DEFAULT = 120
PATTERNS = [
    re.compile(r"^e: "),  # Kotlin compiler error
    re.compile(r"\.kt:\d+(:\d+)?.*\[\w+\]\s*$"),  # detekt: File.kt:12:5: message [Rule]
    re.compile(r"^::error"),  # gate scripts
    re.compile(r"\bError:.*\[\w+\]"),  # Android lint
    re.compile(r"^\s*> Task .* FAILED"),
    re.compile(r"^\S+ > \S.* FAILED"),  # JUnit: Class > test FAILED
    re.compile(r"Execution failed for task"),
    re.compile(r"format violations|Run 'gradlew spotlessApply'"),  # spotless
]
CONTEXT_AFTER = {re.compile(r"^\* What went wrong:"): 3, re.compile(r"format violations"): 12}


def digest(lines: Iterable[str], max_lines: int = MAX_LINES_DEFAULT) -> List[str]:
    src = [l.rstrip("\n") for l in lines]
    out: List[str] = []
    seen = set()
    i = 0
    while i < len(src):
        line = src[i]
        keep = any(p.search(line) for p in PATTERNS) or any(p.search(line) for p in CONTEXT_AFTER)
        if keep:
            extra = max((n for p, n in CONTEXT_AFTER.items() if p.search(line)), default=0)
            for j in range(i, min(len(src), i + extra + 1)):
                text = src[j].strip()
                if text and text not in seen:
                    seen.add(text)
                    out.append(text[:300])
            i += extra
        i += 1
    if len(out) > max_lines:
        out = out[:max_lines] + [f"... ({len(out) - max_lines} more lines omitted)"]
    return out


def main(argv: List[str]) -> int:
    args = [a for a in argv if not a.startswith("--max-lines")]
    max_lines = MAX_LINES_DEFAULT
    for a in argv:
        if a.startswith("--max-lines="):
            max_lines = int(a.split("=", 1)[1])
    lines: List[str] = []
    for path in args:
        p = Path(path)
        if p.is_file():
            lines.extend(p.read_text(encoding="utf-8", errors="replace").splitlines())
    result = digest(lines, max_lines)
    if not result:
        print("No error lines found in the logs.")
        return 0
    print("\n".join(result))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
