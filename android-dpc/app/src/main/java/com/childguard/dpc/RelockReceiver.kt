package com.childguard.dpc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-enforces strict lockdown when the temporary unlock alarm fires,
 * when the parent taps "Lock Now" in the notification, or on device boot.
 */
class RelockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val prefs = context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
        val controller = PolicyController(AndroidPolicyGateway(context), prefs)

        when (action) {
            RelockScheduler.ACTION_AUTO_RELOCK,
            RelockScheduler.ACTION_LOCK_NOW -> {
                controller.applyStrictLockdown()
                RelockScheduler.cancelAutoRelock(context)
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED -> {
                val config = controller.getConfig()
                if (!config.lockdownInitialized) return
                val now = System.currentTimeMillis()
                if (config.isTemporarilyUnlocked(now)) {
                    // Restore alarm after reboot if an unlock window is still active
                    RelockScheduler.scheduleAutoRelock(context, config.unlockExpiresAtMs)
                } else {
                    controller.applyStrictLockdown(config)
                    RelockScheduler.cancelAutoRelock(context)
                }
            }
        }
    }
}
