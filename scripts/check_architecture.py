#!/usr/bin/env python3
"""Architecture rules for the Kotlin sources (replaces the Konsist tests from the plan).

Rules
  package-matches-path   every ``package`` equals its folder (all modules, all source sets). Strict.
  ui-no-data-access      ``ui`` must not import ``data.dao.*`` / ``AppDatabase``. Ratchet.
  no-arabic-literals     no Arabic string literals in production Kotlin (use strings.xml). Ratchet.
  no-blocking-calls      no ``GlobalScope`` / ``runBlocking`` in production code. Ratchet.
  no-direct-log          no ``android.util.Log`` / ``println`` / ``printStackTrace`` in production code:
                         log through ``AppLog`` (plan 5). Ratchet, baseline is empty.
  no-direct-module-flags production code must not read an optional module's store switch
                         (``settings.enableRecipes``, ``settings.autoBackupEnabled``...) directly: ask
                         ``FeatureGate`` (Aronium gap plan, phase 0). The switch fields are taken from
                         ``FeatureGate.storeSwitch`` itself, so a new module is covered the moment it is
                         registered. ``FeatureGate`` and the preferences storage (``AppSettingsManager``)
                         are exempt. Ratchet.
  module-tables-registered
                         every Room table (``@Entity(tableName = ...)`` in production code) must appear exactly once
                         in ``FeatureCatalog``: in ``coreTables`` or in the ``tables = setOf(...)`` of the one optional
                         module that owns it, and the catalog may not list a table that has no entity (gap plan,
                         phase 0, step 7). Skipped when the catalog file is absent. Ratchet.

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

FEATURE_GATE_FILE = "app/src/main/java/com/moamen/pos/domain/feature/FeatureGate.kt"
FEATURE_CATALOG_FILE = "app/src/main/java/com/moamen/pos/domain/feature/FeatureCatalog.kt"
ENTITY_TABLE = re.compile(r"@Entity\s*\((.*?)\)\s*\n\s*(?:data\s+|internal\s+)?class", re.DOTALL)
ENTITY_TABLE_NAME = re.compile(r'tableName\s*=\s*"(\w+)"')
CATALOG_TABLE_SETS = re.compile(r"(?:\bcoreTables\s*:\s*Set<String>|\btables)\s*=\s*setOf\(([^)]*)\)")
STRING_LITERAL = re.compile(r'"([A-Za-z0-9_]+)"')
# طبقة التخزين تقرأ كل حقل وتكتبه في SharedPreferences بحكم عملها، فليست قراءة لمعرفة هل الوحدة تعمل.
MODULE_FLAG_STORAGE_FILE = "app/src/main/java/com/moamen/pos/util/AppSettingsManager.kt"
STORE_SWITCH_ARM = re.compile(r"FeatureId\.\w+\s*->\s*(\w+)\s*$", re.MULTILINE)

RULES = (
    "ui-no-data-access",
    "no-arabic-literals",
    "no-blocking-calls",
    "no-direct-log",
    "no-direct-module-flags",
    "module-tables-registered",
)

HINTS = {
    "ui-no-data-access": "UI code must go through a ViewModel/Repository, not Dao or AppDatabase (plan 3.3).",
    "no-arabic-literals": "Move the text to res/values/strings.xml and read it with stringResource() (plan 6.1).",
    "no-blocking-calls": "Use a suspend function or an injected CoroutineScope instead (plan 4.5).",
    "no-direct-log": "Log through com.moamen.pos.util.AppLog (AppLog.w/e/...), never android.util.Log or println (plan 5).",
    "no-direct-module-flags": "Ask FeatureGate (isOn/isVisible/access) instead of reading the module's store switch (gap plan, phase 0).",
    "module-tables-registered": (
        "Every Room table must be listed once in FeatureCatalog: in coreTables, or in tables = setOf(...) of the "
        "optional module that owns it (and no stale or duplicate entries) (gap plan, phase 0)."
    ),
}


def module_switch_pattern(root: Path):
    """Regex matching ``.<switchField>`` for every module switch, read from ``FeatureGate.storeSwitch``.

    Returns ``None`` when the gate file is absent (repositories without the feature registry).
    """
    path = root / FEATURE_GATE_FILE
    if not path.is_file():
        return None
    text = q.read_text(path)
    start = text.find("fun AppSettings.storeSwitch")
    if start < 0:
        return None
    end = text.find("/**", start)
    body = text[start : end if end > 0 else len(text)]
    fields = sorted({f for f in STORE_SWITCH_ARM.findall(body) if f != "syncLinked"})
    if not fields:
        return None
    return re.compile(r"\.(?:" + "|".join(fields) + r")\b")


def catalog_tables(root: Path):
    """Return the table names listed in ``FeatureCatalog`` (with repeats), or ``None`` when the file is absent."""
    path = root / FEATURE_CATALOG_FILE
    if not path.is_file():
        return None
    text = q.read_text(path)
    return [name for body in CATALOG_TABLE_SETS.findall(text) for name in STRING_LITERAL.findall(body)]


def entity_tables(text: str) -> List[str]:
    """Table names of every ``@Entity(tableName = "...")`` declared in ``text``."""
    names: List[str] = []
    for match in ENTITY_TABLE.finditer(text):
        name = ENTITY_TABLE_NAME.search(match.group(1))
        if name:
            names.append(name.group(1))
    return names


def check_module_tables(root: Path, entities: Dict[str, str]) -> Dict[str, int]:
    """Violations of ``module-tables-registered`` per file. ``entities`` maps table name -> declaring file."""
    registered = catalog_tables(root)
    if registered is None:
        return {}
    violations: Dict[str, int] = {}

    def add(path: str, count: int = 1) -> None:
        violations[path] = violations.get(path, 0) + count

    for table, path in entities.items():
        if table not in registered:
            add(path)
    seen: Dict[str, int] = {}
    for table in registered:
        seen[table] = seen.get(table, 0) + 1
    for table, times in seen.items():
        if table not in entities:
            add(FEATURE_CATALOG_FILE)
        elif times > 1:
            add(FEATURE_CATALOG_FILE, times - 1)
    return violations


def collect(root: Path):
    """Return ``(package_errors, counts_per_rule)`` for the repository at ``root``."""
    package_errors: List[str] = []
    counts: Dict[str, Dict[str, int]] = {rule: {} for rule in RULES}
    module_flags = module_switch_pattern(root)
    entities: Dict[str, str] = {}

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
            for table in entity_tables(q.read_text(src.path)):
                entities.setdefault(table, src.rel)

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

            # --- no-direct-module-flags -------------------------------------------------------
            if module_flags is not None and src.rel not in (FEATURE_GATE_FILE, MODULE_FLAG_STORAGE_FILE):
                flags = len(module_flags.findall(q.strip_imports(code)))
                if flags:
                    counts["no-direct-module-flags"][src.rel] = flags

    counts["module-tables-registered"] = check_module_tables(root, entities)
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
