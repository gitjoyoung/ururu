package app.ururu.view.setting

import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.niunaijun.blackbox.BlackBoxCore
import app.ururu.R
import app.ururu.app.AppFreezeManager
import app.ururu.app.AppManager
import app.ururu.util.ClonePermissionHelper
import app.ururu.util.LocalLogCollector
import app.ururu.util.toast
import app.ururu.view.gms.GmsManagerActivity

class SettingFragment : PreferenceFragmentCompat() {

    private val requestClonePermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            PreferenceManager.getDefaultSharedPreferences(requireContext())
                .edit()
                .putBoolean(KEY_CLONE_PERMISSIONS_REQUESTED, true)
                .apply()
            updateClonePermissionsSummary()
            val missing = ClonePermissionHelper.getMissingClonePermissions(requireContext())
            if (missing.isNotEmpty() && missing.none { shouldShowRequestPermissionRationale(it) }) {
                ClonePermissionHelper.openAppPermissionSettings(requireContext())
            }
        }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.setting, rootKey)

        initGms()
        initClonePermissions()
        initExportLogs()

        initDarkMode()

        initHostSigningFallback()
        initInstantFreezeButton()

        invalidHideState {
            val rootHidePreference: Preference = (findPreference("root_hide")!!)
            val hideRoot = AppManager.mBlackBoxLoader.hideRoot()
            rootHidePreference.setDefaultValue(hideRoot)
            rootHidePreference
        }

        invalidHideState {
            val daemonPreference: Preference = (findPreference("daemon_enable")!!)
            val mDaemonEnable = AppManager.mBlackBoxLoader.daemonEnable()
            daemonPreference.setDefaultValue(mDaemonEnable)
            daemonPreference
        }

        invalidHideState {
            val disableFlagSecurePreference: Preference = (findPreference("disable_flag_secure")!!)
            val mDisableFlagSecure = AppManager.mBlackBoxLoader.disableFlagSecure()
            disableFlagSecurePreference.setDefaultValue(mDisableFlagSecure)
            disableFlagSecurePreference
        }
    }

    private fun initHostSigningFallback() {
        val pref = findPreference<SwitchPreferenceCompat>("host_signing_fallback") ?: return

        // Ensure UI reflects persisted value.
        try {
            val sp = PreferenceManager.getDefaultSharedPreferences(requireContext())
            pref.isChecked = sp.getBoolean(pref.key, true)
        } catch (_: Exception) {
        }

        var programmaticChange = false
        pref.setOnPreferenceChangeListener { _, newValue ->
            if (programmaticChange) {
                return@setOnPreferenceChangeListener true
            }

            val enable = (newValue == true)
            if (!enable) {
                toast(R.string.restart_module)
                return@setOnPreferenceChangeListener true
            }

            AlertDialog.Builder(requireContext())
                .setTitle(R.string.host_signing_fallback_dialog_title)
                .setMessage(R.string.host_signing_fallback_dialog_message)
                .setPositiveButton(R.string.enable) { _, _ ->
                    programmaticChange = true
                    try {
                        pref.isChecked = true
                    } finally {
                        programmaticChange = false
                    }
                    toast(R.string.restart_module)
                }
                .setNegativeButton(R.string.cancel) { _, _ ->
                    programmaticChange = true
                    try {
                        pref.isChecked = false
                    } finally {
                        programmaticChange = false
                    }
                }
                .show()

            // Cancel immediate enabling; we'll apply it if the user confirms.
            false
        }
    }

    private fun initInstantFreezeButton() {
        val pref = findPreference<SwitchPreferenceCompat>("freeze_app_instantly") ?: return
        pref.isChecked = AppFreezeManager.isInstantFreezeButtonEnabled()

        var programmaticChange = false
        pref.setOnPreferenceChangeListener { _, newValue ->
            if (programmaticChange) {
                return@setOnPreferenceChangeListener true
            }

            val enable = (newValue == true)
            if (!enable) {
                AppFreezeManager.setInstantFreezeButtonEnabled(false)
                return@setOnPreferenceChangeListener true
            }

            AlertDialog.Builder(requireContext())
                    .setTitle(R.string.freeze_app_instantly_dialog_title)
                    .setMessage(R.string.freeze_app_instantly_dialog_message)
                    .setPositiveButton(R.string.enable) { _, _ ->
                        AppFreezeManager.setInstantFreezeButtonEnabled(true)
                        programmaticChange = true
                        try {
                            pref.isChecked = true
                        } finally {
                            programmaticChange = false
                        }
                    }
                    .setNegativeButton(R.string.cancel) { _, _ ->
                        programmaticChange = true
                        try {
                            pref.isChecked = false
                        } finally {
                            programmaticChange = false
                        }
                    }
                    .show()

            false
        }
    }

    private fun initDarkMode() {
        val darkModePref = findPreference<SwitchPreferenceCompat>("dark_mode") ?: return

        // Ensure UI reflects persisted preference (in case delegate was changed elsewhere).
        try {
            val sp = PreferenceManager.getDefaultSharedPreferences(requireContext())
            darkModePref.isChecked = sp.getBoolean("dark_mode", false)
        } catch (_: Exception) {
        }

        darkModePref.setOnPreferenceChangeListener { _, newValue ->
            val enabled = (newValue == true)
            AppCompatDelegate.setDefaultNightMode(
                if (enabled) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
            // Apply immediately.
            activity?.recreate()
            true
        }
    }

    override fun onResume() {
        super.onResume()
        updateClonePermissionsSummary()
    }

    private fun initExportLogs() {
        val pref = findPreference<Preference>("export_logs") ?: return
        pref.setOnPreferenceClickListener {
            val ctx = requireContext()
            viewLifecycleOwner.lifecycleScope.launch {
                val exported = runCatching {
                    withContext(Dispatchers.IO) { LocalLogCollector.exportLogFile(ctx) }
                }.getOrNull()
                if (exported == null) {
                    toast(R.string.export_logs_failed)
                    return@launch
                }
                toast(getString(R.string.export_logs_saved, exported.displayPath))
                AlertDialog.Builder(ctx)
                    .setTitle(R.string.export_logs_title)
                    .setMessage(getString(R.string.export_logs_saved, exported.displayPath))
                    .setPositiveButton(R.string.export_logs_copy) { _, _ ->
                        LocalLogCollector.copyLogToClipboard(ctx, exported)
                        toast(R.string.export_logs_copied)
                    }
                    .setNegativeButton(R.string.export_logs_share) { _, _ ->
                        runCatching { LocalLogCollector.shareLogFile(ctx, exported) }
                    }
                    .setNeutralButton(R.string.cancel, null)
                    .show()
            }
            true
        }
    }

    private fun initClonePermissions() {
        val pref = findPreference<Preference>("clone_permissions") ?: return
        updateClonePermissionsSummary()
        pref.setOnPreferenceClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.clone_permissions_dialog_title)
                .setMessage(R.string.clone_permissions_dialog_message)
                .setPositiveButton(R.string.clone_permissions_grant_now) { _, _ ->
                    val missing = ClonePermissionHelper.getMissingClonePermissions(requireContext())
                    if (missing.isNotEmpty()) {
                        requestClonePermissionsLauncher.launch(missing.toTypedArray())
                    } else if (!ClonePermissionHelper.hasAllFilesAccess()) {
                        ClonePermissionHelper.openAllFilesAccessSettings(requireContext())
                    } else {
                        ClonePermissionHelper.openAppPermissionSettings(requireContext())
                    }
                }
                .setNegativeButton(R.string.clone_permissions_open_settings) { _, _ ->
                    ClonePermissionHelper.openAppPermissionSettings(requireContext())
                }
                .setNeutralButton(R.string.cancel, null)
                .show()
            true
        }
    }

    private fun updateClonePermissionsSummary() {
        val pref = findPreference<Preference>("clone_permissions") ?: return
        val allPermissions = ClonePermissionHelper.getCloneRuntimePermissions()
        val missingCount = ClonePermissionHelper.getMissingClonePermissions(requireContext()).size
        val grantedCount = allPermissions.size - missingCount
        pref.summary = if (missingCount == 0) {
            getString(R.string.clone_permissions_all_granted)
        } else {
            getString(
                R.string.clone_permissions_summary_status,
                grantedCount,
                allPermissions.size,
                missingCount
            )
        }
    }

    private fun initGms() {
        val gmsManagerPreference: Preference = (findPreference("gms_manager")!!)

        if (BlackBoxCore.get().isSupportGms) {

            gmsManagerPreference.setOnPreferenceClickListener {
                GmsManagerActivity.start(requireContext())
                true
            }
        } else {
            gmsManagerPreference.summary = getString(R.string.no_gms)
            gmsManagerPreference.isEnabled = false
        }
    }

    private fun invalidHideState(block: () -> Preference) {
        val pref = block()
        pref.setOnPreferenceChangeListener { preference, newValue ->
            val tmpHide = (newValue == true)
            when (preference.key) {
                "root_hide" -> {

                    AppManager.mBlackBoxLoader.invalidHideRoot(tmpHide)
                }
                "daemon_enable" -> {
                    AppManager.mBlackBoxLoader.invalidDaemonEnable(tmpHide)
                }
                "disable_flag_secure" -> {
                    AppManager.mBlackBoxLoader.invalidDisableFlagSecure(tmpHide)
                }
            }

            toast(R.string.restart_module)
            return@setOnPreferenceChangeListener true
        }
    }

    companion object {
        private const val KEY_CLONE_PERMISSIONS_REQUESTED = "clone_permissions_requested"
    }
}
