<#
.SYNOPSIS
    ChildGuard Pixel 8 Lockdown Audit Script (Windows PowerShell)
.DESCRIPTION
    Audits Device Owner status, Android user restrictions, Chrome DownloadRestrictions,
    and paused packages on a connected Pixel 8.
#>
$ErrorActionPreference = "Stop"

if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    Write-Error "'adb' is not installed or not in PATH."
    exit 1
}

$deviceLines = (adb devices) | Select-Object -Skip 1 | Where-Object { $_ -match "\tdevice$" }
if ($deviceLines.Count -ne 1) {
    Write-Error "Expected exactly 1 authorized Pixel 8 device connected via USB (found $($deviceLines.Count))."
    exit 1
}

$Serial = ($deviceLines[0] -split "\t")[0].Trim()
$Model = (adb -s $Serial shell getprop ro.product.model).Trim()
Write-Host "Auditing Pixel 8 Lockdown on: $Model ($Serial)"
Write-Host "--------------------------------------------------------"

$DpmDump = (adb -s $Serial shell dumpsys device_policy) -join "`n"
$UserDump = (adb -s $Serial shell dumpsys user) -join "`n"

$script:Pass = 0
$script:Warn = 0
$script:Fail = 0

function Check-Pattern {
    param([string]$Label, [string]$Haystack, [string]$Pattern, [string]$Severity = "FAIL")
    if ($Haystack -match [regex]::Escape($Pattern)) {
        Write-Host "[PASS] $Label" -ForegroundColor Green
        $script:Pass++
    } elseif ($Severity -eq "WARN") {
        Write-Host "[WARN] $Label (not enabled — optional or currently unlocked)" -ForegroundColor Yellow
        $script:Warn++
    } else {
        Write-Host "[FAIL] $Label" -ForegroundColor Red
        $script:Fail++
    }
}

Check-Pattern "ChildGuard is Device Owner" $DpmDump "com.childguard.dpc/.ChildGuardAdminReceiver" "FAIL"
Check-Pattern "App installations blocked (no_install_apps)" $UserDump "no_install_apps" "FAIL"
Check-Pattern "Unknown APK sideloading blocked globally" $UserDump "no_install_unknown_sources_globally" "FAIL"
Check-Pattern "Play Protect app verification enforced" $UserDump "ensure_verify_apps" "FAIL"
Check-Pattern "Adding guest/secondary users blocked" $UserDump "no_add_user" "WARN"
Check-Pattern "Adding/removing accounts blocked" $UserDump "no_modify_accounts" "WARN"
Check-Pattern "Safe Mode reboot blocked" $UserDump "no_safe_boot" "WARN"
Check-Pattern "Uninstalling games blocked" $UserDump "no_uninstall_apps" "WARN"

if ($UserDump -match "DownloadRestrictions=3" -or $DpmDump -match "DownloadRestrictions.*3") {
    Write-Host "[PASS] Chrome DownloadRestrictions=3 (all file downloads blocked)" -ForegroundColor Green
    $script:Pass++
} else {
    Write-Host "[WARN] Could not confirm Chrome DownloadRestrictions=3 in dumpsys (verify at chrome://policy)" -ForegroundColor Yellow
    $script:Warn++
}

foreach ($pkg in @("com.android.vending", "com.android.chrome", "com.google.android.gm", "com.google.android.apps.photos")) {
    $pkgDump = (adb -s $Serial shell dumpsys package $pkg) -join "`n"
    if ($pkgDump -match "suspended=true") {
        Write-Host "[PASS] Package paused/suspended: $pkg" -ForegroundColor Green
        $script:Pass++
    } else {
        Write-Host "[WARN] Package not suspended: $pkg (not installed or toggle disabled)" -ForegroundColor Yellow
        $script:Warn++
    }
}

Write-Host "--------------------------------------------------------"
Write-Host "Summary: $($script:Pass) PASS | $($script:Warn) WARN | $($script:Fail) FAIL"

if ($script:Fail -gt 0) {
    Write-Host "Action needed: Open ChildGuard on your Pixel 8 and tap 'Lock Now (Re-enable Strict Mode)'." -ForegroundColor Red
    exit 1
}

Write-Host "Tip: Once satisfied, open ChildGuard -> Parent Access -> enable 'Block USB Debugging (ADB)'."
