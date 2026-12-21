#!/usr/bin/env bash
# Full local equivalent of the CI gates (quality -> tests -> debug build). Exit code 0 = everything green.
set -Eeuo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../.."
chmod +x gradlew

echo "== 1. gate scripts"
python3 -m unittest discover -s scripts/tests
python3 scripts/check_architecture.py
python3 scripts/check_file_length.py
python3 scripts/check_schema_freeze.py
bash scripts/check_no_non_null_assertions.sh

echo "== 2. compile (fast failure)"
./gradlew :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :keygen:compileDebugKotlin --no-daemon -q

echo "== 3. formatting (auto-fix, then check)"
./gradlew spotlessApply --no-daemon -q
./gradlew spotlessCheck --no-daemon -q

echo "== 4. detekt + lint"
./gradlew :app:detekt :keygen:detekt :baselineprofile:detekt --no-daemon
./gradlew lint --continue --no-daemon

echo "== 5. unit tests + coverage"
./gradlew :app:testDebugUnitTest :keygen:testDebugUnitTest koverVerify --no-daemon

echo "== 6. Room schema must be unchanged"
if [ -n "$(git status --porcelain -- app/schemas)" ]; then
  git --no-pager diff -- app/schemas
  echo "ERROR: Room schema changed; the schema is frozen."
  exit 1
fi

echo "== 7. debug APK"
./gradlew :app:assembleDebug --no-daemon -q
echo "VERIFY OK"
