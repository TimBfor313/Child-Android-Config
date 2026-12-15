package com.childguard.dpc

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Device Owner admin receiver provisioned via:
 *   adb shell dpm set-device-owner com.childguard.dpc/.ChildGuardAdminReceiver
 */
class ChildGuardAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        Toast.makeText(
            context,
            "ChildGuard enabled. Open ChildGuard to create your Parent PIN.",
            Toast.LENGTH_LONG
        ).show()
    }

    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        super.onProfileProvisioningComplete(context, intent)
        val launch = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(launch)
    }

    companion object {
        fun getComponentName(context: Context): ComponentName {
            return ComponentName(context.applicationContext, ChildGuardAdminReceiver::class.java)
        }
    }
}
