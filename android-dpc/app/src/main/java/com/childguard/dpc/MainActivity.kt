package com.childguard.dpc

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.childguard.dpc.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var pinManager: PinManager
    private lateinit var policyController: PolicyController

    private var isParentAuthenticated: Boolean = false
    private val tickerHandler = Handler(Looper.getMainLooper())
    private val tickerRunnable = object : Runnable {
        override fun run() {
            if (policyController.getConfig().isTemporarilyUnlocked(System.currentTimeMillis())) {
                renderUi()
                tickerHandler.postDelayed(this, 1000L)
            } else if (policyController.getConfig().unlockExpiresAtMs > 0L) {
                policyController.enforceLockIfExpired()
                RelockScheduler.cancelAutoRelock(this@MainActivity)
                renderUi()
            }
        }
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* optional */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        pinManager = PinManager(prefs)
        policyController = PolicyController(AndroidPolicyGateway(this), prefs)

        requestNotificationPermissionIfNeeded()
        bindActions()
        renderUi()
    }

    override fun onResume() {
        super.onResume()
        if (policyController.enforceLockIfExpired()) {
            RelockScheduler.cancelAutoRelock(this)
        }
        renderUi()
        startTickerIfUnlocked()
    }

    override fun onStop() {
        super.onStop()
        tickerHandler.removeCallbacks(tickerRunnable)
        // Always close Parent Controls when leaving the app so a child cannot
        // switch back via Recents without entering the Parent PIN again.
        isParentAuthenticated = false
    }

    private fun bindActions() {
        binding.btnRefreshStatus.setOnClickListener { renderUi() }

        binding.btnOpenAccountSettings.setOnClickListener {
            runCatching { startActivity(Intent(Settings.ACTION_SYNC_SETTINGS)) }
                .onFailure { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }

        binding.btnSavePinAndLock.setOnClickListener {
            val pin = binding.etSetupPin.text?.toString()?.trim().orEmpty()
            val confirm = binding.etSetupPinConfirm.text?.toString()?.trim().orEmpty()
            val validationError = pinManager.validateNewPin(pin)
            if (validationError != null) {
                toast(validationError)
                return@setOnClickListener
            }
            if (pin != confirm) {
                toast("PIN entries do not match.")
                return@setOnClickListener
            }

            pinManager.setPin(pin)
            binding.etSetupPin.text?.clear()
            binding.etSetupPinConfirm.text?.clear()

            if (policyController.applyStrictLockdown()) {
                RelockScheduler.cancelAutoRelock(this)
                isParentAuthenticated = false
                toast("Strict Lockdown is now active.")
            } else {
                toast("PIN saved, but Device Owner is not active.")
            }
            renderUi()
        }

        binding.btnParentUnlock.setOnClickListener {
            showPinVerificationDialog {
                isParentAuthenticated = true
                renderUi()
            }
        }

        binding.btnQuickLockNow.setOnClickListener { lockDownNow() }
        binding.btnLockStrict.setOnClickListener { lockDownNow() }

        binding.btnUnlock15.setOnClickListener { startUnlockSession(15) }
        binding.btnUnlock30.setOnClickListener { startUnlockSession(30) }

        binding.btnApplyPolicies.setOnClickListener {
            val updated = readSwitchesIntoConfig()
            policyController.saveConfig(updated)
            if (updated.isTemporarilyUnlocked(System.currentTimeMillis())) {
                toast("Rules saved. They will apply automatically when locked.")
            } else {
                policyController.applyStrictLockdown(updated)
                toast("Strict Lockdown rules updated.")
            }
            renderUi()
        }

        binding.btnChangePin.setOnClickListener { showChangePinDialog() }

        binding.btnExitParentMode.setOnClickListener {
            isParentAuthenticated = false
            renderUi()
        }

        binding.btnRelinquishOwner.setOnClickListener { confirmRelinquishDeviceOwner() }
    }

    private fun startUnlockSession(minutes: Int) {
        val expiresAt = policyController.startParentUnlockSession(minutes)
        if (expiresAt > 0L) {
            RelockScheduler.scheduleAutoRelock(this, expiresAt)
            toast("Downloads unlocked for $minutes minutes. Play Store is now available.")
            renderUi()
            startTickerIfUnlocked()
        }
    }

    private fun lockDownNow() {
        val currentConfig = if (isParentAuthenticated) readSwitchesIntoConfig() else policyController.getConfig()
        if (policyController.applyStrictLockdown(currentConfig)) {
            RelockScheduler.cancelAutoRelock(this)
            toast("Downloads locked. Strict mode is active.")
        }
        renderUi()
    }

    private fun readSwitchesIntoConfig(): PolicyConfig {
        return policyController.getConfig().copy(
            suspendPlayStoreWhenLocked = binding.swSuspendPlayStore.isChecked,
            blockBrowsersAndFiles = binding.swBlockBrowsers.isChecked,
            protectParentGoogleApps = binding.swProtectParentApps.isChecked,
            blockUninstallApps = binding.swBlockUninstall.isChecked,
            blockAccountsUsersAndSafeBoot = binding.swBlockAccountsAndUsers.isChecked,
            blockUsbDebugging = binding.swBlockUsbDebugging.isChecked,
            blockFactoryReset = binding.swBlockFactoryReset.isChecked
        )
    }

    private fun renderUi() {
        val isOwner = policyController.isDeviceOwner()
        val hasPin = pinManager.isPinConfigured()
        val config = policyController.getConfig()
        val now = System.currentTimeMillis()
        val isUnlocked = config.isTemporarilyUnlocked(now)

        binding.cardNotDeviceOwner.visibility = View.GONE
        binding.cardPinSetup.visibility = View.GONE
        binding.cardChildView.visibility = View.GONE
        binding.sectionParentControls.visibility = View.GONE
        binding.btnQuickLockNow.visibility = View.GONE

        when {
            !isOwner -> {
                setStatusCard(
                    bgRes = R.color.status_warning_bg,
                    textRes = R.color.status_warning_text,
                    title = "Not Activated (Device Owner Off)",
                    detail = "Complete the one-time ADB command below to enable OS-level download blocking."
                )
                binding.cardNotDeviceOwner.visibility = View.VISIBLE
            }
            !hasPin -> {
                setStatusCard(
                    bgRes = R.color.status_unlocked_bg,
                    textRes = R.color.status_unlocked_text,
                    title = "Device Owner Active — Finish Setup",
                    detail = "Re-add your Gmail account if needed, then set a Parent PIN to activate Strict Lockdown."
                )
                binding.cardPinSetup.visibility = View.VISIBLE
            }
            else -> {
                if (isUnlocked) {
                    val remainingSec = ((config.unlockExpiresAtMs - now) / 1000L).coerceAtLeast(0L)
                    val mins = remainingSec / 60L
                    val secs = remainingSec % 60L
                    setStatusCard(
                        bgRes = R.color.status_unlocked_bg,
                        textRes = R.color.status_unlocked_text,
                        title = "Downloads Temporarily Unlocked",
                        detail = String.format(
                            "Play Store installs allowed. Auto-relocking in %d:%02d.",
                            mins,
                            secs
                        )
                    )
                    binding.btnQuickLockNow.visibility = View.VISIBLE
                } else {
                    setStatusCard(
                        bgRes = R.color.status_locked_bg,
                        textRes = R.color.status_locked_text,
                        title = "Protected — All Downloads Blocked",
                        detail = "Approved games work normally. Parent PIN is required to install anything new."
                    )
                }

                if (isParentAuthenticated) {
                    populateSwitches(config)
                    binding.sectionParentControls.visibility = View.VISIBLE
                } else {
                    binding.tvActiveSummary.text = buildSummaryText(config, isUnlocked)
                    binding.cardChildView.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun populateSwitches(config: PolicyConfig) {
        binding.swSuspendPlayStore.isChecked = config.suspendPlayStoreWhenLocked
        binding.swBlockBrowsers.isChecked = config.blockBrowsersAndFiles
        binding.swProtectParentApps.isChecked = config.protectParentGoogleApps
        binding.swBlockUninstall.isChecked = config.blockUninstallApps
        binding.swBlockAccountsAndUsers.isChecked = config.blockAccountsUsersAndSafeBoot
        binding.swBlockUsbDebugging.isChecked = config.blockUsbDebugging
        binding.swBlockFactoryReset.isChecked = config.blockFactoryReset
    }

    private fun buildSummaryText(config: PolicyConfig, isUnlocked: Boolean): String {
        val lines = mutableListOf<String>()
        lines += if (isUnlocked) {
            "• Play Store installs: Temporarily allowed (auto-relocks soon)"
        } else {
            "• Play Store & app installs: Blocked (PIN required)"
        }
        lines += "• Unknown APK sideloading: Always blocked"
        lines += "• Chrome file downloads: Blocked (DownloadRestrictions=3)"
        if (config.blockBrowsersAndFiles) {
            lines += "• Web browsers & file managers: Paused"
        }
        if (config.protectParentGoogleApps) {
            lines += "• Parent Gmail / Photos / Drive / YouTube: Paused"
        }
        if (config.blockUninstallApps) {
            lines += "• Game uninstall protection: Active"
        }
        if (config.blockAccountsUsersAndSafeBoot) {
            lines += "• Account changes, guest users & Safe Mode: Blocked"
        }
        return lines.joinToString("\n")
    }

    private fun setStatusCard(bgRes: Int, textRes: Int, title: String, detail: String) {
        binding.cardStatus.setCardBackgroundColor(ContextCompat.getColor(this, bgRes))
        val color = ContextCompat.getColor(this, textRes)
        binding.tvStatusTitle.setTextColor(color)
        binding.tvStatusDetail.setTextColor(color)
        binding.tvStatusTitle.text = title
        binding.tvStatusDetail.text = detail
    }

    private fun showPinVerificationDialog(onSuccess: () -> Unit) {
        val lockout = pinManager.getLockoutRemainingSeconds()
        if (lockout > 0L) {
            toast("Too many wrong attempts. Try again in ${lockout}s.")
            return
        }

        val input = createPinEditText("Enter Parent PIN")
        AlertDialog.Builder(this)
            .setTitle("Parent Verification")
            .setMessage("Enter your Parent PIN to manage download permissions.")
            .setView(wrapDialogView(input))
            .setPositiveButton("Verify") { _, _ ->
                val candidate = input.text?.toString()?.trim().orEmpty()
                when (val result = pinManager.verifyPin(candidate)) {
                    is PinManager.VerifyResult.Success -> onSuccess()
                    is PinManager.VerifyResult.LockedOut ->
                        toast("Locked out. Try again in ${result.remainingSeconds}s.")
                    is PinManager.VerifyResult.InvalidPin -> {
                        if (result.lockoutSeconds > 0L) {
                            toast("Incorrect PIN. Locked for ${result.lockoutSeconds}s.")
                        } else {
                            toast("Incorrect PIN (attempt ${result.failedAttempts}/${PinManager.MAX_FREE_ATTEMPTS}).")
                        }
                    }
                    is PinManager.VerifyResult.NotConfigured -> renderUi()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showChangePinDialog() {
        val currentPin = createPinEditText("Current PIN")
        val newPin = createPinEditText("New PIN (6–12 digits)")
        val confirmPin = createPinEditText("Confirm New PIN")

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (20 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, 0)
            addView(currentPin)
            addView(newPin)
            addView(confirmPin)
        }

        AlertDialog.Builder(this)
            .setTitle("Change Parent PIN")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                val verified = pinManager.verifyPin(currentPin.text?.toString()?.trim().orEmpty())
                if (verified !is PinManager.VerifyResult.Success) {
                    toast("Current PIN is incorrect.")
                    return@setPositiveButton
                }
                val candidateNew = newPin.text?.toString()?.trim().orEmpty()
                val confirmNew = confirmPin.text?.toString()?.trim().orEmpty()
                val err = pinManager.validateNewPin(candidateNew)
                if (err != null) {
                    toast(err)
                    return@setPositiveButton
                }
                if (candidateNew != confirmNew) {
                    toast("New PIN entries do not match.")
                    return@setPositiveButton
                }
                pinManager.setPin(candidateNew)
                toast("Parent PIN updated.")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmRelinquishDeviceOwner() {
        AlertDialog.Builder(this)
            .setTitle("Remove Device Owner?")
            .setMessage(
                "This will remove all download blocks, unpause all apps, and release Device Owner " +
                    "so ChildGuard can be uninstalled normally from Android Settings."
            )
            .setPositiveButton("Verify PIN & Remove") { _, _ ->
                showPinVerificationDialog {
                    RelockScheduler.cancelAutoRelock(this)
                    policyController.relinquishDeviceOwner()
                    isParentAuthenticated = false
                    toast("Device Owner cleared. Reboot once and uninstall ChildGuard from Settings.")
                    renderUi()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun createPinEditText(hintText: String): EditText {
        return EditText(this).apply {
            hint = hintText
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(PinManager.MAX_PIN_LENGTH))
        }
    }

    private fun wrapDialogView(view: View): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (20 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, 0)
            addView(view)
        }
    }

    private fun startTickerIfUnlocked() {
        tickerHandler.removeCallbacks(tickerRunnable)
        if (policyController.getConfig().isTemporarilyUnlocked(System.currentTimeMillis())) {
            tickerHandler.postDelayed(tickerRunnable, 1000L)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    companion object {
        const val PREFS_NAME = "childguard_prefs"
    }
}
