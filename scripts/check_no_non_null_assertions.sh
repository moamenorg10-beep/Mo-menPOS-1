#!/usr/bin/env bash
set -euo pipefail

source_roots=(app/src/main/java keygen/src/main/java)
matches=$(grep -RIn --include='*.kt' '!!' "${source_roots[@]}" || true)

if [[ -n "$matches" ]]; then
  printf '%s\n' "$matches" >&2
  echo 'Production Kotlin must not use non-null assertions (!!).' >&2
  exit 1
fi