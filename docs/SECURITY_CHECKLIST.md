# Pixel 8 Security & Verification Checklist

Before handing the locked-down Pixel 8 to your child, walk through this 10-point verification test to confirm there are no gaps or unexpected bypasses.

---

## 1. Test Google Play Store Blocking
- [ ] **Attempt to install a free game:**
  - **Solution A (Family Link):** Play Store prompts *"Ask your parent"* and refuses to download without your remote approval or parent password/code.
  - **Solution B (ChildGuard):** Play Store icon is paused/grayed out (or if unpaused, attempting to install fails immediately with an admin/policy block).

## 2. Test In-App Purchase Protection
- [ ] Open a game with an in-app shop and tap a paid item.
- [ ] Confirm **purchase authentication** is required:
  - **Solution A:** Family Link requires approval for *"All content"*.
  - **Solution B:** Google Play Store → **Settings → Authentication → Require authentication for purchases → For all purchases through Google Play on this device** (and remove or require password on payment methods).

## 3. Test Browser & File Download Blocking
- [ ] Try opening **Google Chrome** and the **Google Search app** (including tapping the bottom Pixel search bar).
  - Both should be blocked/paused in Strict Mode.
- [ ] *(If you chose to leave Chrome unpaused in Solution B)* Navigate to `chrome://policy` inside Chrome and confirm `DownloadRestrictions` = `3` and `IncognitoModeAvailability` = `1`. Then test downloading any sample PDF/image — Chrome should immediately block the download.

## 4. Test In-Game Ad / WebView Links
- [ ] Open one of your child's games and tap a link (like "Privacy Policy" or an ad banner).
- [ ] Confirm that if it redirects to Chrome or Play Store, both are blocked and nothing can be downloaded or installed.

## 5. Test APK Sideloading Block
- [ ] Try opening **Files by Google** (should be paused/blocked).
- [ ] Confirm **Install unknown apps** is disabled/blocked by admin policy in **Settings → Apps → Special app access → Install unknown apps**.

## 6. Test Parent Privacy (Especially When Using Solution B with Parent Gmail)
- [ ] Confirm **Gmail**, **Google Photos**, **Google Drive**, **Calendar**, **Contacts**, **Google Wallet**, **Messages**, and **YouTube** are paused/blocked (Solution B) or not signed into your parent account (Solution A).
- [ ] In **Settings → Passwords, passkeys & accounts → [Your Gmail] → Account sync**, turn OFF sync for Gmail, Contacts, Calendar, and Drive if you don't need them synced to the child's Pixel 8.

## 7. Test Account & User Profile Escape Routes
- [ ] Open **Settings → Passwords, passkeys & accounts → Add account**: confirm adding another Gmail account is blocked.
- [ ] Open **Settings → System → Multiple users**: confirm creating a **Guest** or secondary user is blocked.

## 8. Test Safe Mode & Reboot Persistence
- [ ] Press and hold the **Power** button → long-press **Restart**: confirm Safe Mode is blocked (or re-enforces all locks after rebooting).
- [ ] Perform a normal **Restart** of the Pixel 8 and verify every download block is still active immediately after boot.

## 9. Test Game Playability
- [ ] Launch each of your child's approved games to verify they load, sign in, and play smoothly over Wi-Fi.
- [ ] *(Solution B only)* If a specific paid game fails Play Store license verification while Play Store is paused, toggle OFF *"Pause Play Store icon while locked"* inside ChildGuard — `DISALLOW_INSTALL_APPS` still blocks 100% of downloads.

## 10. Wi-Fi-Only Pixel 8 Hardening Tips
- [ ] **Airplane Mode + Wi-Fi ON:** Since the Pixel 8 has no mobile service, enable Airplane mode and then turn Wi-Fi back ON to dramatically extend battery life and avoid "No SIM / Emergency calls only" clutter.
- [ ] **Family-Safe Private DNS:** Go to **Settings → Network & internet → Private DNS → Private DNS provider hostname** and enter:
  - `family.adguard-dns.com` (free, blocks ads, trackers, phishing, and adult domains across all games), **or**
  - Your personal [NextDNS](https://nextdns.io/) hostname if you want per-domain allowlists and logs.
- [ ] **Turn off USB Debugging when finished:**
  - **Solution A:** Disabled in Family Link → Device settings.
  - **Solution B:** Enable **"Block USB Debugging (ADB)"** inside ChildGuard → Parent Access after running `scripts/verify-lockdown.sh` (or `.ps1`).
