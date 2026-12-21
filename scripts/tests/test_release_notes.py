"""Tests for scripts/release_notes.py."""

from __future__ import annotations

import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import release_notes as notes  # noqa: E402


class ReleaseNotesTest(unittest.TestCase):
    def test_extracts_only_the_matching_version_section(self):
        changelog = "## [1.2.3] - 2026-11-13\n\n### Added\n- New POS flow\n\n## [Unreleased]\n- Next"
        self.assertEqual(notes.extract_release_notes(changelog, "v1.2.3"), "### Added\n- New POS flow")

    def test_rejects_missing_or_invalid_release_version(self):
        with self.assertRaisesRegex(ValueError, "no section"):
            notes.extract_release_notes("## [Unreleased]\n- Next", "v1.2.3")
        with self.assertRaisesRegex(ValueError, "SemVer"):
            notes.extract_release_notes("## [Unreleased]\n- Next", "release-1")

    def test_rejects_empty_matching_section(self):
        with self.assertRaisesRegex(ValueError, "empty"):
            notes.extract_release_notes("## [1.2.3]\n\n## [Unreleased]", "1.2.3")


if __name__ == "__main__":
    unittest.main()
