package com.childguard.dpc

import android.os.UserManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PolicyControllerTest {

    private class FakePolicyGateway(var deviceOwner: Boolean = true) : PolicyGateway {
        val activeRestrictions = mutableSetOf<String>()
        val appRestrictions = mutableMapOf<String, Map<String, Any>>()
        val suspendedPackages = mutableSetOf<String>()
        var relinquished = false

        override fun isDeviceOwner(): Boolean = deviceOwner

        override fun addUserRestriction(restriction: String) {
            activeRestrictions += restriction
        }

        override fun clearUserRestriction(restriction: String) {
            activeRestrictions -= restriction
        }

        override fun setApplicationRestrictions(
            packageName: String,
            restrictions: Map<String, Any>
        ) {
            appRestrictions[packageName] = restrictions
        }

        override fun setPackagesSuspended(packages: List<String>, suspended: Boolean) {
            if (suspended) {
                suspendedPackages += packages
            } else {
                suspendedPackages -= packages.toSet()
            }
        }

        override fun clearDeviceOwnerApp() {
            relinquished = true
            deviceOwner = false
        }
    }

    @Test
    fun `applyStrictLockdown blocks Play installs, APK sideloading, Chrome downloads, and personal apps`() {
        val gateway = FakePolicyGateway()
        val prefs = InMemorySharedPreferences()
        val controller = PolicyController(gateway, prefs)

        assertTrue(controller.applyStrictLockdown())

        assertTrue(UserManager.DISALLOW_INSTALL_APPS in gateway.activeRestrictions)
        assertTrue(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES in gateway.activeRestrictions)
        assertTrue(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY in gateway.activeRestrictions)
        assertTrue(UserManager.ENSURE_VERIFY_APPS in gateway.activeRestrictions)
        assertTrue(UserManager.DISALLOW_UNINSTALL_APPS in gateway.activeRestrictions)
        assertTrue(UserManager.DISALLOW_ADD_USER in gateway.activeRestrictions)
        assertTrue(UserManager.DISALLOW_MODIFY_ACCOUNTS in gateway.activeRestrictions)
        assertTrue(UserManager.DISALLOW_SAFE_BOOT in gateway.activeRestrictions)
        assertFalse(UserManager.DISALLOW_DEBUGGING_FEATURES in gateway.activeRestrictions)
        assertFalse(UserManager.DISALLOW_FACTORY_RESET in gateway.activeRestrictions)

        // Chrome DownloadRestrictions = 3 (Block all downloads)
        assertEquals(3, gateway.appRestrictions[PolicyController.PKG_CHROME]?.get("DownloadRestrictions"))
        assertEquals(1, gateway.appRestrictions[PolicyController.PKG_CHROME]?.get("IncognitoModeAvailability"))
        assertEquals(true, gateway.appRestrictions[PolicyController.PKG_CHROME]?.get("ForceGoogleSafeSearch"))

        // Play Store unknown-source block managed config
        assertEquals(
            true,
            gateway.appRestrictions[PolicyController.PKG_PLAY_STORE]
                ?.get(PolicyController.PLAY_STORE_UNKNOWN_SOURCE_BLOCK_KEY)
        )

        // Play Store, Chrome, Files, and Parent Gmail/Photos are suspended
        assertTrue(PolicyController.PKG_PLAY_STORE in gateway.suspendedPackages)
        assertTrue(PolicyController.PKG_CHROME in gateway.suspendedPackages)
        assertTrue("com.google.android.gm" in gateway.suspendedPackages)
        assertTrue("com.google.android.apps.photos" in gateway.suspendedPackages)
    }

    @Test
    fun `startParentUnlockSession allows Play Store temporarily and auto-relocks on expiry`() {
        var now = 5_000_000L
        val gateway = FakePolicyGateway()
        val prefs = InMemorySharedPreferences()
        val controller = PolicyController(gateway, prefs) { now }

        controller.applyStrictLockdown()
        val expiresAt = controller.startParentUnlockSession(15)
        assertEquals(now + 15 * 60_000L, expiresAt)

        // Play Store & app installs are temporarily allowed
        assertFalse(UserManager.DISALLOW_INSTALL_APPS in gateway.activeRestrictions)
        assertFalse(PolicyController.PKG_PLAY_STORE in gateway.suspendedPackages)

        // Unknown-source sideloading and Chrome DownloadRestrictions=3 remain enforced
        assertTrue(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY in gateway.activeRestrictions)
        assertEquals(3, gateway.appRestrictions[PolicyController.PKG_CHROME]?.get("DownloadRestrictions"))

        // Before expiry, enforceLockIfExpired does not re-lock
        now += 10 * 60_000L
        assertFalse(controller.enforceLockIfExpired())
        assertFalse(UserManager.DISALLOW_INSTALL_APPS in gateway.activeRestrictions)

        // After expiry, enforceLockIfExpired automatically re-applies strict lockdown
        now += 6 * 60_000L
        assertTrue(controller.enforceLockIfExpired())
        assertTrue(UserManager.DISALLOW_INSTALL_APPS in gateway.activeRestrictions)
        assertTrue(PolicyController.PKG_PLAY_STORE in gateway.suspendedPackages)
    }

    @Test
    fun `relinquishDeviceOwner clears all policies and releases ownership`() {
        val gateway = FakePolicyGateway()
        val prefs = InMemorySharedPreferences()
        val controller = PolicyController(gateway, prefs)

        controller.applyStrictLockdown()
        assertTrue(controller.relinquishDeviceOwner())

        assertTrue(gateway.relinquished)
        assertTrue(gateway.activeRestrictions.isEmpty())
        assertTrue(gateway.suspendedPackages.isEmpty())
        assertEquals(emptyMap<String, Any>(), gateway.appRestrictions[PolicyController.PKG_CHROME])
        assertFalse(controller.getConfig().lockdownInitialized)
    }
}
