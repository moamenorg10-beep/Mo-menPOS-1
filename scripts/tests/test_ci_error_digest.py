import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import ci_error_digest as d  # noqa: E402


class DigestTest(unittest.TestCase):
    def test_keeps_compiler_and_detekt_lines_and_drops_noise(self):
        lines = [
            "> Task :app:compileDebugKotlin",
            "e: file:///x/A.kt:10:5 Unresolved reference: foo",
            "e: file:///x/A.kt:10:5 Unresolved reference: foo",
            "A.kt:3:1: Function too long [LongMethod]",
            "BUILD FAILED in 1m",
            "> Task :app:detekt FAILED",
        ]
        out = d.digest(lines)
        self.assertEqual(3, len(out))
        self.assertTrue(out[0].startswith("e: "))
        self.assertIn("[LongMethod]", out[1])

    def test_what_went_wrong_keeps_following_lines(self):
        lines = ["* What went wrong:", "Execution failed for task ':a'.", "> boom", "detail", "unrelated"]
        out = d.digest(lines)
        self.assertIn("> boom", out)
        self.assertIn("detail", out)

    def test_limits_output(self):
        lines = [f"e: file:///x/A.kt:{i}:1 bad{i}" for i in range(500)]
        out = d.digest(lines, max_lines=10)
        self.assertEqual(11, len(out))
        self.assertIn("omitted", out[-1])


if __name__ == "__main__":
    unittest.main()
