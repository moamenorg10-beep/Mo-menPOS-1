"""Unit tests for scripts/check_schema_freeze.py. Run: python3 -m unittest discover -s scripts/tests -v"""

from __future__ import annotations

import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import check_schema_freeze as sf  # noqa: E402

DB_KT = "@Database(\n    entities = [A::class],\n    version = {v},\n    exportSchema = true,\n)\nabstract class AppDatabase"


def make_repo(version: int = 1, extra_kt: str = "", schemas=(1,)) -> Path:
    root = Path(tempfile.mkdtemp())
    db = root / sf.DATABASE_FILE
    db.parent.mkdir(parents=True)
    db.write_text(DB_KT.format(v=version) + "\n" + extra_kt, encoding="utf-8")
    for v in schemas:
        f = root / sf.SCHEMAS_DIR / "x.AppDatabase" / f"{v}.json"
        f.parent.mkdir(parents=True, exist_ok=True)
        f.write_text(json.dumps({"version": v}), encoding="utf-8")
    (root / "config" / "quality").mkdir(parents=True)
    return root


class SchemaFreezeTest(unittest.TestCase):
    def test_unfrozen_repo_passes(self):
        self.assertEqual(sf.check(make_repo()), [])

    def test_freeze_then_unchanged_passes(self):
        root = make_repo()
        self.assertEqual(sf.freeze(root), 0)
        self.assertEqual(sf.check(root), [])

    def test_editing_a_frozen_schema_fails(self):
        root = make_repo()
        sf.freeze(root)
        (root / sf.SCHEMAS_DIR / "x.AppDatabase" / "1.json").write_text('{"version": 1, "changed": true}', encoding="utf-8")
        errors = sf.check(root)
        self.assertEqual(len(errors), 1)
        self.assertIn("frozen-schema-immutable", errors[0])

    def test_crlf_checkout_is_not_a_change(self):
        root = make_repo()
        path = root / sf.SCHEMAS_DIR / "x.AppDatabase" / "1.json"
        path.write_bytes(b'{\n  "version": 1\n}\n')
        sf.freeze(root)
        path.write_bytes(b'{\r\n  "version": 1\r\n}\r\n')
        self.assertEqual(sf.check(root), [])

    def test_new_version_without_migration_fails(self):
        root = make_repo()
        sf.freeze(root)
        (root / sf.DATABASE_FILE).write_text(DB_KT.format(v=2), encoding="utf-8")
        (root / sf.SCHEMAS_DIR / "x.AppDatabase" / "2.json").write_text('{"version": 2}', encoding="utf-8")
        errors = sf.check(root)
        self.assertTrue(any("migration-chain" in e for e in errors), errors)

    def test_new_version_with_migration_passes(self):
        root = make_repo()
        sf.freeze(root)
        (root / sf.DATABASE_FILE).write_text(DB_KT.format(v=2) + "\nval M = Migration(1, 2) { }", encoding="utf-8")
        (root / sf.SCHEMAS_DIR / "x.AppDatabase" / "2.json").write_text('{"version": 2}', encoding="utf-8")
        self.assertEqual(sf.check(root), [])

    def test_missing_current_schema_fails(self):
        self.assertTrue(any("current-schema-exported" in e for e in sf.check(make_repo(version=2))))

    def test_destructive_fallback_fails_but_comment_is_fine(self):
        bad = make_repo(extra_kt="builder.fallbackToDestructiveMigration()")
        self.assertTrue(any("no-destructive-fallback" in e for e in sf.check(bad)))
        ok = make_repo(extra_kt="// لا fallbackToDestructiveMigration عمداً")
        self.assertEqual(sf.check(ok), [])


if __name__ == "__main__":
    unittest.main()
