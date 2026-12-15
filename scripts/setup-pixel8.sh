#!/usr/bin/env bash
set -euo pipefail

# ChildGuard Pixel 8 Provisioning Script (macOS / Linux)
# Installs ChildGuard and grants Android Device Owner privileges via ADB.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
DEFAULT_APK="$REPO_ROOT/android-dpc/app/build/outputs/apk/debug/app-debug.apk"
ADMIN_COMPONENT="com.childguard.dpc/.ChildGuardAdminReceiver"
PACKAGE_NAME="com.childguard.dpc"

APK_PATH=""
SKIP_ACCOUNT_CHECK=false

usage() {
  cat <<EOF
Usage: $(basename "$0") [OPTIONS]

Options:
  --apk <path>          Path to ChildGuard APK (default: built debug APK)
  --skip-account-check  Skip pre-flight check for signed-in accounts
  -h, --help            Show this help message
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --apk)
      APK_PATH="${2:-}"
      shift 2
      ;;
    --skip-account-check)
      SKIP_ACCOUNT_CHECK=true
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Unknown option: $1" >&2
      usage
      exit 1
      ;;
  esac
done

echo "========================================================"
echo " ChildGuard Pixel 8 Setup (Device Owner Provisioning)"
echo "========================================================"

# 1. Check ADB
if ! command -v adb >/dev/null 2>&1; then
  echo "[ERROR] 'adb' is not installed or not on PATH." >&2
  echo "Install Android Platform Tools first:" >&2
  echo "  macOS:  brew install android-platform-tools" >&2
  echo "  Ubuntu: sudo apt-get install -y adb" >&2
  exit 1
fi

# 2. Resolve APK
if [[ -z "$APK_PATH" ]]; then
  if [[ -f "$DEFAULT_APK" ]]; then
    APK_PATH="$DEFAULT_APK"
  elif [[ -f "$REPO_ROOT/ChildGuard.apk" ]]; then
    APK_PATH="$REPO_ROOT/ChildGuard.apk"
  else
    echo "[INFO] Built APK not found at $DEFAULT_APK."
    echo "[INFO] Attempting to build ChildGuard debug APK with Gradle..."
    (cd "$REPO_ROOT/android-dpc" && ./gradlew assembleDebug)
    APK_PATH="$DEFAULT_APK"
  fi
fi

if [[ ! -f "$APK_PATH" ]]; then
  echo "[ERROR] APK not found: $APK_PATH" >&2
  exit 1
fi
echo "[OK] Using APK: $APK_PATH"

# 3. Check connected device
adb start-server >/dev/null
mapfile -t DEVICES < <(adb devices | awk 'NR>1 && $2=="device" {print $1}')

if [[ ${#DEVICES[@]} -eq 0 ]]; then
  echo "[ERROR] No authorized Android device detected." >&2
  echo "On your Pixel 8:" >&2
  echo "  1. Settings -> About phone -> tap 'Build number' 7 times" >&2
  echo "  2. Settings -> System -> Developer options -> enable 'USB debugging'" >&2
  echo "  3. Connect via USB and tap 'Allow' on the RSA fingerprint prompt" >&2
  exit 1
elif [[ ${#DEVICES[@]} -gt 1 ]]; then
  echo "[ERROR] Multiple devices detected (${DEVICES[*]}). Unplug extras so only the Pixel 8 is connected." >&2
  exit 1
fi

SERIAL="${DEVICES[0]}"
MODEL="$(adb -s "$SERIAL" shell getprop ro.product.model | tr -d '\r')"
ANDROID_VER="$(adb -s "$SERIAL" shell getprop ro.build.version.release | tr -d '\r')"
echo "[OK] Connected device: $MODEL (Android $ANDROID_VER, serial $SERIAL)"

# 4. Pre-flight checks: secondary users & signed-in accounts
USER_COUNT="$(adb -s "$SERIAL" shell pm list users | grep -c "UserInfo{" || true)"
if [[ "$USER_COUNT" -gt 1 ]]; then
  echo "[ERROR] Multiple user profiles detected on this device:" >&2
  adb -s "$SERIAL" shell pm list users >&2
  echo "Remove secondary/guest/work profiles (Settings -> System -> Multiple users) before setting Device Owner." >&2
  exit 1
fi

if [[ "$SKIP_ACCOUNT_CHECK" == "false" ]]; then
  ACCOUNTS="$(adb -s "$SERIAL" shell dumpsys account | grep "Account {" | tr -d '\r' || true)"
  if [[ -n "$ACCOUNTS" ]]; then
    echo ""
    echo "[ACTION REQUIRED] Android requires zero accounts while enabling Device Owner."
    echo "Currently signed-in accounts on $MODEL:"
    echo "$ACCOUNTS"
    echo ""
    echo "Note: Removing accounts temporarily does NOT uninstall existing games."
    echo "Steps on your Pixel 8:"
    echo "  1. Open Settings -> Passwords, passkeys & accounts"
    echo "  2. Tap each account listed above -> Remove account"
    echo "  3. Re-run this script. You will sign back into Gmail right after."
    exit 2
  fi
  echo "[OK] No active accounts blocking Device Owner provisioning."
fi

# 5. Install ChildGuard APK
echo "[STEP] Installing ChildGuard onto $MODEL..."
adb -s "$SERIAL" install -r "$APK_PATH"

# 6. Provision Device Owner
echo "[STEP] Assigning Device Owner to $ADMIN_COMPONENT..."
if adb -s "$SERIAL" shell dpm set-device-owner "$ADMIN_COMPONENT"; then
  echo "[OK] Device Owner successfully set!"
else
  echo "[ERROR] Failed to set Device Owner." >&2
  echo "Common causes:" >&2
  echo "  - An account or work profile is still present on the phone" >&2
  echo "  - Another app (such as Google Family Link) is already supervising the phone" >&2
  exit 1
fi

# 7. Launch ChildGuard on Pixel 8
echo "[STEP] Launching ChildGuard on your Pixel 8..."
adb -s "$SERIAL" shell am start -n "$PACKAGE_NAME/.MainActivity" >/dev/null

echo ""
echo "========================================================"
echo " SUCCESS! Next steps on your Pixel 8:"
echo "========================================================"
echo "  1. In ChildGuard, tap 'Open Account Settings (Re-add Gmail)'"
echo "     and sign back into your Gmail account for Google Play."
echo "  2. Return to ChildGuard, set a 6-12 digit Parent PIN, and"
echo "     tap 'Save PIN & Activate Strict Lockdown'."
echo "  3. Run ./scripts/verify-lockdown.sh to verify every block."
echo "  4. (Optional) Enable 'Block USB Debugging' inside ChildGuard."
echo "========================================================"
