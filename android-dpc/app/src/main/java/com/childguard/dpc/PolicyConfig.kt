package com.childguard.dpc

import android.content.SharedPreferences

/**
 * Persisted configuration for ChildGuard strict lockdown rules and temporary unlock window.
 */
data class PolicyConfig(
    val lockdownInitialized: Boolean = false,
    val suspendPlayStoreWhenLocked: Boolean = true,
    val blockBrowsersAndFiles: Boolean = true,
    val protectParentGoogleApps: Boolean = true,
    val blockUninstallApps: Boolean = true,
    val blockAccountsUsersAndSafeBoot: Boolean = true,
    val blockUsbDebugging: Boolean = false,
    val blockFactoryReset: Boolean = false,
    val unlockExpiresAtMs: Long = 0L
) {
    fun isTemporarilyUnlocked(nowMs: Long): Boolean {
        return unlockExpiresAtMs > nowMs
    }

    companion object {
        private const val KEY_INITIALIZED = "policy_initialized"
        private const val KEY_SUSPEND_PLAY_STORE = "suspend_play_store"
        private const val KEY_BLOCK_BROWSERS = "block_browsers"
        private const val KEY_PROTECT_PARENT_APPS = "protect_parent_apps"
        private const val KEY_BLOCK_UNINSTALL = "block_uninstall"
        private const val KEY_BLOCK_ACCOUNTS_USERS = "block_accounts_users"
        private const val KEY_BLOCK_USB_DEBUGGING = "block_usb_debugging"
        private const val KEY_BLOCK_FACTORY_RESET = "block_factory_reset"
        private const val KEY_UNLOCK_EXPIRES_AT = "unlock_expires_at_ms"

        fun load(prefs: SharedPreferences): PolicyConfig {
            return PolicyConfig(
                lockdownInitialized = prefs.getBoolean(KEY_INITIALIZED, false),
                suspendPlayStoreWhenLocked = prefs.getBoolean(KEY_SUSPEND_PLAY_STORE, true),
                blockBrowsersAndFiles = prefs.getBoolean(KEY_BLOCK_BROWSERS, true),
                protectParentGoogleApps = prefs.getBoolean(KEY_PROTECT_PARENT_APPS, true),
                blockUninstallApps = prefs.getBoolean(KEY_BLOCK_UNINSTALL, true),
                blockAccountsUsersAndSafeBoot = prefs.getBoolean(KEY_BLOCK_ACCOUNTS_USERS, true),
                blockUsbDebugging = prefs.getBoolean(KEY_BLOCK_USB_DEBUGGING, false),
                blockFactoryReset = prefs.getBoolean(KEY_BLOCK_FACTORY_RESET, false),
                unlockExpiresAtMs = prefs.getLong(KEY_UNLOCK_EXPIRES_AT, 0L)
            )
        }

        fun save(prefs: SharedPreferences, config: PolicyConfig) {
            prefs.edit()
                .putBoolean(KEY_INITIALIZED, config.lockdownInitialized)
                .putBoolean(KEY_SUSPEND_PLAY_STORE, config.suspendPlayStoreWhenLocked)
                .putBoolean(KEY_BLOCK_BROWSERS, config.blockBrowsersAndFiles)
                .putBoolean(KEY_PROTECT_PARENT_APPS, config.protectParentGoogleApps)
                .putBoolean(KEY_BLOCK_UNINSTALL, config.blockUninstallApps)
                .putBoolean(KEY_BLOCK_ACCOUNTS_USERS, config.blockAccountsUsersAndSafeBoot)
                .putBoolean(KEY_BLOCK_USB_DEBUGGING, config.blockUsbDebugging)
                .putBoolean(KEY_BLOCK_FACTORY_RESET, config.blockFactoryReset)
                .putLong(KEY_UNLOCK_EXPIRES_AT, config.unlockExpiresAtMs)
                .apply()
        }
    }
}
