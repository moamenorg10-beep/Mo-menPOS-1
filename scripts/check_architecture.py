#!/usr/bin/env python3
"""Architecture rules for the Kotlin sources (replaces the Konsist tests from the plan).

Rules
  package-matches-path   every ``package`` equals its folder (all modules, all source sets). Strict.
  ui-no-data-access      ``ui`` must not import ``data.dao.*`` / ``AppDatabase``. Ratchet.
  no-arabic-literals     no Arabic string literals in production Kotlin (use strings.xml). Ratchet.
  no-blocking-calls      no ``GlobalScope`` / ``runBlocking`` in production code. Ratchet.
  no-direct-log          no ``android.util.Log`` / ``println`` / ``printStackTrace`` in production code:
                         log through ``AppLog`` (plan 5). Ratchet, baseline is empty.

"Ratchet" means the existing violations are recorded per file in
``config/quality/architecture-baseline.json``: a file may reduce its count but never raise it,
and a file that is not in the baseline must have zero violations.

Usage
  python3 scripts/check_architecture.py                          # check (CI)
  python3 scripts/check_architecture.py --update-baseline        # lock in improvements
  python3 scripts/check_architecture.py --update-baseline --allow-increase   # accept debt (rare, review it!)
"""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path
from typing import Dict, List

import quality_lib as q

BASELINE_FILE = q.BASELINE_DIR / "architecture-baseline.json"
BASELINE_ABOUT = (
    "Ratchet baseline for scripts/check_architecture.py: violations per file that already existed. "
    "Counts may only go down. Regenerate with: python3 scripts/check_architecture.py --update-baseline"
)

UI_PREFIX = "app/src/main/java/com/moamen/pos/ui/"
DAO_PACKAGE = "com.moamen.pos.data.dao"
DAO_FQN = re.compile(r"\bcom\.moamen\.pos\.data\.dao\.")
APP_DATABASE = re.compile(r"\bAppDatabase\b")
BLOCKING = re.compile(r"\b(?:GlobalScope|runBlocking)\b")
APP_LOG_FILE = "app/src/main/java/com/moamen/pos/util/AppLog.kt"
ANDROID_LOG_IMPORT = re.compile(r"(?m)^\s*import\s+android\.util\.Log\b")
DIRECT_LOG = re.compile(
    r"\b(?:android\.util\.)?Log\.(?:v|d|i|w|e|wtf|println)\s*\("
    r"|(?<![\w.])println\s*\("
    r"|\.printStackTrace\s*\("
)

RULES = ("ui-no-data-access", "no-arabic-literals", "no-blocking-calls", "no-direct-log")

HINTS = {
    "ui-no-data-access": "UI code must go through a ViewModel/Repository, not Dao or AppDatabase (plan 3.3).",
    "no-arabic-literals": "Move the text to res/values/strings.xml and read it with stringResource() (plan 6.1).",
    "no-blocking-calls": "Use a suspend function or an injected CoroutineScope instead (plan 4.5).",
    "no-direct-log": "Log through com.moamen.pos.util.AppLog (AppLog.w/e/...), never android.util.Log or println (plan 5).",
}


def collect(root: Path):
    """Return ``(package_errors, counts_per_rule)`` for the repository at ``root``."""
    package_errors: List[str] = []
    counts: Dict[str, Dict[str, int]] = {rule: {} for rule in RULES}

    for src in q.kotlin_sources(root):
        code, literals = q.scan(q.read_text(src.path))

        # --- package-matches-path -------------------------------------------------------------
        expected = src.path.parent.relative_to(src.base).as_posix().replace("/", ".")
        actual = q.package_of(code)
        if actual != expected:
            package_errors.append(f"{src.rel}: expected package '{expected}', found '{actual or '<missing>'}'")

        # --- ui-no-data-access ----------------------------------------------------------------
        if src.rel.startswith(UI_PREFIX):
            hits = 0
            for imported in q.imports_of(code):
                if imported == DAO_PACKAGE or imported.startswith(DAO_PACKAGE + ".") or imported.endswith(".AppDatabase"):
                    hits += 1
            body = q.strip_imports(code)
            hits += len(DAO_FQN.findall(body))
            hits += len(APP_DATABASE.findall(body))
            if hits:
                counts["ui-no-data-access"][src.rel] = hits

        if src.is_production:
            # --- no-arabic-literals -----------------------------------------------------------
            arabic = sum(1 for lit in literals if q.has_arabic(lit))
            if arabic:
                counts["no-arabic-literals"][src.rel] = arabic

            # --- no-blocking-calls ------------------------------------------------------------
            blocking = len(BLOCKING.findall(q.strip_imports(code)))
            if blocking:
                counts["no-blocking-calls"][src.rel] = blocking

            # --- no-direct-log ----------------------------------------------------------------
            if src.rel != APP_LOG_FILE:
                direct = len(DIRECT_LOG.findall(code))
                if direct == 0 and ANDROID_LOG_IMPORT.search(code):
                    direct = 1
                if direct:
                    counts["no-direct-log"][src.rel] = direct

    return package_errors, counts


def run(root: Path, update: bool = False, allow_increase: bool = False) -> int:
    baseline_path = root / BASELINE_FILE
    package_errors, counts = collect(root)
    baseline = q.load_baseline(baseline_path)
    failed = False

    for message in package_errors:
        q.annotate("error", f"package-matches-path: {message}", message.split(":", 1)[0])
        failed = True

    regressions_total = 0
    for rule in RULES:
        regressions, improvements = q.compare(counts[rule], baseline.get(rule, {}))
        for path, current, allowed in regressions:
            regressions_total += 1
            q.annotate("error", f"{rule}: {current} violation(s), allowed {allowed}. {HINTS[rule]}", path)
        if not update:
            for path, current, allowed in improvements:
                q.annotate(
                    "warning",
                    f"{rule}: improved ({allowed} -> {current}). Lock it in: python3 scripts/check_architecture.py --update-baseline",
                    path,
                )

    if update:
        if package_errors:
            print("Refusing to update the baseline while package-matches-path has errors.", file=sys.stderr)
            return 1
        if regressions_total and not allow_increase:
            print(
                "Refusing to raise the baseline: fix the new violations above "
                "(or pass --allow-increase if you really accept new debt).",
                file=sys.stderr,
            )
            return 1
        q.write_baseline(baseline_path, BASELINE_ABOUT, counts)
        print(f"Baseline written to {BASELINE_FILE} ({', '.join(f'{r}={sum(counts[r].values())}' for r in RULES)}).")
        return 0

    summary = ", ".join(f"{rule}={sum(counts[rule].values())}" for rule in RULES)
    print(f"Architecture check: {summary} (baseline debt). New violations: {regressions_total}; package errors: {len(package_errors)}.")
    return 1 if failed or regressions_total else 0


def main(argv: List[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--update-baseline", action="store_true", help="rewrite the baseline from the current state")
    parser.add_argument("--allow-increase", action="store_true", help="with --update-baseline, accept new violations")
    parser.add_argument("--root", type=Path, default=q.ROOT, help=argparse.SUPPRESS)
    args = parser.parse_args(argv)
    return run(args.root.resolve(), update=args.update_baseline, allow_increase=args.allow_increase)


if __name__ == "__main__":
    sys.exit(main())
