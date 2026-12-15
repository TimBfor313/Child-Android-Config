<#
.SYNOPSIS
    ChildGuard Pixel 8 Provisioning Script (Windows PowerShell)
.DESCRIPTION
    Installs ChildGuard onto a connected Google Pixel 8 and assigns Android Device Owner
    privileges via ADB.
.PARAMETER ApkPath
    Optional path to ChildGuard APK. Defaults to the built debug APK.
.PARAMETER SkipAccountCheck
    Skip pre-flight verification that all accounts have been temporarily removed.
#>
param(
    [string]$ApkPath = "",
    [switch]$SkipAccountCheck
)

$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Split-Path -Parent $ScriptDir
$DefaultApk = Join-Path $RepoRoot "android-dpc\app\build\outputs\apk\debug\app-debug.apk"
$AdminComponent = "com.childguard.dpc/.ChildGuardAdminReceiver"
$PackageName = "com.childguard.dpc"

Write-Host "========================================================"
Write-Host " ChildGuard Pixel 8 Setup (Device Owner Provisioning)"
Write-Host "========================================================"

# 1. Check ADB
if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    Write-Error @"
'adb' is not installed or not in PATH.
Install Android Platform Tools on Windows:
  winget install Google.PlatformTools
Then reopen PowerShell and run this script again.
"@
    exit 1
}

# 2. Resolve APK
if ([string]::IsNullOrWhiteSpace($ApkPath)) {
    if (Test-Path $DefaultApk) {
        $ApkPath = $DefaultApk
    } elseif (Test-Path (Join-Path $RepoRoot "ChildGuard.apk")) {
        $ApkPath = Join-Path $RepoRoot "ChildGuard.apk"
    } else {
        Write-Host "[INFO] Built APK not found. Building debug APK with Gradle..."
        Push-Location (Join-Path $RepoRoot "android-dpc")
        try {
            & .\gradlew.bat assembleDebug
        } finally {
            Pop-Location
        }
        $ApkPath = $DefaultApk
    }
}

if (-not (Test-Path $ApkPath)) {
    Write-Error "APK not found: $ApkPath"
    exit 1
}
Write-Host "[OK] Using APK: $ApkPath"

# 3. Check connected device
adb start-server | Out-Null
$deviceLines = (adb devices) | Select-Object -Skip 1 | Where-Object { $_ -match "\tdevice$" }
if ($deviceLines.Count -eq 0) {
    Write-Error @"
No authorized Android device detected.
On your Pixel 8:
  1. Settings -> About phone -> tap 'Build number' 7 times
  2. Settings -> System -> Developer options -> enable 'USB debugging'
  3. Connect via USB and tap 'Allow' on the prompt
"@
    exit 1
} elseif ($deviceLines.Count -gt 1) {
    Write-Error "Multiple devices detected. Disconnect other devices so only the Pixel 8 is connected."
    exit 1
}

$Serial = ($deviceLines[0] -split "\t")[0].Trim()
$Model = (adb -s $Serial shell getprop ro.product.model).Trim()
$AndroidVer = (adb -s $Serial shell getprop ro.build.version.release).Trim()
Write-Host "[OK] Connected device: $Model (Android $AndroidVer, serial $Serial)"

# 4. Pre-flight checks: secondary users & accounts
$users = (adb -s $Serial shell pm list users) | Where-Object { $_ -match "UserInfo\{" }
if ($users.Count -gt 1) {
    Write-Host "[ERROR] Multiple user profiles detected:" -ForegroundColor Red
    $users | ForEach-Object { Write-Host "  $_" }
    Write-Error "Remove secondary/guest/work profiles before setting Device Owner."
    exit 1
}

if (-not $SkipAccountCheck) {
    $accounts = (adb -s $Serial shell dumpsys account) | Where-Object { $_ -match "Account \{" }
    if ($accounts.Count -gt 0) {
        Write-Host ""
        Write-Host "[ACTION REQUIRED] Android requires zero accounts while enabling Device Owner." -ForegroundColor Yellow
        Write-Host "Currently signed-in accounts on ${Model}:"
        $accounts | ForEach-Object { Write-Host "  $_" }
        Write-Host ""
        Write-Host "Note: Removing accounts temporarily does NOT uninstall existing games."
        Write-Host "Steps on your Pixel 8:"
        Write-Host "  1. Settings -> Passwords, passkeys & accounts"
        Write-Host "  2. Tap each account listed above -> Remove account"
        Write-Host "  3. Re-run this script. You will sign back into Gmail right after."
        exit 2
    }
    Write-Host "[OK] No active accounts blocking Device Owner provisioning."
}

# 5. Install ChildGuard APK
Write-Host "[STEP] Installing ChildGuard onto $Model..."
adb -s $Serial install -r $ApkPath
if ($LASTEXITCODE -ne 0) { throw "ADB install failed." }

# 6. Provision Device Owner
Write-Host "[STEP] Assigning Device Owner to $AdminComponent..."
adb -s $Serial shell dpm set-device-owner $AdminComponent
if ($LASTEXITCODE -ne 0) {
    Write-Error "Failed to set Device Owner. Ensure no accounts, work profiles, or Family Link supervision remain."
    exit 1
}

# 7. Launch ChildGuard
Write-Host "[STEP] Launching ChildGuard on your Pixel 8..."
adb -s $Serial shell am start -n "$PackageName/.MainActivity" | Out-Null

Write-Host ""
Write-Host "========================================================" -ForegroundColor Green
Write-Host " SUCCESS! Next steps on your Pixel 8:" -ForegroundColor Green
Write-Host "========================================================" -ForegroundColor Green
Write-Host "  1. In ChildGuard, tap 'Open Account Settings (Re-add Gmail)'"
Write-Host "     and sign back into your Gmail account for Google Play."
Write-Host "  2. Return to ChildGuard, set a 6-12 digit Parent PIN, and"
Write-Host "     tap 'Save PIN & Activate Strict Lockdown'."
Write-Host "  3. Run .\scripts\verify-lockdown.ps1 to verify every block."
Write-Host "  4. (Optional) Enable 'Block USB Debugging' inside ChildGuard."
Write-Host "========================================================" -ForegroundColor Green
