# Pixel 8 Child Gaming Lockdown (`Child-Android-Config`)

A complete, strict lockdown toolkit for a **Wi-Fi-only Google Pixel 8** so your child can play approved games freely, while **blocking all app installs, APK sideloading, and file downloads** until a parent verifies with a PIN or parent authorization.

This repository provides **two complete solutions** so you can choose the one that best fits how you want to manage Google accounts on the phone:

| Feature | Solution A: Google Family Link (Native) | Solution B: ChildGuard DPC (Included App + ADB) |
| :--- | :--- | :--- |
| **Best when...** | You want an official, no-PC Google solution and are ready to give your child their own supervised Google account. | You want to **keep your existing parent Gmail account** on the Pixel 8 (preserving existing games/saves) with a local **Parent PIN**. |
| **Blocks Play Store installs (free & paid)** | Yes — requires parent approval on your phone or Parent Access Code on the Pixel 8 | Yes — OS-level `DISALLOW_INSTALL_APPS` + optional paused Play Store icon until Parent PIN is entered |
| **Blocks APK sideloading** | Yes ("Apps from unknown sources" locked off) | Yes (`DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY` + Play Protect managed policy) |
| **Blocks browser & file downloads** | Yes — block Chrome/browsers completely in Family Link | Yes — Chrome Enterprise `DownloadRestrictions = 3` (blocks **all** file downloads) + pauses browsers & file managers |
| **Protects parent's Gmail / Photos / Drive** | Naturally isolated (child uses separate child account) | Built-in toggle pauses Gmail, Photos, Drive, Calendar, Contacts, Wallet, Messages, YouTube & Google Search app |
| **Verification method** | Remote notification on parent's phone, or Parent password / Access Code on Pixel 8 | **6–12 digit Parent PIN** right on the Pixel 8 (works offline, brute-force lockout, auto-relocks in 15/30 min) |
| **Requires a computer for setup?** | No (phone only) | Yes — one-time 5-minute USB cable setup via ADB |
| **Time limits & bedtime schedules** | Built into Family Link | Not included (focused strictly on download/app lockdown) |

> **Important Note on Your Parent Gmail Account:**
> Because your Pixel 8 currently has **your personal Gmail account** signed in for Google Play:
> - Choose **[Solution B (ChildGuard DPC)](docs/SOLUTION_B_DEVICE_OWNER.md)** if you want to **keep your Gmail account and installed games on the Pixel 8** while locking down all downloads behind a local PIN and hiding your personal Google apps (Gmail, Photos, Drive, etc.) from your child.
> - Choose **[Solution A (Google Family Link)](docs/SOLUTION_A_FAMILY_LINK.md)** if you prefer switching the Pixel 8 to a **dedicated child Google account** (you can still share paid games for free via Google Play Family Library) and want remote screen-time controls from your own phone.
> - **Do not combine both on the same device** — Android does not allow Google Family Link supervision and a custom Device Owner app to run simultaneously.

---

## Repository Contents

```text
Child-Android-Config/
├── README.md                          # Overview & decision guide (this file)
├── docs/
│   ├── SOLUTION_A_FAMILY_LINK.md      # Step-by-step Google Family Link strict lockdown guide
│   ├── SOLUTION_B_DEVICE_OWNER.md     # Step-by-step ChildGuard PIN-protected DPC setup & daily guide
│   └── SECURITY_CHECKLIST.md          # 10-point parent verification checklist & Wi-Fi-only tips
├── scripts/
│   ├── setup-pixel8.sh                # Automated macOS / Linux ADB provisioning script
│   ├── setup-pixel8.ps1               # Automated Windows PowerShell ADB provisioning script
│   ├── verify-lockdown.sh             # macOS / Linux lockdown audit script
│   └── verify-lockdown.ps1            # Windows PowerShell lockdown audit script
├── android-dpc/                       # Full Kotlin source & Gradle project for ChildGuard DPC
└── .github/workflows/build-apk.yml    # GitHub Actions CI that tests & builds ChildGuard APK
```

---

## Quick Start

### Option A — Google Family Link (No PC Needed)
Follow **[`docs/SOLUTION_A_FAMILY_LINK.md`](docs/SOLUTION_A_FAMILY_LINK.md)** from start to finish (~15–20 minutes).

### Option B — ChildGuard PIN-Protected Device Owner (Keeps Parent Gmail)
1. Follow **[`docs/SOLUTION_B_DEVICE_OWNER.md`](docs/SOLUTION_B_DEVICE_OWNER.md)**.
2. Connect the Pixel 8 via USB and run the automated provisioning script:
   - **macOS / Linux:**
     ```bash
     ./scripts/setup-pixel8.sh
     ```
   - **Windows (PowerShell):**
     ```powershell
     .\scripts\setup-pixel8.ps1
     ```
3. Re-add your Gmail account, create your 6–12 digit Parent PIN inside **ChildGuard**, and tap **Save PIN & Activate Strict Lockdown**.
4. Verify all locks with `./scripts/verify-lockdown.sh` (or `.\scripts\verify-lockdown.ps1`) and run through **[`docs/SECURITY_CHECKLIST.md`](docs/SECURITY_CHECKLIST.md)**.
