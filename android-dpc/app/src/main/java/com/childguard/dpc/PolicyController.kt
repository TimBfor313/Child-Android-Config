package com.childguard.dpc

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.UserManager

/**
 * Abstraction over Android DevicePolicyManager so policy enforcement can be
 * thoroughly verified with JVM unit tests.
 */
interface PolicyGateway {
    fun isDeviceOwner(): Boolean
    fun addUserRestriction(restriction: String)
    fun clearUserRestriction(restriction: String)
    fun setApplicationRestrictions(packageName: String, restrictions: Map<String, Any>)
    fun setPackagesSuspended(packages: List<String>, suspended: Boolean)
    fun clearDeviceOwnerApp()
}

class AndroidPolicyGateway(private val context: Context) : PolicyGateway {
    private val dpm: DevicePolicyManager =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val admin: ComponentName = ChildGuardAdminReceiver.getComponentName(context)

    override fun isDeviceOwner(): Boolean = dpm.isDeviceOwnerApp(context.packageName)

    override fun addUserRestriction(restriction: String) {
        dpm.addUserRestriction(admin, restriction)
    }

    override fun clearUserRestriction(restriction: String) {
        dpm.clearUserRestriction(admin, restriction)
    }

    override fun setApplicationRestrictions(packageName: String, restrictions: Map<String, Any>) {
        val bundle = Bundle()
        for ((key, value) in restrictions) {
            when (value) {
                is Boolean -> bundle.putBoolean(key, value)
                is Int -> bundle.putInt(key, value)
                is String -> bundle.putString(key, value)
                is Array<*> -> {
                    @Suppress("UNCHECKED_CAST")
                    bundle.putStringArray(key, value as Array<String>)
                }
            }
        }
        dpm.setApplicationRestrictions(admin, packageName, bundle)
    }

    override fun setPackagesSuspended(packages: List<String>, suspended: Boolean) {
        val installed = packages
            .filter { it != context.packageName && isPackageInstalled(it) }
            .distinct()
        if (installed.isEmpty()) return
        try {
            dpm.setPackagesSuspended(admin, installed.toTypedArray(), suspended)
        } catch (_: SecurityException) {
            // Some OEM/system packages may refuse suspension; fall back one-by-one.
            for (pkg in installed) {
                runCatching { dpm.setPackagesSuspended(admin, arrayOf(pkg), suspended) }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun clearDeviceOwnerApp() {
        dpm.clearDeviceOwnerApp(context.packageName)
    }

    private fun isPackageInstalled(packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}

/**
 * Coordinates all Pixel 8 Device Owner restrictions for ChildGuard:
 * - Blocks Play Store installs, APK sideloading, and Chrome file downloads in strict mode.
 * - Suspends browsers, file managers, and parent-personal Google apps when configured.
 * - Supports timed Parent Unlock sessions that automatically re-lock.
 */
class PolicyController(
    private val gateway: PolicyGateway,
    private val prefs: SharedPreferences,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    fun isDeviceOwner(): Boolean = gateway.isDeviceOwner()

    fun getConfig(): PolicyConfig = PolicyConfig.load(prefs)

    fun saveConfig(config: PolicyConfig) {
        PolicyConfig.save(prefs, config)
    }

    /**
     * Enforces strict lockdown according to [config], clearing any active unlock window.
     */
    fun applyStrictLockdown(config: PolicyConfig = getConfig()): Boolean {
        if (!gateway.isDeviceOwner()) return false

        val lockedConfig = config.copy(
            lockdownInitialized = true,
            unlockExpiresAtMs = 0L
        )
        saveConfig(lockedConfig)

        // 1. Core download & installation blocks (always enforced when locked)
        gateway.addUserRestriction(UserManager.DISALLOW_INSTALL_APPS)
        gateway.addUserRestriction(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        gateway.addUserRestriction(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY)
        gateway.addUserRestriction(UserManager.ENSURE_VERIFY_APPS)

        // Play Store managed configuration: block unknown sources device-wide
        gateway.setApplicationRestrictions(
            PKG_PLAY_STORE,
            mapOf(PLAY_STORE_UNKNOWN_SOURCE_BLOCK_KEY to true)
        )

        // 2. Chrome Enterprise managed policy: block ALL file downloads (DownloadRestrictions = 3)
        gateway.setApplicationRestrictions(PKG_CHROME, STRICT_CHROME_RESTRICTIONS)

        // 3. Configurable system hardening restrictions
        setRestriction(UserManager.DISALLOW_UNINSTALL_APPS, lockedConfig.blockUninstallApps)
        setRestriction(UserManager.DISALLOW_ADD_USER, lockedConfig.blockAccountsUsersAndSafeBoot)
        setRestriction(UserManager.DISALLOW_MODIFY_ACCOUNTS, lockedConfig.blockAccountsUsersAndSafeBoot)
        setRestriction(UserManager.DISALLOW_SAFE_BOOT, lockedConfig.blockAccountsUsersAndSafeBoot)
        setRestriction(UserManager.DISALLOW_DEBUGGING_FEATURES, lockedConfig.blockUsbDebugging)
        setRestriction(UserManager.DISALLOW_FACTORY_RESET, lockedConfig.blockFactoryReset)

        // 4. App suspension controls
        gateway.setPackagesSuspended(listOf(PKG_PLAY_STORE), lockedConfig.suspendPlayStoreWhenLocked)
        gateway.setPackagesSuspended(BROWSER_AND_FILE_PACKAGES, lockedConfig.blockBrowsersAndFiles)
        gateway.setPackagesSuspended(PARENT_PERSONAL_PACKAGES, lockedConfig.protectParentGoogleApps)

        return true
    }

    /**
     * Temporarily lifts Google Play download & install blocks for [durationMinutes].
     * Unknown-source APK sideloading stays blocked for safety during Play Store installs.
     */
    fun startParentUnlockSession(durationMinutes: Int): Long {
        require(durationMinutes in 1..120) { "Unlock duration must be 1..120 minutes" }
        if (!gateway.isDeviceOwner()) return 0L

        val expiresAt = clockMs() + durationMinutes * 60_000L
        val updated = getConfig().copy(
            lockdownInitialized = true,
            unlockExpiresAtMs = expiresAt
        )
        saveConfig(updated)

        // Lift app install & account-modification blocks so parent can use Play Store
        gateway.clearUserRestriction(UserManager.DISALLOW_INSTALL_APPS)
        gateway.clearUserRestriction(UserManager.DISALLOW_UNINSTALL_APPS)
        gateway.clearUserRestriction(UserManager.DISALLOW_MODIFY_ACCOUNTS)

        // Unsuspend Play Store so parent can browse, install, and update games
        gateway.setPackagesSuspended(listOf(PKG_PLAY_STORE), false)

        // Keep unknown-source APK sideloading and Chrome DownloadRestrictions=3 active
        // even during normal Play Store unlock sessions for defense in depth.
        gateway.addUserRestriction(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY)
        gateway.setApplicationRestrictions(PKG_CHROME, STRICT_CHROME_RESTRICTIONS)

        return expiresAt
    }

    /**
     * Called on boot or resume to guarantee expired sessions re-lock automatically.
     * Returns true if strict lockdown was re-applied.
     */
    fun enforceLockIfExpired(): Boolean {
        if (!gateway.isDeviceOwner()) return false
        val config = getConfig()
        if (!config.lockdownInitialized) return false

        return if (!config.isTemporarilyUnlocked(clockMs())) {
            applyStrictLockdown(config)
            true
        } else {
            false
        }
    }

    /**
     * Clears every restriction, unsuspends all managed apps, removes managed app configs,
     * and invokes DevicePolicyManager.clearDeviceOwnerApp() so ChildGuard can be uninstalled.
     */
    fun relinquishDeviceOwner(): Boolean {
        if (!gateway.isDeviceOwner()) return false

        for (restriction in ALL_MANAGED_RESTRICTIONS) {
            runCatching { gateway.clearUserRestriction(restriction) }
        }

        gateway.setPackagesSuspended(
            listOf(PKG_PLAY_STORE) + BROWSER_AND_FILE_PACKAGES + PARENT_PERSONAL_PACKAGES,
            false
        )
        gateway.setApplicationRestrictions(PKG_CHROME, emptyMap())
        gateway.setApplicationRestrictions(PKG_PLAY_STORE, emptyMap())

        saveConfig(PolicyConfig(lockdownInitialized = false, unlockExpiresAtMs = 0L))
        gateway.clearDeviceOwnerApp()
        return true
    }

    private fun setRestriction(restriction: String, enabled: Boolean) {
        if (enabled) {
            gateway.addUserRestriction(restriction)
        } else {
            gateway.clearUserRestriction(restriction)
        }
    }

    companion object {
        const val PKG_PLAY_STORE = "com.android.vending"
        const val PKG_CHROME = "com.android.chrome"

        const val PLAY_STORE_UNKNOWN_SOURCE_BLOCK_KEY =
            "verify_apps:device_wide_unknown_source_block"

        // Chrome Enterprise managed configuration keys (Android)
        // DownloadRestrictions = 3 -> Block all downloads
        // IncognitoModeAvailability = 1 -> Incognito mode disabled
        // SafeBrowsingProtectionLevel = 2 -> Enhanced protection
        val STRICT_CHROME_RESTRICTIONS: Map<String, Any> = mapOf(
            "DownloadRestrictions" to 3,
            "IncognitoModeAvailability" to 1,
            "ForceGoogleSafeSearch" to true,
            "SafeBrowsingProtectionLevel" to 2
        )

        val BROWSER_AND_FILE_PACKAGES: List<String> = listOf(
            PKG_CHROME,
            "com.chrome.beta",
            "com.chrome.dev",
            "org.mozilla.firefox",
            "org.mozilla.focus",
            "com.microsoft.emmx",
            "com.brave.browser",
            "com.opera.browser",
            "com.duckduckgo.mobile.android",
            "com.google.android.apps.nbu.files",
            "com.android.documentsui",
            "com.google.android.documentsui"
        )

        // Personal Google apps signed into the parent's Gmail account on a Pixel 8
        val PARENT_PERSONAL_PACKAGES: List<String> = listOf(
            "com.google.android.gm",                // Gmail
            "com.google.android.apps.photos",       // Google Photos
            "com.google.android.apps.docs",         // Google Drive
            "com.google.android.apps.docs.editors.docs",
            "com.google.android.apps.docs.editors.sheets",
            "com.google.android.apps.docs.editors.slides",
            "com.google.android.calendar",          // Google Calendar
            "com.google.android.contacts",          // Contacts
            "com.google.android.keep",              // Google Keep
            "com.google.android.apps.walletnfcrel", // Google Wallet
            "com.google.android.apps.messaging",    // Messages
            "com.google.android.youtube",           // YouTube
            "com.google.android.googlequicksearchbox" // Google App (in-app browser)
        )

        val ALL_MANAGED_RESTRICTIONS: List<String> = listOf(
            UserManager.DISALLOW_INSTALL_APPS,
            UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES,
            UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY,
            UserManager.ENSURE_VERIFY_APPS,
            UserManager.DISALLOW_UNINSTALL_APPS,
            UserManager.DISALLOW_ADD_USER,
            UserManager.DISALLOW_MODIFY_ACCOUNTS,
            UserManager.DISALLOW_SAFE_BOOT,
            UserManager.DISALLOW_DEBUGGING_FEATURES,
            UserManager.DISALLOW_FACTORY_RESET
        )
    }
}
