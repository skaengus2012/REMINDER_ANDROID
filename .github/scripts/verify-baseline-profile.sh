#!/usr/bin/env bash
# Checks a generated Baseline Profile and Startup Profile.
#
# Usage: verify-baseline-profile.sh <profile-directory> [<release-apk> <merged-profile>]
#   <profile-directory>  holds baseline-prof.txt and startup-prof.txt
#   <release-apk>        must package the compiled profile
#   <merged-profile>     the rules that the build put into the APK. Libraries ship rules too, so the APK has a profile
#                        even when the profile of the app was left out. Only this file shows the difference.
set -euo pipefail

readonly APP_RULE='Lcom/nlab/reminder/'
readonly APK_PROFILE='assets/dexopt/baseline.prof'

fail() {
    echo "::error::$1"
    exit 1
}

check_rules() {
    [ -s "$1" ] || fail "$1 is missing or empty."
    local app_rules
    app_rules=$(grep -cF "$APP_RULE" "$1" || true)
    [ "$app_rules" -gt 0 ] || fail "$1 has no rule for the app code ($APP_RULE)."
    echo "$1: $(grep -c '' "$1") rules, $app_rules for the app code"
}

[ $# -eq 1 ] || [ $# -eq 3 ] || fail "Usage: $0 <profile-directory> [<release-apk> <merged-profile>]"

check_rules "$1/baseline-prof.txt"
check_rules "$1/startup-prof.txt"

if [ $# -eq 3 ]; then
    [ -s "$2" ] || fail "$2 is missing or empty."
    unzip -l "$2" "$APK_PROFILE" >/dev/null || fail "$2 does not package $APK_PROFILE."
    echo "$2: packages $APK_PROFILE"
    check_rules "$3"
fi
