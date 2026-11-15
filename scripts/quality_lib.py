"""Shared helpers for the repository quality gates (stdlib only).

Provides:
  * ``scan``           - a small Kotlin-aware scanner that strips comments and string
                         contents and returns the string literals separately.
  * ``kotlin_sources`` - enumerates every Kotlin source file of the Gradle modules.
  * ratchet helpers    - baseline files that may shrink but never grow.
"""

from __future__ import annotations

import json
import re
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, Iterator, List, Tuple

ROOT = Path(__file__).resolve().parent.parent
MODULES = ("app", "keygen")
BASELINE_DIR = Path("config") / "quality"

# ---------------------------------------------------------------------------
# Kotlin scanner
# ---------------------------------------------------------------------------

_SPECIAL = re.compile(r'//|/\*|"""|"|\'|\{|\}')
_STR_SPECIAL = re.compile(r'\\|"|\$\{|\n')
_RAW_SPECIAL = re.compile(r'"""|\$\{')

# Arabic blocks plus the \uXXXX escapes that would produce them.
_ARABIC = re.compile(
    "[\u0600-\u06ff\u0750-\u077f\u08a0-\u08ff\ufb50-\ufdff\ufe70-\ufeff]"
    r"|\\u(?:06[0-9A-Fa-f]{2}|07[5-7][0-9A-Fa-f]|08[A-Fa-f][0-9A-Fa-f]|FB[5-9A-Fa-f][0-9A-Fa-f]"
    r"|FC[0-9A-Fa-f]{2}|FD[0-9A-Fa-f]{2}|FE[7-9A-Fa-f][0-9A-Fa-f])"
)


def has_arabic(text: str) -> bool:
    """True when ``text`` contains an Arabic character (or an escape for one)."""
    return _ARABIC.search(text) is not None


class _Scanner:
    def __init__(self, text: str) -> None:
        self.t = text
        self.n = len(text)
        self.i = 0
        self.code: List[str] = []
        self.literals: List[str] = []

    def run(self, in_template: bool = False) -> None:
        t = self.t
        depth = 0
        while self.i < self.n:
            m = _SPECIAL.search(t, self.i)
            if m is None:
                self.code.append(t[self.i:])
                self.i = self.n
                return
            self.code.append(t[self.i:m.start()])
            tok = m.group()
            self.i = m.end()
            if tok == "//":
                j = t.find("\n", self.i)
                self.i = self.n if j == -1 else j
            elif tok == "/*":
                self._block_comment()
            elif tok == '"""':
                self._raw_string()
            elif tok == '"':
                self._string()
            elif tok == "'":
                self._char()
            elif tok == "{":
                depth += 1
                self.code.append("{")
            else:  # "}"
                if in_template and depth == 0:
                    return
                depth -= 1
                self.code.append("}")

    def _block_comment(self) -> None:
        t = self.t
        start = self.i
        level = 1
        while self.i < self.n and level > 0:
            opening = t.find("/*", self.i)
            closing = t.find("*/", self.i)
            if closing == -1:
                self.i = self.n
                break
            if opening != -1 and opening < closing:
                level += 1
                self.i = opening + 2
            else:
                level -= 1
                self.i = closing + 2
        self.code.append("\n" * t.count("\n", start, self.i))

    def _string(self) -> None:
        t = self.t
        buf: List[str] = []
        while self.i < self.n:
            m = _STR_SPECIAL.search(t, self.i)
            if m is None:
                buf.append(t[self.i:])
                self.i = self.n
                break
            buf.append(t[self.i:m.start()])
            tok = m.group()
            if tok == "\\":
                buf.append(t[m.start():m.start() + 2])
                self.i = m.start() + 2
            elif tok == '"':
                self.i = m.end()
                break
            elif tok == "${":
                self.i = m.end()
                self.code.append(" ")
                self.run(in_template=True)
            else:  # newline: unterminated literal, be lenient
                self.i = m.start()
                break
        self.code.append('""')
        self.literals.append("".join(buf))

    def _raw_string(self) -> None:
        t = self.t
        start = self.i
        buf: List[str] = []
        while self.i < self.n:
            m = _RAW_SPECIAL.search(t, self.i)
            if m is None:
                buf.append(t[self.i:])
                self.i = self.n
                break
            buf.append(t[self.i:m.start()])
            self.i = m.end()
            if m.group() == '"""':
                while self.i < self.n and t[self.i] == '"':
                    buf.append('"')
                    self.i += 1
                break
            self.code.append(" ")
            self.run(in_template=True)
        self.code.append("\n" * t.count("\n", start, self.i))
        self.code.append('""')
        self.literals.append("".join(buf))

    def _char(self) -> None:
        t = self.t
        j = self.i + 2 if self.i < self.n and t[self.i] == "\\" else self.i + 1
        k = t.find("'", j)
        if k == -1 or k - j > 8:
            self.code.append("'")
            return
        # Char literals are not user-facing text (e.g. ESC/POS shaping tables), so they are
        # removed from the code but deliberately not reported as string literals.
        self.i = k + 1
        self.code.append("''")


def scan(text: str) -> Tuple[str, List[str]]:
    """Return ``(code, literals)``.

    ``code`` is the source without comments and with every string/char literal body
    replaced by an empty literal, so identifiers inside strings never match.
    ``literals`` holds the body of every string literal found (char literals are excluded).
    """
    scanner = _Scanner(text)
    scanner.run()
    return "".join(scanner.code), scanner.literals


_IMPORT = re.compile(r"^[ \t]*import[ \t]+([\w.`]+(?:\.\*)?)(?:[ \t]+as[ \t]+\w+)?[ \t]*$", re.MULTILINE)
_PACKAGE = re.compile(r"^[ \t]*package[ \t]+([\w.`]+)[ \t]*;?[ \t]*$", re.MULTILINE)


def imports_of(code: str) -> List[str]:
    return [m.group(1).replace("`", "") for m in _IMPORT.finditer(code)]


def package_of(code: str) -> str | None:
    m = _PACKAGE.search(code)
    return m.group(1).replace("`", "") if m else None


def strip_imports(code: str) -> str:
    """Remove import/package lines so identifier searches only look at real code."""
    return _PACKAGE.sub("", _IMPORT.sub("", code))


# ---------------------------------------------------------------------------
# Source enumeration
# ---------------------------------------------------------------------------


@dataclass(frozen=True)
class Source:
    rel: str  # posix path relative to the repo root
    module: str  # "app" | "keygen"
    source_set: str  # "main" | "test" | "debug" | "androidTest"
    base: Path  # .../src/<set>/java (the package root)
    path: Path

    @property
    def is_production(self) -> bool:
        return self.source_set in ("main", "debug")


def kotlin_sources(root: Path = ROOT) -> Iterator[Source]:
    for module in MODULES:
        src = root / module / "src"
        if not src.is_dir():
            continue
        for source_set in sorted(p for p in src.iterdir() if p.is_dir()):
            for language in ("java", "kotlin"):
                base = source_set / language
                if not base.is_dir():
                    continue
                for path in sorted(base.rglob("*.kt")):
                    yield Source(
                        rel=path.relative_to(root).as_posix(),
                        module=module,
                        source_set=source_set.name,
                        base=base,
                        path=path,
                    )


def read_text(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def line_count(text: str) -> int:
    if not text:
        return 0
    return text.count("\n") + (0 if text.endswith("\n") else 1)


# ---------------------------------------------------------------------------
# Ratchet baselines
# ---------------------------------------------------------------------------

Counts = Dict[str, int]


def load_baseline(path: Path) -> Dict[str, Counts]:
    if not path.is_file():
        return {}
    data = json.loads(path.read_text(encoding="utf-8"))
    return {k: {p: int(v) for p, v in val.items()} for k, val in data.items() if not k.startswith("_")}


def write_baseline(path: Path, about: str, data: Dict[str, Counts]) -> None:
    out: Dict[str, object] = {"_about": about}
    for rule in sorted(data):
        out[rule] = {p: data[rule][p] for p in sorted(data[rule])}
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def compare(current: Counts, baseline: Counts) -> Tuple[List[Tuple[str, int, int]], List[Tuple[str, int, int]]]:
    """Return ``(regressions, improvements)`` as ``(path, current, allowed)`` tuples."""
    regressions = [(p, c, baseline.get(p, 0)) for p, c in sorted(current.items()) if c > baseline.get(p, 0)]
    improvements = [(p, current.get(p, 0), b) for p, b in sorted(baseline.items()) if current.get(p, 0) < b]
    return regressions, improvements


def annotate(level: str, message: str, file: str | None = None) -> None:
    """Print a message that GitHub Actions also renders as an annotation."""
    where = f" file={file}" if file else ""
    print(f"::{level}{where}::{message}")
    sys.stdout.flush()
