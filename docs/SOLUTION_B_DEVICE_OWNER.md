# Solution B: ChildGuard PIN-Protected Device Owner Lockdown (Pixel 8)

This guide enables **ChildGuard**, the custom Android **Device Owner** app included in this repository (`android-dpc/`), on your **Google Pixel 8**.

### Why Choose Solution B for Your Setup?
- **Keeps your existing parent Gmail account and installed games** on the Pixel 8 (no need to create a second Google account or lose local game saves).
- **100% local Parent PIN verification** (6–12 digits, PBKDF2-HMAC-SHA256 hashed, persistent brute-force cooldown) — works directly on the Pixel 8 without needing a second phone.
- **OS-level Strict Download Blocking:**
  - Blocks all Google Play & app installations (`DISALLOW_INSTALL_APPS`).
  - Blocks all APK sideloading globally (`DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY` + Play Protect managed policy).
  - Enforces **Chrome Enterprise `DownloadRestrictions = 3`** (blocks *all* file downloads inside Chrome) AND pauses Chrome, third-party browsers, and file managers.
  - **Protects your personal Gmail account data** by pausing Gmail, Google Photos, Google Drive, Docs/Sheets/Slides, Calendar, Contacts, Keep, Google Wallet, Messages, YouTube, and the Google Search app while locked.
  - Blocks creating Guest/secondary user profiles, adding/removing accounts, uninstalling games, and Safe Mode reboots.
- **Auto-Relocking Parent Sessions:** Enter your Parent PIN → unlock downloads for **15 or 30 minutes** → install/update games in Play Store → tap **Lock Now** (or let the timer auto-relock automatically, even across reboots).

> **Important:** Android allows only **one** device supervisor. Do not run Google Family Link and ChildGuard Device Owner at the same time.

---

## Prerequisites

1. **Google Pixel 8** (Android 14 / 15 / 16+) + a **USB-C data cable**.
2. A **Mac, Windows, or Linux computer** (needed only for the one-time 5-minute setup).
3. **Android Platform Tools (`adb`)** installed on your computer:
   - **macOS:** `brew install android-platform-tools`
   - **Windows (PowerShell):** `winget install Google.PlatformTools`
   - **Ubuntu / Debian Linux:** `sudo apt-get install -y adb`
4. **The `ChildGuard` APK**, obtained in either of two ways:
   - **Easiest (No Android Studio needed):** Download `ChildGuard-Pixel8-APK` from this repository's **GitHub Actions** tab (the workflow in `.github/workflows/build-apk.yml` automatically builds and tests it on every push) and save it as `ChildGuard.apk` in the repo root.
   - **Build locally:** From `android-dpc/`, run `./gradlew assembleDebug` (macOS/Linux) or `.\gradlew.bat assembleDebug` (Windows). The APK is generated at `android-dpc/app/build/outputs/apk/debug/app-debug.apk`.

---

## Step 1: Enable USB Debugging on the Pixel 8 (1 minute)

1. On the Pixel 8, open **Settings → About phone**.
2. Scroll to the bottom and tap **Build number** **7 times** until it says *"You are now a developer!"* (enter your screen lock PIN if asked).
3. Go back to **Settings → System → Developer options**.
4. Turn **USB debugging** **ON**.
5. Plug the Pixel 8 into your computer with a USB-C cable. When the phone shows *"Allow USB debugging?"*, check **Always allow from this computer** and tap **Allow**.

---

## Step 2: Temporarily Remove Accounts from the Pixel 8 (1 minute)

Android's security model requires **zero accounts** and **no secondary/guest users** during the moment `dpm set-device-owner` runs.

> **Will this delete my child's games?**
> **No.** Temporarily removing your Gmail account does **not** uninstall apps or erase local game data. You will sign right back into your Gmail account 60 seconds later in Step 4. (As a precaution, make sure cloud-synced games are synced before starting.)

1. On the Pixel 8, go to **Settings → Passwords, passkeys & accounts**.
2. Tap your **Google (Gmail) account** → **Remove account** → confirm.
3. Remove any other accounts listed on that screen (e.g., WhatsApp, Microsoft, secondary Gmail) until the list is empty.
4. Check **Settings → System → Multiple users**: ensure there are no Guest or secondary user profiles (remove any if present).

---

## Step 3: Run the Automated Provisioning Script (1 minute)

From the root of this repository on your computer:

- **macOS / Linux:**
  ```bash
  ./scripts/setup-pixel8.sh
  ```
  *(Or pass an explicit APK path: `./scripts/setup-pixel8.sh --apk ~/Downloads/app-debug.apk`)*

- **Windows (PowerShell):**
  ```powershell
  .\scripts\setup-pixel8.ps1
  ```
  *(Or pass an explicit APK path: `.\scripts\setup-pixel8.ps1 -ApkPath "$HOME\Downloads\app-debug.apk"`)*

The script automatically:
1. Verifies your Pixel 8 is connected via ADB and no accounts/extra users remain.
2. Installs **ChildGuard** (`com.childguard.dpc`).
3. Runs `adb shell dpm set-device-owner com.childguard.dpc/.ChildGuardAdminReceiver`.
4. Launches **ChildGuard** directly on your Pixel 8 screen.

---

## Step 4: Re-Add Your Gmail Account & Activate Strict Lockdown (2 minutes)

On the **Pixel 8** (ChildGuard is now open showing **"Device Owner Active — Finish Setup"**):

1. Tap **"Open Account Settings (Re-add Gmail)"** inside ChildGuard.
2. Sign back into **your parent Gmail account** so Google Play Store has access to all your games.
   - *(Tip: While signing in, you can turn OFF sync for Gmail/Contacts/Calendar in Settings → Passwords & accounts → your Google account → Account sync, for extra privacy on top of ChildGuard pausing those apps!)*
3. Also open **Google Play Store** once → tap your profile icon → **Settings → Authentication → Require authentication for purchases → For all purchases through Google Play on this device** (extra defense against in-app purchases).
4. Return to **ChildGuard**.
5. Enter and confirm a **6–12 digit Parent PIN** (something your child cannot guess).
6. Tap **"Save PIN & Activate Strict Lockdown"**.

Your Pixel 8 is now locked down! You will see:
- Green banner: **"Protected — All Downloads Blocked"**.
- Play Store, Chrome, Files, Gmail, Photos, Drive, YouTube, and other configured apps appear grayed out (paused) and cannot be opened.
- All approved games remain colorful and playable!

---

## Step 5: Audit Lockdown & Disable USB Debugging

1. While the USB cable is still plugged in, run the audit script on your computer:
   - **macOS / Linux:** `./scripts/verify-lockdown.sh`
   - **Windows:** `.\scripts\verify-lockdown.ps1`
2. Confirm every required check reports **`[PASS]`**.
3. On the Pixel 8, open **ChildGuard → Parent Access (Enter PIN)** → turn ON:
   - **`Block USB Debugging (ADB)`** (prevents anyone from using ADB over USB).
   - *(Optional)* **`Block Factory Reset from Settings`** (prevents wiping the phone from Settings).
4. Tap **Save & Apply Rules**, then tap **Close Parent Controls**.
5. Unplug the USB cable and run through **[`docs/SECURITY_CHECKLIST.md`](SECURITY_CHECKLIST.md)**.

---

## Daily Parent Workflow: Installing or Updating a Game

Whenever your child asks to download a new game (or a game needs an update):

1. Open **ChildGuard** on the Pixel 8.
2. Tap **Parent Access (Enter PIN)** and enter your Parent PIN.
3. Tap **Unlock 15 min** (or **Unlock 30 min**).
   - Google Play Store immediately unpauses and app installations are enabled.
   - A persistent notification appears showing the auto-relock time and a **Lock Now** button.
   - *(Note: Even while unlocked, unknown-source APK sideloading and Chrome `DownloadRestrictions=3` stay blocked!)*
4. Open **Google Play Store**, install/update the game, and let it finish downloading.
5. Swipe down the notification shade and tap **Lock Now** (or open ChildGuard and tap **Lock Downloads Now**).
   - If you forget, ChildGuard automatically re-locks everything when the timer expires — even if the phone reboots.

---

## Troubleshooting & FAQ

### A paid game says it can't verify its Google Play license while locked
Some games check `com.android.vending` at launch and don't like Play Store being suspended:
1. Open **ChildGuard → Parent Access (Enter PIN)**.
2. Turn **OFF** **"Pause Play Store icon while locked"** and tap **Save & Apply Rules**.
3. Play Store will remain openable for licensing, **but `DISALLOW_INSTALL_APPS` is STILL enforced at the OS level**, so tapping Install on any app or game in Play Store is immediately blocked by Android!

### I want my child to use YouTube or Chrome (without being able to download files)
- **Chrome with zero downloads:** Turn OFF *"Block web browsers & file managers"* in ChildGuard. ChildGuard **still keeps `DownloadRestrictions = 3`** active on Chrome, so your child can browse web pages (with SafeSearch forced ON and Incognito disabled) while **every file download in Chrome is blocked**. You can verify this by opening `chrome://policy` inside Chrome.
- **Note:** Because your parent Gmail is signed in, if you unpause Chrome, make sure Chrome Sync is signed out or turned off so your child cannot access your saved passwords/bookmarks.

### How do I completely remove ChildGuard later?
ChildGuard includes a clean, PIN-gated uninstall flow (no factory reset required on supported Android builds):
1. Open **ChildGuard → Parent Access (Enter PIN)**.
2. Scroll to **Parent Maintenance** → tap **"Remove Device Owner & Uninstall ChildGuard"**.
3. Confirm and re-enter your Parent PIN. ChildGuard clears all user restrictions, unpauses all apps, removes managed Chrome/Play policies, and calls Android's `clearDeviceOwnerApp()`.
4. **Reboot the Pixel 8 once**, then uninstall ChildGuard normally from **Settings → Apps → ChildGuard → Uninstall**.
   *(Fallback: If a future Android OS update ever disables `clearDeviceOwnerApp()`, a standard factory reset returns the Pixel 8 to an unmanaged state.)*

### What if I forget my Parent PIN?
For security, the PIN is stored only as a one-way salted `PBKDF2-HMAC-SHA256` hash (there is no backdoor or plaintext recovery). Write your PIN down in your password manager! If forgotten, the only recovery is a hardware recovery factory reset (which requires your Google account credentials via Android Factory Reset Protection afterward).
