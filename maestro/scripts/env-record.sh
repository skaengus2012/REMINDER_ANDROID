#!/usr/bin/env bash
# Prints the device settings that a baseline run depends on, so the same
# conditions can be set again when the Compose list is compared.
#
# Usage: env-record.sh [APP_ID]   (default APP_ID: com.nlab.reminder.debug)
# Set ANDROID_SERIAL when more than one device is connected.
set -euo pipefail

ADB="${ADB:-adb}"
APP_ID="${1:-com.nlab.reminder.debug}"

shell() { "$ADB" shell "$@" | tr -d '\r'; }

echo "recorded_at: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
echo "device_model: $(shell getprop ro.product.model)"
echo "android_version: $(shell getprop ro.build.version.release)"
echo "sdk: $(shell getprop ro.build.version.sdk)"
# wm prints a Physical line and, when changed in settings, an Override line; keep both.
echo "screen_size: $(shell wm size | tr '\n' ';' | sed 's/;$//')"
echo "screen_density: $(shell wm density | tr '\n' ';' | sed 's/;$//')"
locale="$(shell getprop persist.sys.locale)"
[[ -n "$locale" ]] || locale="$(shell getprop ro.product.locale)"
echo "locale: $locale"
echo "font_scale: $(shell settings get system font_scale)"
echo "window_animation_scale: $(shell settings get global window_animation_scale)"
echo "transition_animation_scale: $(shell settings get global transition_animation_scale)"
echo "animator_duration_scale: $(shell settings get global animator_duration_scale)"
echo "long_press_timeout_ms: $(shell settings get secure long_press_timeout)"
echo "night_mode: $(shell cmd uimode night | sed 's/.*: //')"
echo "app_id: $APP_ID"
echo "app_version: $(shell dumpsys package "$APP_ID" | grep -m 1 versionName | sed 's/.*versionName=//')"
