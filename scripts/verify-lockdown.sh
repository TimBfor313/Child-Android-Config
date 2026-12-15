#!/usr/bin/env bash
set -euo pipefail

# ChildGuard Pixel 8 Lockdown Audit Script (macOS / Linux)
# Verifies Device Owner, OS user restrictions, Chrome DownloadRestrictions, and paused apps.

if ! command -v adb >/dev/null 2>&1; then
  echo "[ERROR] 'adb' is not installed or not on PATH." >&2
  exit 1
fi

mapfile -t DEVICES < <(adb devices | awk 'NR>1 && $2=="device" {print $1}')
if [[ ${#DEVICES[@]} -ne 1 ]]; then
  echo "[ERROR] Expected exactly 1 authorized Pixel 8 device connected via USB (found ${#DEVICES[@]})." >&2
  exit 1
fi

SERIAL="${DEVICES[0]}"
MODEL="$(adb -s "$SERIAL" shell getprop ro.product.model | tr -d '\r')"
echo "Auditing Pixel 8 Lockdown on: $MODEL ($SERIAL)"
echo "--------------------------------------------------------"

DPM_DUMP="$(adb -s "$SERIAL" shell dumpsys device_policy | tr -d '\r')"
USER_DUMP="$(adb -s "$SERIAL" shell dumpsys user | tr -d '\r')"

PASS=0
WARN=0
FAIL=0

check_pattern() {
  local label="$1"
  local haystack="$2"
  local pattern="$3"
  local severity="${4:-FAIL}"
  if grep -q "$pattern" <<<"$haystack"; then
    echo "[PASS] $label"
    PASS=$((PASS + 1))
  elif [[ "$severity" == "WARN" ]]; then
    echo "[WARN] $label (not enabled — optional or currently unlocked)"
    WARN=$((WARN + 1))
  else
    echo "[FAIL] $label"
    FAIL=$((FAIL + 1))
  fi
}

check_pattern "ChildGuard is Device Owner" "$DPM_DUMP" "com.childguard.dpc/.ChildGuardAdminReceiver" "FAIL"
check_pattern "App installations blocked (no_install_apps)" "$USER_DUMP" "no_install_apps" "FAIL"
check_pattern "Unknown APK sideloading blocked globally" "$USER_DUMP" "no_install_unknown_sources_globally" "FAIL"
check_pattern "Play Protect app verification enforced" "$USER_DUMP" "ensure_verify_apps" "FAIL"
check_pattern "Adding guest/secondary users blocked" "$USER_DUMP" "no_add_user" "WARN"
check_pattern "Adding/removing accounts blocked" "$USER_DUMP" "no_modify_accounts" "WARN"
check_pattern "Safe Mode reboot blocked" "$USER_DUMP" "no_safe_boot" "WARN"
check_pattern "Uninstalling games blocked" "$USER_DUMP" "no_uninstall_apps" "WARN"

# Verify Chrome DownloadRestrictions managed configuration
CHROME_POLICY="$(adb -s "$SERIAL" shell dumpsys user | grep -A 25 "com.android.chrome" || true)"
if grep -q "DownloadRestrictions=3" <<<"$CHROME_POLICY" || grep -q "DownloadRestrictions.*3" <<<"$DPM_DUMP"; then
  echo "[PASS] Chrome DownloadRestrictions=3 (all file downloads blocked)"
  PASS=$((PASS + 1))
else
  echo "[WARN] Could not confirm Chrome DownloadRestrictions=3 in dumpsys (verify inside Chrome at chrome://policy)"
  WARN=$((WARN + 1))
fi

# Check suspended status of key apps
for pkg in com.android.vending com.android.chrome com.google.android.gm com.google.android.apps.photos; do
  PKG_DUMP="$(adb -s "$SERIAL" shell dumpsys package "$pkg" 2>/dev/null | tr -d '\r' || true)"
  if grep -q "suspended=true" <<<"$PKG_DUMP"; then
    echo "[PASS] Package paused/suspended: $pkg"
    PASS=$((PASS + 1))
  else
    echo "[WARN] Package not suspended: $pkg (either not installed or toggle disabled)"
    WARN=$((WARN + 1))
  fi
done

echo "--------------------------------------------------------"
echo "Summary: $PASS PASS | $WARN WARN | $FAIL FAIL"

if [[ "$FAIL" -gt 0 ]]; then
  echo "Action needed: Open ChildGuard on your Pixel 8 and tap 'Lock Now (Re-enable Strict Mode)'."
  exit 1
fi

echo "Tip: Once satisfied, open ChildGuard -> Parent Access -> enable 'Block USB Debugging (ADB)'."
