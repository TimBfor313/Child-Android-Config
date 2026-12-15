# Solution A: Google Family Link + Strict Download Lockdown (Pixel 8)

This guide configures a **Wi-Fi-only Google Pixel 8** using Google's built-in **Family Link** parental controls so your child can play only approved games and **cannot download apps, games, APKs, or browser files** without your explicit approval.

> **Important — Read Before Starting (Parent Gmail Account):**
> Google Family Link cannot supervise an adult Gmail account without risking account-age lockouts, and leaving your personal Gmail signed in exposes your emails, Google Photos, Drive, and saved passwords.
>
> - **Use this guide** if you want to switch the Pixel 8 to a **free child Google account** managed from your own phone (paid games from your account can still be shared for free via **Google Play Family Library**).
> - **Use [Solution B (ChildGuard DPC)](SOLUTION_B_DEVICE_OWNER.md) instead** if you want to **keep your personal Gmail account** signed in on the Pixel 8 with a local Parent PIN.

---

## Step 1: Prepare Game Saves & Family Library (5 minutes)

Before removing your Gmail account from the Pixel 8:

1. **Back up game accounts:** For games with their own login (e.g., Roblox, Minecraft/Microsoft account, Supercell ID, Epic Games, Nintendo), confirm you know the username/password so you can sign back in after switching accounts.
   *(Note: Offline-only saves tied strictly to your personal Google Play Games profile will not transfer to a new child Google account.)*
2. **Enable Google Play Family Library** (so you don't re-buy paid games):
   - On your own phone, open **Google Play Store** → tap your profile icon → **Settings → Family → Sign up for Family Library**.
   - Turn on sharing for eligible paid games you want your child to install on the Pixel 8.

---

## Step 2: Create a Supervised Child Account in Family Link

On **your own phone** (Android or iPhone):

1. Install and open **Google Family Link** (or go to `https://families.google.com`).
2. Sign in with **your parent Google account**.
3. Tap **Add a child** (or **Create a Google Account for your child**) and follow the prompts to create a dedicated child Gmail account (e.g., `childname@gmail.com`).
4. Note your child's new email and password (keep the password private so your child cannot sign in elsewhere).

---

## Step 3: Switch the Pixel 8 to the Child's Supervised Account

On the **Pixel 8**:

### Option 3A — Clean Start (Recommended, Most Reliable)
1. Go to **Settings → System → Reset options → Erase all data (factory reset)**.
2. During Pixel 8 setup, connect to Wi-Fi and sign in with your **child's new Google account** (do **not** sign in with your personal Gmail).
3. When prompted, enter **your parent Google account** credentials to link the Pixel 8 to Family Link supervision.

### Option 3B — Without Factory Reset
1. Go to **Settings → Passwords, passkeys & accounts**.
2. Tap your personal Gmail account → **Remove account**.
3. Go to **Settings → Google → Parental controls → Get started → Child or teen**.
4. Sign in with your **child's new Google account** and authorize supervision with your parent Google account.
5. Uninstall any leftover personal apps (Gmail, Photos, Drive, etc.) you don't want on the phone.

---

## Step 4: Require Parent Approval for ALL Play Store Downloads

On **your parent phone**, open **Google Family Link**:

1. Select your **child's profile** at the top left.
2. Tap **Controls → Content restrictions → Google Play**.
3. Under **Purchases & download approvals**, tap **Require approval for** → select **`All content`**.
   - This forces approval for **every free game, paid game, and in-app purchase** (not just paid items!).
4. *(Recommended)* Under **Apps & games**, set the maturity rating filter appropriate for your child's age (e.g., **Everyone** or **Everyone 10+**).

### Important Play Store Loophole Check
On the **Pixel 8**, open **Google Play Store** → tap profile icon → **Manage apps & device → Manage → Installed → change to "Not installed"**:
- If any old/unwanted apps appear in the account's previous download history, select and delete them from history so they can't be re-downloaded silently.

---

## Step 5: Block Sideloading, Developer Options & Account Changes

In **Google Family Link** on your parent phone:

1. Select your **child** → **Controls → Devices → Pixel 8**.
2. Verify all of the following are **OFF / Blocked**:
   - **Apps from unknown sources:** **OFF** (blocks installing any `.apk` file).
   - **Developer options:** **OFF** (blocks USB debugging and system tweaks).
   - **Add/remove users:** **OFF** (blocks creating Guest or secondary profiles).
   - **Account settings / Adding another Google account:** Managed by Family Link (requires parent password).

---

## Step 6: Strict Lockdown — Block ALL Browser & File Downloads

Family Link blocks app installs, but if Google Chrome is left open, a child can still download images, PDFs, or files from websites. For a **strict "approved games only"** lockdown:

1. In **Google Family Link** on your parent phone, select your **child**.
2. Go to **Controls → App limits** (or **Screen time → Time limits → App limits**).
3. **Block** every browser and download-capable app:
   - **Chrome** → tap **Block**
   - **Google** (Google Search app, which has an embedded browser) → tap **Block**
   - **Files by Google** → tap **Block**
   - **YouTube** (optional — recommended if strictly for games) → tap **Block**
   - **Gmail / Drive / Photos / Messages / Meet** → tap **Block**
4. Leave **only your child's approved games** allowed (you can also set daily screen-time limits or bedtime Downtime here!).

> **Alternative (If you later want limited web browsing instead of blocking Chrome):**
> In Family Link → **Controls → Content restrictions → Google Chrome**, choose **Only allow approved sites** and add only the specific safe URLs you trust. Note that Family Link cannot disable file downloads inside Chrome if a website is allowed; if you need Chrome enabled with zero file downloads, use [Solution B (ChildGuard DPC)](SOLUTION_B_DEVICE_OWNER.md).

---

## Step 7: Install Approved Games & Authorize Future Downloads

Whenever your child wants a new game:

1. Your child opens **Google Play Store** on the Pixel 8, finds the game, and taps **Install** → **Ask in a message** or **Ask in person**.
2. **To approve remotely (from your own phone):**
   - Tap the Family Link approval notification on your phone → review the game → tap **Approve**.
   - The game downloads automatically over Wi-Fi on the Pixel 8.
3. **To approve directly on the Pixel 8 (no second phone in hand):**
   - Tap **Ask in person** on the Pixel 8 and enter **your parent Google password** (or enter a rotating 6-digit **Parent Access Code** from the Family Link app menu `☰ → Parent access code`).

---

## Step 8: Wi-Fi-Only Pixel 8 Best Practices

Because this Pixel 8 has **no mobile phone service**:
1. **Save battery:** Turn **Airplane mode ON**, then turn **Wi-Fi ON** (stops the cellular modem from constantly searching for cell towers).
2. **Block ad/malware domains inside games:**
   - Go to **Settings → Network & internet → Private DNS → Private DNS provider hostname**.
   - Enter `family.adguard-dns.com` (free, blocks ads, trackers, and adult/malicious domains at the DNS level across all games) and tap **Save**.
3. Run through **[`docs/SECURITY_CHECKLIST.md`](SECURITY_CHECKLIST.md)** to test every lockdown control before handing the phone back.
