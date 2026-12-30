#!/usr/bin/env bash
# Tests of verify-baseline-profile.sh. Run: .github/scripts/test-verify-baseline-profile.sh
set -uo pipefail

script="$(cd "$(dirname "$0")" && pwd)/verify-baseline-profile.sh"
work="$(mktemp -d)"
trap 'rm -r "$work"' EXIT
failures=0

app_rule='HSPLcom/nlab/reminder/PlaneatApplication;->onCreate()V'
library_rule='HSPLandroidx/compose/ui/Modifier;->then()V'

# new_case <name> <baseline rules> <startup rules>: a profile directory; an empty string leaves the file empty.
new_case() {
    mkdir -p "$work/$1"
    printf '%s' "$2" >"$work/$1/baseline-prof.txt"
    printf '%s' "$3" >"$work/$1/startup-prof.txt"
}

# new_apk <name> <entry>: an APK (zip) that holds one entry.
new_apk() {
    python3 -c 'import sys, zipfile; zipfile.ZipFile(sys.argv[1], "w").writestr(sys.argv[2], "x")' "$work/$1.apk" "$2"
}

# expect <pass|fail> <description> <arguments...>
expect() {
    local expected=$1 description=$2 actual=pass
    shift 2
    "$script" "$@" >"$work/output" 2>&1 || actual=fail
    if [ "$actual" = "$expected" ]; then
        echo "ok   - $description"
    else
        echo "FAIL - $description (expected $expected, was $actual)"
        cat "$work/output"
        failures=$((failures + 1))
    fi
}

new_case valid "$app_rule"$'\n'"$library_rule" "$app_rule"
new_case empty '' "$app_rule"
new_case library-only "$library_rule" "$app_rule"
new_case startup-library-only "$app_rule" "$library_rule"
new_case no-startup "$app_rule" "$app_rule"
rm "$work/no-startup/startup-prof.txt"
new_apk with-profile assets/dexopt/baseline.prof
new_apk without-profile classes.dex

expect pass 'accepts profiles that have app rules' "$work/valid"
expect fail 'rejects a missing directory' "$work/none"
expect fail 'rejects an empty baseline profile' "$work/empty"
expect fail 'rejects a baseline profile with library rules only' "$work/library-only"
expect fail 'rejects a missing startup profile' "$work/no-startup"
expect fail 'rejects a startup profile with library rules only' "$work/startup-library-only"
expect pass 'accepts an APK built with the app rules' \
    "$work/valid" "$work/with-profile.apk" "$work/valid/baseline-prof.txt"
expect fail 'rejects an APK without a profile' \
    "$work/valid" "$work/without-profile.apk" "$work/valid/baseline-prof.txt"
expect fail 'rejects an APK built with library rules only' \
    "$work/valid" "$work/with-profile.apk" "$work/library-only/baseline-prof.txt"
expect fail 'rejects a missing APK' "$work/valid" "$work/none.apk" "$work/valid/baseline-prof.txt"
expect fail 'rejects an APK without its merged profile' "$work/valid" "$work/with-profile.apk"

[ "$failures" -eq 0 ]
