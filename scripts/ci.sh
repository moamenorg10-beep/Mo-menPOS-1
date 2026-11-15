#!/usr/bin/env bash
set -Eeuo pipefail

ROOT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

build_release=false
emulator_smoke=false

usage() {
    cat <<'EOF'
Usage: bash scripts/ci.sh [--release] [--emulator-smoke]

Runs the local equivalent of the Android GitHub Actions checks:
quality gates, unit tests and coverage, then debug APK builds.

Options:
  --release         Also build the signed Release APK. Requires KEYSTORE_PATH,
                    STORE_PASSWORD and KEY_PASSWORD.
  --emulator-smoke  Install and launch the Release APK on a running emulator.
                    Requires --release and an available adb device.
  -h, --help        Show this help.
EOF
}

fail() {
    printf 'ERROR: %s\n' "$*" >&2
    exit 1
}

while (($#)); do
    case "$1" in
        --release)
            build_release=true
            ;;
        --emulator-smoke)
            emulator_smoke=true
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            usage >&2
            fail "Unknown option: $1"
            ;;
    esac
    shift
done

if [[ "$emulator_smoke" == true && "$build_release" != true ]]; then
    fail "--emulator-smoke requires --release."
fi

for tool in python3 java git; do
    command -v "$tool" >/dev/null 2>&1 || fail "Required tool not found: $tool"
done

java_version="$(java -version 2>&1 | sed -n '1s/.*version "\([^"]*\)".*/\1/p')"
java_major="${java_version%%.*}"
[[ "$java_major" == "21" ]] || fail "JDK 21 is required by CI; found ${java_version:-unknown}."

android_sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
[[ -n "$android_sdk" && -d "$android_sdk" ]] || fail "Set ANDROID_HOME or ANDROID_SDK_ROOT to the Android SDK."
[[ -d "$android_sdk/platforms/android-37.0" || -d "$android_sdk/platforms/android-37" ]] ||
    fail "Android SDK Platform 37 is missing. Install platforms;android-37.0."
[[ -d "$android_sdk/build-tools/37.0.0" ]] ||
    fail "Android SDK Build-Tools 37.0.0 are missing."

if [[ "$build_release" == true ]]; then
    [[ -n "${KEYSTORE_PATH:-}" && -n "${STORE_PASSWORD:-}" && -n "${KEY_PASSWORD:-}" ]] ||
        fail "--release requires KEYSTORE_PATH, STORE_PASSWORD and KEY_PASSWORD."
    [[ -f "$KEYSTORE_PATH" ]] || fail "Keystore not found: $KEYSTORE_PATH"
fi

gradle() {
    bash "$ROOT_DIR/gradlew" "$@" --no-daemon
}

run_step() {
    local name="$1"
    shift
    printf '\n========== %s ==========\n' "$name"
    "$@"
}

run_gradle() {
    gradle "$@"
}

run_step "Python quality-script tests" python3 -m unittest discover -s scripts/tests -v
run_step "Architecture rules" python3 scripts/check_architecture.py
run_step "File-length rules" python3 scripts/check_file_length.py
run_step "Room schema freeze" python3 scripts/check_schema_freeze.py
run_step "Production non-null assertion check" bash scripts/check_no_non_null_assertions.sh

run_step "Kotlin formatting" run_gradle spotlessCheck
run_step "Detekt" run_gradle :app:detekt :keygen:detekt :baselineprofile:detekt
run_step "Android lint" run_gradle lint --continue

run_step "Unit tests and coverage" run_gradle \
    :app:testDebugUnitTest \
    :keygen:testDebugUnitTest \
    koverVerify \
    koverXmlReport \
    koverHtmlReport
python3 scripts/kover_summary.py build/reports/kover/report.xml \
    --threshold-from build.gradle.kts \
    --out build/reports/kover/summary.md

if [[ -n "$(git status --porcelain -- app/schemas)" ]]; then
    git --no-pager diff -- app/schemas
    fail "Room schema changed during tests; commit the exported schema and required migration."
fi
printf '\nRoom schema matches the committed files.\n'

run_step "Debug APK builds" run_gradle \
    :app:assembleDebug \
    :keygen:assembleDebug \
    --stacktrace \
    -Dorg.gradle.jvmargs="-Xmx4096m -XX:MaxMetaspaceSize=1024m -Dfile.encoding=UTF-8"

for apk in \
    app/build/outputs/apk/debug/app-debug.apk \
    keygen/build/outputs/apk/debug/keygen-debug.apk; do
    [[ -s "$apk" ]] || fail "Expected APK was not produced: $apk"
    printf 'Verified APK: %s\n' "$apk"
done

if "$build_release"; then
    run_step "Signed Release APK build" run_gradle :app:assembleRelease --stacktrace
    release_apk="app/build/outputs/apk/release/app-release.apk"
    [[ -s "$release_apk" ]] || fail "Expected Release APK was not produced: $release_apk"
    printf 'Verified APK: %s\n' "$release_apk"

    if [[ "$emulator_smoke" == true ]]; then
        command -v adb >/dev/null 2>&1 || fail "adb is required for the emulator smoke test."
        adb get-state >/dev/null 2>&1 || fail "No running Android emulator/device is available to adb."
        run_step "Release emulator smoke test" bash -c '
            set -Eeuo pipefail
            adb install -r "$1"
            adb logcat -c
            adb shell am start -W -n com.moamen.pos/com.moamen.pos.MainActivity
            sleep 15
            pid="$(adb shell pidof -s com.moamen.pos | tr -d "\r")"
            if [[ -z "$pid" ]]; then
                adb logcat -d -t 2000
                echo "Release app process exited during startup." >&2
                exit 1
            fi
            if adb logcat -d --pid="$pid" -s AndroidRuntime:E | grep -q "FATAL EXCEPTION"; then
                adb logcat -d --pid="$pid" -s AndroidRuntime:E
                exit 1
            fi
        ' _ "$release_apk"
    fi
fi

printf '\nCI simulation passed.\n'
