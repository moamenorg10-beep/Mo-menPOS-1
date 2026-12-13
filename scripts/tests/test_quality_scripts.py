"""Unit tests for the quality-gate scripts. Run: python3 -m unittest discover -s scripts/tests -v"""

from __future__ import annotations

import contextlib
import io
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import check_architecture as arch  # noqa: E402
import check_file_length as flen  # noqa: E402
import kover_summary as ks  # noqa: E402
import quality_lib as q  # noqa: E402

AR = "مرحبا"  # "مرحبا"


class ScannerTest(unittest.TestCase):
    def test_line_comment_hides_code_and_strings(self):
        code, lits = q.scan(f'val a = 1 // runBlocking "{AR}"\nval b = 2\n')
        self.assertNotIn("runBlocking", code)
        self.assertEqual(lits, [])
        self.assertIn("val b = 2", code)

    def test_block_and_nested_block_comments(self):
        code, lits = q.scan(f'/* outer /* inner "{AR}" */ still comment GlobalScope */ val x = 1')
        self.assertNotIn("GlobalScope", code)
        self.assertEqual(lits, [])
        self.assertIn("val x = 1", code)

    def test_kdoc_comment_keeps_line_count(self):
        text = "/**\n * doc\n */\nval x = 1\n"
        code, _ = q.scan(text)
        self.assertEqual(code.count("\n"), text.count("\n"))
        self.assertEqual(code.strip(), "val x = 1")

    def test_comment_markers_inside_strings_are_not_comments(self):
        code, lits = q.scan('val u = "http://example.com/*x*/" ; val z = runBlocking {}')
        self.assertEqual(lits, ["http://example.com/*x*/"])
        self.assertIn("runBlocking", code)

    def test_string_content_is_removed_from_code(self):
        code, lits = q.scan('val s = "AppDatabase and runBlocking"')
        self.assertNotIn("AppDatabase", code)
        self.assertNotIn("runBlocking", code)
        self.assertEqual(lits, ["AppDatabase and runBlocking"])

    def test_escaped_quote(self):
        _, lits = q.scan(f'val s = "a \\" {AR} b" ; val t = 1')
        self.assertEqual(len(lits), 1)
        self.assertTrue(q.has_arabic(lits[0]))

    def test_template_expression_is_code_and_nested_string_is_literal(self):
        code, lits = q.scan(f'val s = "x ${{AppDatabase.get("{AR}")}} y"')
        self.assertIn("AppDatabase", code)
        self.assertEqual(sorted(lits), sorted([AR, "x  y"]))

    def test_template_with_braces_inside(self):
        code, lits = q.scan('val s = "a ${ list.map { it + 1 } } b"; val k = runBlocking {}')
        self.assertIn("runBlocking", code)
        self.assertEqual(len(lits), 1)

    def test_simple_dollar_template_stays_in_literal(self):
        _, lits = q.scan(f'val s = "{AR}: $name"')
        self.assertEqual(len(lits), 1)
        self.assertTrue(q.has_arabic(lits[0]))

    def test_raw_string_multiline(self):
        text = f'val s = """\n  {AR} // not a comment\n  "quoted"\n"""\nval after = runBlocking {{}}'
        code, lits = q.scan(text)
        self.assertEqual(len(lits), 1)
        self.assertTrue(q.has_arabic(lits[0]))
        self.assertIn("runBlocking", code)

    def test_raw_string_with_template(self):
        code, lits = q.scan('val s = """a ${AppDatabase.x()} b"""')
        self.assertIn("AppDatabase", code)
        self.assertEqual(len(lits), 1)

    def test_char_literals_are_not_string_literals(self):
        code, lits = q.scan("val c = 'ء'; val d = '\\''; val e = '\\u0627'; val f = \"x\"")
        self.assertEqual(lits, ["x"])
        self.assertNotIn("'ء'", code)

    def test_arabic_unicode_escape_in_string_is_detected(self):
        _, lits = q.scan('val s = "\\u0627\\u0644"')
        self.assertTrue(q.has_arabic(lits[0]))
        _, lits = q.scan('val s = "\\u0041"')
        self.assertFalse(q.has_arabic(lits[0]))

    def test_latin_string_is_not_arabic(self):
        self.assertFalse(q.has_arabic("Hello, world 123"))
        self.assertTrue(q.has_arabic(AR))

    def test_imports_and_package(self):
        code, _ = q.scan(
            "package com.moamen.pos.ui\n\n"
            "import com.moamen.pos.data.dao.OrderDao\n"
            "import com.moamen.pos.data.AppDatabase as Db\n"
            "import com.moamen.pos.data.dao.*\n"
            "// import com.moamen.pos.data.dao.Hidden\n"
        )
        self.assertEqual(q.package_of(code), "com.moamen.pos.ui")
        self.assertEqual(
            q.imports_of(code),
            ["com.moamen.pos.data.dao.OrderDao", "com.moamen.pos.data.AppDatabase", "com.moamen.pos.data.dao.*"],
        )
        self.assertNotIn("AppDatabase", q.strip_imports(code))

    def test_line_count_matches_wc(self):
        self.assertEqual(q.line_count(""), 0)
        self.assertEqual(q.line_count("a\nb\n"), 2)
        self.assertEqual(q.line_count("a\nb"), 2)


class FakeRepo:
    """A throw-away repository tree for exercising the checks."""

    def __init__(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.root = Path(self._tmp.name)

    def write(self, rel: str, text: str) -> None:
        path = self.root / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")

    def close(self) -> None:
        self._tmp.cleanup()


def run_quiet(func, *args, **kwargs) -> int:
    with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
        return func(*args, **kwargs)


class ArchitectureCheckTest(unittest.TestCase):
    def setUp(self) -> None:
        self.repo = FakeRepo()
        self.addCleanup(self.repo.close)
        base = "app/src/main/java/com/moamen/pos"
        self.base = base
        self.repo.write(f"{base}/ui/Screen.kt", "package com.moamen.pos.ui\n\nfun screen() = 1\n")
        self.repo.write(f"{base}/data/AppDatabase.kt", "package com.moamen.pos.data\n\nclass AppDatabase\n")

    def test_clean_repo_passes(self):
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)

    def test_package_mismatch_fails(self):
        self.repo.write(f"{self.base}/ui/Bad.kt", "package com.moamen.pos\n\nfun bad() = 1\n")
        self.assertEqual(run_quiet(arch.run, self.repo.root), 1)

    def test_missing_package_fails(self):
        self.repo.write(f"{self.base}/ui/NoPkg.kt", "fun nopkg() = 1\n")
        self.assertEqual(run_quiet(arch.run, self.repo.root), 1)

    def test_ui_importing_dao_fails_and_baseline_allows_existing(self):
        self.repo.write(
            f"{self.base}/ui/UsesDao.kt",
            "package com.moamen.pos.ui\n\nimport com.moamen.pos.data.dao.OrderDao\n\nfun f(d: OrderDao) = d\n",
        )
        self.assertEqual(run_quiet(arch.run, self.repo.root), 1)
        self.assertEqual(run_quiet(arch.run, self.repo.root, True, False), 1)  # refuses to raise baseline
        self.assertEqual(run_quiet(arch.run, self.repo.root, True, True), 0)
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)

    def test_ui_appdatabase_usage_without_import_is_caught(self):
        self.repo.write(
            f"{self.base}/ui/Wild.kt",
            "package com.moamen.pos.ui\n\nimport com.moamen.pos.data.*\n\nfun f() = AppDatabase()\n",
        )
        self.assertEqual(run_quiet(arch.run, self.repo.root), 1)

    def test_dao_mentioned_only_in_comment_or_string_is_fine(self):
        self.repo.write(
            f"{self.base}/ui/Doc.kt",
            'package com.moamen.pos.ui\n\n// import com.moamen.pos.data.dao.OrderDao\nval s = "AppDatabase"\n',
        )
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)

    def test_dao_import_outside_ui_is_fine(self):
        self.repo.write(
            f"{self.base}/data/repository/Repo.kt",
            "package com.moamen.pos.data.repository\n\nimport com.moamen.pos.data.dao.OrderDao\n\nclass Repo(val d: OrderDao)\n",
        )
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)

    def test_arabic_literal_is_a_ratchet(self):
        self.repo.write(f"{self.base}/util/Text.kt", f'package com.moamen.pos.util\n\nval a = "{AR}"\n')
        self.assertEqual(run_quiet(arch.run, self.repo.root), 1)
        self.assertEqual(run_quiet(arch.run, self.repo.root, True, True), 0)
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)
        # adding another Arabic literal to the same file must fail again
        self.repo.write(f"{self.base}/util/Text.kt", f'package com.moamen.pos.util\n\nval a = "{AR}"\nval b = "{AR}"\n')
        self.assertEqual(run_quiet(arch.run, self.repo.root), 1)
        # removing one is fine (and only warns about tightening)
        self.repo.write(f"{self.base}/util/Text.kt", "package com.moamen.pos.util\n\nval a = 1\n")
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)

    def test_arabic_in_comments_and_tests_is_allowed(self):
        self.repo.write(f"{self.base}/util/Doc.kt", f"package com.moamen.pos.util\n\n/** {AR} */\n// {AR}\nval a = 1\n")
        self.repo.write(
            "app/src/test/java/com/moamen/pos/TextTest.kt",
            f'package com.moamen.pos\n\nval a = "{AR}"\n',
        )
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)

    def test_runblocking_and_globalscope_in_production_fail_but_not_in_tests(self):
        self.repo.write(
            "app/src/test/java/com/moamen/pos/T.kt",
            "package com.moamen.pos\n\nimport kotlinx.coroutines.runBlocking\n\nfun t() = runBlocking { 1 }\n",
        )
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)
        self.repo.write(
            f"{self.base}/util/Block.kt",
            "package com.moamen.pos.util\n\nimport kotlinx.coroutines.GlobalScope\n\nfun f() = GlobalScope\n",
        )
        self.assertEqual(run_quiet(arch.run, self.repo.root), 1)

    def test_other_module_and_source_sets_are_checked(self):
        self.repo.write("keygen/src/main/java/com/moamen/keygen/A.kt", "package com.moamen.wrong\n")
        self.assertEqual(run_quiet(arch.run, self.repo.root), 1)

    def test_direct_log_calls_in_production_fail_but_not_apploog_tests_or_text(self):
        self.repo.write(
            f"{self.base}/util/AppLog.kt",
            "package com.moamen.pos.util\n\nimport android.util.Log\n\nfun f() = Log.w(\"T\", \"m\")\n",
        )
        self.repo.write(
            "app/src/test/java/com/moamen/pos/T.kt",
            "package com.moamen.pos\n\nimport android.util.Log\n\nfun t() { Log.d(\"T\", \"m\"); println(1) }\n",
        )
        self.repo.write(
            f"{self.base}/util/Doc.kt",
            'package com.moamen.pos.util\n\n/** Log.w( is documented */\nval a = "println(x) android.util.Log"\n',
        )
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)
        self.repo.write(
            f"{self.base}/WorkManagerConfig.kt",
            "package com.moamen.pos\n\nfun f() = android.util.Log.DEBUG + android.util.Log.ERROR\n",
        )
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)
        for index, body in enumerate(
            (
                "import android.util.Log\n\nfun f() = 1\n",
                'fun f() = android.util.Log.w("T", "m")\n',
                "fun f() = println(1)\n",
                "fun f(e: Exception) = e.printStackTrace()\n",
            )
        ):
            path = f"{self.base}/util/Bad{index}.kt"
            self.repo.write(path, f"package com.moamen.pos.util\n\n{body}")
            self.assertEqual(run_quiet(arch.run, self.repo.root), 1, body)
            (self.repo.root / path).unlink()
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)

    GATE = (
        "package com.moamen.pos.domain.feature\n\n"
        "internal fun AppSettings.storeSwitch(id: FeatureId, syncLinked: Boolean): Boolean =\n"
        "    when (id) {\n"
        "        FeatureId.RECIPES -> enableRecipes\n"
        "        FeatureId.SYNC -> syncLinked\n"
        "        FeatureId.AUTO_BACKUP -> autoBackupEnabled\n"
        "    }\n\n"
        "/** doc */\nclass FeatureGate\n"
    )

    def test_module_flag_reads_outside_the_gate_fail_and_the_gate_itself_is_exempt(self):
        gate = "app/src/main/java/com/moamen/pos/domain/feature/FeatureGate.kt"
        self.repo.write(gate, self.GATE)
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)
        for index, body in enumerate(
            (
                "fun f(s: S) = s.enableRecipes",
                "fun f(s: S) = s.autoBackupEnabled && true",
            )
        ):
            path = f"{self.base}/ui/Bad{index}.kt"
            self.repo.write(path, f"package com.moamen.pos.ui\n\n{body}\n")
            self.assertEqual(run_quiet(arch.run, self.repo.root), 1, body)
            (self.repo.root / path).unlink()
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)

    def test_module_flag_rule_ignores_writes_comments_strings_tests_and_storage(self):
        self.repo.write("app/src/main/java/com/moamen/pos/domain/feature/FeatureGate.kt", self.GATE)
        self.repo.write(
            f"{self.base}/ui/Ok.kt",
            'package com.moamen.pos.ui\n\n/** s.enableRecipes */\nval a = "s.enableRecipes"\nfun f(s: S) = s.copy(enableRecipes = false)\n',
        )
        self.repo.write("app/src/test/java/com/moamen/pos/T.kt", "package com.moamen.pos\n\nfun t(s: S) = s.enableRecipes\n")
        self.repo.write(
            f"{self.base}/util/AppSettingsManager.kt",
            "package com.moamen.pos.util\n\nfun f(s: S) = s.enableRecipes\n",
        )
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)

    def test_module_flag_rule_is_off_when_the_repo_has_no_gate(self):
        self.repo.write(f"{self.base}/ui/Plain.kt", "package com.moamen.pos.ui\n\nfun f(s: S) = s.enableRecipes\n")
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)

    def test_apploog_methods_are_not_flagged(self):
        self.repo.write(
            f"{self.base}/util/Ok.kt",
            'package com.moamen.pos.util\n\nfun f() = AppLog.w("T", "m")\n',
        )
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)


class ModuleTablesRuleTest(unittest.TestCase):
    """Rule ``module-tables-registered``: every Room table is listed once in FeatureCatalog."""

    CATALOG = "app/src/main/java/com/moamen/pos/domain/feature/FeatureCatalog.kt"

    def setUp(self) -> None:
        self.repo = FakeRepo()
        self.addCleanup(self.repo.close)
        self.base = "app/src/main/java/com/moamen/pos"

    def entity(self, table: str, cls: str | None = None) -> None:
        cls = cls or table.title().replace("_", "")
        self.repo.write(
            f"{self.base}/data/model/{cls}.kt",
            f'package com.moamen.pos.data.model\n\n@Entity(tableName = "{table}")\ndata class {cls}(val id: Long = 0)\n',
        )

    def catalog(self, core: list[str], module_tables: list[str] | None = None) -> None:
        core_items = "".join(f'"{t}", ' for t in core)
        module = ""
        if module_tables is not None:
            module = "val modules = listOf(FeatureModule(FeatureId.RECIPES, FeatureTier.ADVANCED, tables = setOf(" + ", ".join(
                f'"{t}"' for t in module_tables
            ) + ")))\n"
        self.repo.write(
            self.CATALOG,
            "package com.moamen.pos.domain.feature\n\ninternal object FeatureCatalog {\n"
            f"    val coreTables: Set<String> =\n        setOf({core_items})\n    {module}}}\n",
        )

    def test_every_table_registered_passes(self):
        self.entity("orders")
        self.entity("recipes")
        self.catalog(["orders"], ["recipes"])
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)

    def test_unregistered_table_fails(self):
        self.entity("orders")
        self.entity("promotions")
        self.catalog(["orders"], [])
        self.assertEqual(run_quiet(arch.run, self.repo.root), 1)

    def test_stale_catalog_entry_fails(self):
        self.entity("orders")
        self.catalog(["orders", "ghost_table"], [])
        self.assertEqual(run_quiet(arch.run, self.repo.root), 1)

    def test_table_listed_twice_fails(self):
        self.entity("orders")
        self.catalog(["orders"], ["orders"])
        self.assertEqual(run_quiet(arch.run, self.repo.root), 1)

    def test_rule_is_skipped_without_a_catalog(self):
        self.entity("orders")
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)

    def test_test_sources_are_not_entities(self):
        self.catalog(["orders"], [])
        self.entity("orders")
        self.repo.write(
            "app/src/test/java/com/moamen/pos/Fake.kt",
            'package com.moamen.pos\n\n@Entity(tableName = "only_in_tests")\ndata class Fake(val id: Long = 0)\n',
        )
        self.assertEqual(run_quiet(arch.run, self.repo.root), 0)


class FileLengthCheckTest(unittest.TestCase):
    def setUp(self) -> None:
        self.repo = FakeRepo()
        self.addCleanup(self.repo.close)
        self.path = "app/src/main/java/com/moamen/pos/Big.kt"

    def write_lines(self, n: int) -> None:
        self.repo.write(self.path, "package com.moamen.pos\n" + "val x = 1\n" * (n - 1))

    def test_500_lines_pass_501_fail(self):
        self.write_lines(500)
        self.assertEqual(run_quiet(flen.run, self.repo.root), 0)
        self.write_lines(501)
        self.assertEqual(run_quiet(flen.run, self.repo.root), 1)

    def test_baseline_allows_existing_but_not_growth(self):
        self.write_lines(600)
        self.assertEqual(run_quiet(flen.run, self.repo.root), 1)
        self.assertEqual(run_quiet(flen.run, self.repo.root, True, False), 1)
        self.assertEqual(run_quiet(flen.run, self.repo.root, True, True), 0)
        self.assertEqual(run_quiet(flen.run, self.repo.root), 0)
        self.write_lines(601)
        self.assertEqual(run_quiet(flen.run, self.repo.root), 1)
        self.write_lines(550)  # shrinking is fine
        self.assertEqual(run_quiet(flen.run, self.repo.root), 0)
        self.assertEqual(run_quiet(flen.run, self.repo.root, True, False), 0)  # tightens
        self.write_lines(551)
        self.assertEqual(run_quiet(flen.run, self.repo.root), 1)

    def test_tests_are_included(self):
        self.repo.write("app/src/test/java/com/moamen/pos/BigTest.kt", "package com.moamen.pos\n" + "val x = 1\n" * 600)
        self.assertEqual(run_quiet(flen.run, self.repo.root), 1)


class KoverSummaryTest(unittest.TestCase):
    REPORT = (
        '<?xml version="1.0" encoding="UTF-8" standalone="no"?>\n'
        '<!DOCTYPE report PUBLIC "-//JACOCO//DTD Report 1.1//EN" "report.dtd">\n'
        '<report name="Kover">\n'
        '  <package name="p"><counter type="LINE" missed="1" covered="1"/></package>\n'
        '  <counter type="LINE" missed="580" covered="420"/>\n'
        '  <counter type="BRANCH" missed="90" covered="10"/>\n'
        "</report>\n"
    )

    def setUp(self) -> None:
        self.repo = FakeRepo()
        self.addCleanup(self.repo.close)

    def test_summary_uses_report_level_counters_and_threshold(self):
        self.repo.write("report.xml", self.REPORT)
        self.repo.write("build.gradle.kts", "kover { reports { verify { rule { minBound(39) } } } }")
        counters = ks.read_counters(self.repo.root / "report.xml")
        self.assertEqual(counters["LINE"], (420, 580))
        threshold = ks.read_threshold(self.repo.root / "build.gradle.kts")
        self.assertEqual(threshold, 39)
        text = ks.build_summary(counters, threshold)
        self.assertIn("42.0%", text)
        self.assertIn("passes", text)
        self.assertIn("raising `minBound`", text)

    def test_below_gate_is_reported(self):
        text = ks.build_summary({"LINE": (30, 70)}, 39)
        self.assertIn("BELOW the gate", text)

    def test_missing_or_broken_report_never_fails(self):
        self.assertEqual(run_quiet(ks.main, [str(self.repo.root / "nope.xml")]), 0)
        self.repo.write("bad.xml", "<broken")
        self.assertEqual(run_quiet(ks.main, [str(self.repo.root / "bad.xml")]), 0)


class RepositoryStateTest(unittest.TestCase):
    """The real repository must satisfy its own gates."""

    def test_real_repo_passes_architecture_check(self):
        self.assertEqual(run_quiet(arch.run, q.ROOT), 0)

    def test_real_repo_passes_file_length_check(self):
        self.assertEqual(run_quiet(flen.run, q.ROOT), 0)


if __name__ == "__main__":
    unittest.main()
