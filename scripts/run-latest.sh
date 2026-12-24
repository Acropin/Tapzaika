#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

APP_ID="com.acropin.owner"
LEGACY_APP_ID="com.example"
MAIN_ACTIVITY="${APP_ID}/.MainActivity"
APK_PATH="app/build/outputs/apk/debug/app-debug.apk"
STAGED_APK_PATH=".build-outputs/app-debug.apk"
REQUIRE_DEVICE=false

if [[ "${1:-}" == "--require-device" ]]; then
  REQUIRE_DEVICE=true
fi

BUILD_TIME="$(date -u +'%Y-%m-%d %H:%M:%S UTC')"

echo "==> [1/5] Cleaning stale APK outputs..."
rm -rf app/build/outputs/apk "$STAGED_APK_PATH"
./gradlew :app:clean --no-configuration-cache

echo "==> [2/5] Building fresh debug APK (BUILD_TIME=${BUILD_TIME})..."
./gradlew :app:assembleDebug \
  --no-build-cache \
  --no-configuration-cache \
  -PacropinBuildTime="${BUILD_TIME}"

if [[ ! -f "$APK_PATH" ]]; then
  echo "ERROR: Expected APK not found at $APK_PATH" >&2
  exit 1
fi

echo "==> [3/5] Staging fresh APK to ${STAGED_APK_PATH}..."
mkdir -p "$(dirname "$STAGED_APK_PATH")"
cp -f "$APK_PATH" "$STAGED_APK_PATH"

AAPT2_BIN=""
if [[ -d "/opt/android/sdk/build-tools" ]]; then
  AAPT2_BIN="$(find /opt/android/sdk/build-tools -name aapt2 2>/dev/null | sort -V | tail -n 1 || true)"
elif [[ -n "${ANDROID_HOME:-}" && -d "${ANDROID_HOME}/build-tools" ]]; then
  AAPT2_BIN="$(find "${ANDROID_HOME}/build-tools" -name aapt2 2>/dev/null | sort -V | tail -n 1 || true)"
elif [[ -n "${ANDROID_SDK_ROOT:-}" && -d "${ANDROID_SDK_ROOT}/build-tools" ]]; then
  AAPT2_BIN="$(find "${ANDROID_SDK_ROOT}/build-tools" -name aapt2 2>/dev/null | sort -V | tail -n 1 || true)"
fi

if [[ -n "$AAPT2_BIN" && -x "$AAPT2_BIN" ]]; then
  echo "==> Built APK badging:"
  "$AAPT2_BIN" dump badging "$APK_PATH" | grep -E "^(package:|launchable-activity:)" || true
fi

if ! command -v adb >/dev/null 2>&1; then
  echo "==> [4/5] adb not found on PATH; fresh APK built and staged at ${APK_PATH} and ${STAGED_APK_PATH}."
  if [[ "$REQUIRE_DEVICE" == "true" ]]; then
    exit 1
  fi
  exit 0
fi

DEVICE_SERIAL="$(adb devices 2>/dev/null | awk 'NR>1 && $2=="device" {print $1; exit}')"
if [[ -z "$DEVICE_SERIAL" ]]; then
  echo "==> [4/5] No adb device/emulator attached in this shell."
  echo "    Fresh APK ready at: ${APK_PATH} (staged at ${STAGED_APK_PATH})"
  echo "    When an emulator/device is attached, run again to execute:"
  echo "      adb uninstall ${APP_ID}"
  echo "      adb install -r -d ${APK_PATH}"
  echo "      adb shell pm clear ${APP_ID}"
  echo "      adb shell am start -W -n ${MAIN_ACTIVITY} -a android.intent.action.MAIN -c android.intent.category.LAUNCHER"
  if [[ "$REQUIRE_DEVICE" == "true" ]]; then
    exit 1
  fi
  exit 0
fi

echo "==> [4/5] Uninstalling previous installs & clearing data on ${DEVICE_SERIAL}..."
adb -s "$DEVICE_SERIAL" uninstall "$APP_ID" >/dev/null 2>&1 || true
adb -s "$DEVICE_SERIAL" uninstall "$LEGACY_APP_ID" >/dev/null 2>&1 || true

echo "==> [5/5] Installing fresh APK & launching ${MAIN_ACTIVITY}..."
adb -s "$DEVICE_SERIAL" install -r -d "$APK_PATH"
adb -s "$DEVICE_SERIAL" shell pm clear "$APP_ID" >/dev/null 2>&1 || true
adb -s "$DEVICE_SERIAL" shell am start -W -n "$MAIN_ACTIVITY" \
  -a android.intent.action.MAIN \
  -c android.intent.category.LAUNCHER

echo "==> Done! Running ${APP_ID} (built ${BUILD_TIME})."
