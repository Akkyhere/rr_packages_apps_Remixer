/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.resurrection.settings.spoof.fragments.miscellaneous

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.SwitchPreferenceCompat
import com.android.internal.logging.nano.MetricsProto
import com.android.internal.util.rr.PixelDeviceRepository
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.resurrection.settings.spoof.fragments.miscellaneous.TrickyStore
import org.json.JSONObject

class PlayIntegrityFix : SettingsPreferenceFragment() {

    private val isPifEnabled: Boolean
        get() = Settings.System.getInt(
            requireContext().contentResolver,
            PIF_ENABLED_KEY,
            if (android.os.SystemProperties.getBoolean(PIF_DEFAULT_PROP, true)) 1 else 0,
        ) != 0

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var activeConfigData: Map<String, String> = emptyMap()
    private var manualFetchInFlight: Boolean = false

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                try {
                    val content = requireContext().contentResolver.openInputStream(uri)?.use { input ->
                        input.readBytes().toString(StandardCharsets.UTF_8)
                    } ?: ""
                    val normalized = normalizePifPayload(content)
                    // Validate fingerprint before saving imported config
                    val fp = try { JSONObject(normalized).optString("FINGERPRINT", "") } catch (_: Exception) { "" }
                    if (fp.isNotEmpty() && !PixelDeviceRepository.isValidFingerprint(fp)) {
                        toast(getString(R.string.pif_failed, getString(R.string.pif_invalid_fingerprint)))
                        return@let
                    }
                    val stamped = JSONObject(normalized).apply {
                        put("manually_imported", true)
                    }.toString(2)
                    Settings.Secure.putString(
                        requireContext().contentResolver,
                        PIF_CONFIG_KEY,
                        stamped
                    )
                    markAutoFetchDone()
                    try {
                        val patch = JSONObject(normalized).optString("SECURITY_PATCH")
                        if (patch.isNotEmpty()) {
                            updatePatchDateIfSimple(requireContext().contentResolver, patch)
                        }
                    } catch (_: Exception) {}
                    killGmsWithConfirmation {
                        toast(getString(R.string.pif_imported_as, PIF_CONFIG_NAME))
                        refreshStatus()
                    }
                } catch (e: Exception) {
                    toast(getString(R.string.pif_failed, e.message ?: ""))
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.play_integrity_fix)

        findPreference<Preference>("pif_fetch_beta")?.setOnPreferenceClickListener {
            showChannelDialog()
            true
        }

        findPreference<Preference>("pif_import_config")?.setOnPreferenceClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            importLauncher.launch(intent)
            true
        }

        findPreference<Preference>("pif_delete_config")?.setOnPreferenceClickListener {
            showDeleteDialog()
            true
        }

        findPreference<ListPreference>("pif_spoof_vending_finger")?.apply {
            val current = activeConfigData["spoofVendingFinger"] ?: "0"
            value = current
            setOnPreferenceChangeListener { _, newValue ->
                updateConfigValue("spoofVendingFinger", newValue as String)
                true
            }
        }

        findPreference<SwitchPreferenceCompat>("pif_spoof_vending_sdk")?.apply {
            isChecked = isVendingSdkOn(activeConfigData["spoofVendingSdk"])
            setOnPreferenceChangeListener { _, newValue ->
                // The framework reads this as a level: 1 = SDK 32, N > 1 = SDK N, capped at the
                // real SDK. The switch writes 1 or 0.
                updateConfigValue("spoofVendingSdk", if (newValue as Boolean) "1" else "0")
                true
            }
        }

        FLAG_PREFS.forEach { (prefKey, flag) ->
            findPreference<SwitchPreferenceCompat>(prefKey)?.apply {
                isChecked = isFlagOn(activeConfigData[flag.name], flag.default)
                setOnPreferenceChangeListener { _, newValue ->
                    updateConfigValue(flag.name, if (newValue as Boolean) "1" else "0")
                    true
                }
            }
        }

        findPreference<Preference>("pif_reset_advanced")?.setOnPreferenceClickListener {
            showResetAdvancedDialog()
            true
        }

        refreshStatus()
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    override fun onResume() {
        super.onResume()
        requireActivity().title = getString(R.string.play_integrity_fix_title)
        refreshStatus()
        if (isPifEnabled && !isAutoFetchCooldownActive()) autoFetchIfStale()
    }

    private fun isAutoFetchCooldownActive(): Boolean {
        val last = Settings.Secure.getLong(
            requireContext().contentResolver, LAST_AUTO_FETCH_KEY, 0L)
        return last > 0L && System.currentTimeMillis() - last < 24 * 60 * 60 * 1000L
    }

    private fun markAutoFetchDone() {
        Settings.Secure.putLong(
            requireContext().contentResolver, LAST_AUTO_FETCH_KEY,
            System.currentTimeMillis()
        )
    }

    private fun clearAutoFetchCooldown() {
        Settings.Secure.putLong(
            requireContext().contentResolver, LAST_AUTO_FETCH_KEY, 0L)
    }

    private fun autoFetchIfStale() {
        if (!isPifEnabled || manualFetchInFlight) return
        val content = Settings.Secure.getString(
            requireContext().contentResolver, PIF_CONFIG_KEY
        )
        if (isManuallyImportedConfig(content)) return
        val beforeNorm = content?.trim().orEmpty()
        val config = try { JSONObject(beforeNorm) } catch (_: Exception) { JSONObject() }

        // Same rules as RrSpoofManager.refreshPixelFingerprintIfStale(): manual configs
        // never, Canary once near expiry, DEV/Beta when a newer OTA is out, always on the
        // config's own channel. Not due — don't burn the daily cooldown.
        if (!PixelDeviceRepository.isRefreshDue(config)) return

        markAutoFetchDone()
        scope.launch {
            try {
                val ctx = requireContext()
                val matched = withContext(Dispatchers.IO) {
                    PixelDeviceRepository.findRefreshProfile(ctx, config)
                } ?: return@launch

                // Abort if the user started or saved a manual fetch/import while
                // this background check was running.
                val latestNorm = Settings.Secure.getString(
                    requireContext().contentResolver, PIF_CONFIG_KEY
                )?.trim().orEmpty()
                if (manualFetchInFlight || latestNorm != beforeNorm) return@launch

                // Nothing to do when it is already the current fingerprint.
                if (matched.fingerprint == config.optString("FINGERPRINT", "")) return@launch

                val toSave = buildProfileConfig(content, matched)
                Settings.Secure.putString(
                    requireContext().contentResolver,
                    PIF_CONFIG_KEY,
                    toSave.toString(2)
                )
                updatePatchDateIfSimple(requireContext().contentResolver, matched.securityPatch)
                // Background auto-fetch shouldn't interrupt with a dialog — stop GMS
                // only, skip the Play Store data wipe prompt.
                stopGmsPackages()
                refreshStatus()
            } catch (_: Exception) {}
        }
    }

    private fun refreshStatus() {
        val stored = Settings.Secure.getString(requireContext().contentResolver, PIF_CONFIG_KEY)
        activeConfigData = if (!stored.isNullOrEmpty()) readConfigData(stored) else emptyMap()
        val exists = activeConfigData.isNotEmpty()

        val activePref = findPreference<Preference>("pif_active_config")
        if (exists) {
            val model = activeConfigData["MODEL"] ?: ""
            val fingerprint = activeConfigData["FINGERPRINT"] ?: ""
            val ageDays = PixelDeviceRepository.getPatchAgeDays(activeConfigData["SECURITY_PATCH"] ?: "")
            val ageStr = ageDays?.let { " · ${it}d ago" } ?: ""
            val expiryStr = activeConfigData["_canary_month"]?.let { month ->
                getCanaryExpiryString(month, activeConfigData["_canary_release_date"])
            }?.let { " · $it" } ?: ""
            val explicitChannel = activeConfigData[PixelDeviceRepository.CONFIG_CHANNEL_KEY]
            val channelStr = when {
                explicitChannel == PixelDeviceRepository.CHANNEL_DEV ||
                    PixelDeviceRepository.isDevFingerprint(fingerprint) ->
                    " · ${getString(R.string.pif_channel_dev)}"
                explicitChannel == PixelDeviceRepository.CHANNEL_BETA ->
                    " · ${getString(R.string.pif_channel_beta)}"
                else -> ""
            }
            val qpr = activeConfigData[PixelDeviceRepository.CONFIG_QPR_KEY]?.toIntOrNull() ?: 0
            val releaseStr = activeConfigData[PixelDeviceRepository.CONFIG_ANDROID_VERSION_KEY]
                ?.toIntOrNull()?.takeIf { it > 0 }
                ?.let { " · ${releaseLabel(it, qpr)}" } ?: ""
            activePref?.title = PIF_CONFIG_NAME
            activePref?.summary = if (model.isNotEmpty()) {
                "MODEL: $model$channelStr$releaseStr$ageStr$expiryStr" +
                if (fingerprint.isNotEmpty()) "\nFINGERPRINT: $fingerprint" else ""
            } else {
                getString(R.string.pif_config_loaded)
            }
        } else {
            activePref?.title = getString(R.string.pif_active_config)
            activePref?.summary = getString(R.string.pif_no_config)
        }

        findPreference<Preference>("pif_delete_config")?.isEnabled = !stored.isNullOrEmpty()

        populateConfigDetails(activeConfigData)

        // The framework stops bootstrapping a fingerprint once the config is non-empty, and a
        // toggle on an empty config would create one holding only that flag.
        findPreference<ListPreference>("pif_spoof_vending_finger")?.apply {
            val current = activeConfigData["spoofVendingFinger"].orEmpty()
            // PIFork and the framework also accept a literal FINGERPRINT here. The list can't
            // show one, so leave the stored value alone and say what is set.
            val isCustom = current.isNotEmpty() && current !in listOf("0", "1", "true", "false")
            value = when {
                isCustom -> current
                current == "1" || current.equals("true", true) -> "1"
                else -> "0"
            }
            summary = if (isCustom) getString(R.string.pif_vending_finger_custom_summary, current)
                else getString(R.string.pif_spoof_vending_finger_summary)
            isEnabled = exists
        }
        findPreference<SwitchPreferenceCompat>("pif_spoof_vending_sdk")?.apply {
            isChecked = isVendingSdkOn(activeConfigData["spoofVendingSdk"])
            isEnabled = exists
        }
        FLAG_PREFS.forEach { (prefKey, flag) ->
            findPreference<SwitchPreferenceCompat>(prefKey)?.apply {
                isChecked = isFlagOn(activeConfigData[flag.name], flag.default)
                isEnabled = exists
            }
        }
        findPreference<Preference>("pif_reset_advanced")?.isEnabled = exists
    }

    private val isPixelDevice: Boolean
        get() = "Google".equals(
            android.os.SystemProperties.get("ro.product.manufacturer", ""),
            ignoreCase = true,
        )

    private fun availableChannels(): List<String> =
        if (isPixelDevice) PIXEL_CHANNELS else CHANNELS

    /** Channel the active config was fetched from; DEV (or Beta on Pixels) when it names none. */
    private fun activeChannel(): String =
        when (activeConfigData[PixelDeviceRepository.CONFIG_CHANNEL_KEY]) {
            PixelDeviceRepository.CHANNEL_CANARY -> PixelDeviceRepository.CHANNEL_CANARY
            PixelDeviceRepository.CHANNEL_BETA -> PixelDeviceRepository.CHANNEL_BETA
            PixelDeviceRepository.CHANNEL_DEV ->
                if (isPixelDevice) PixelDeviceRepository.CHANNEL_BETA
                else PixelDeviceRepository.CHANNEL_DEV
            else -> if (activeConfigData.containsKey("_canary_month")) {
                PixelDeviceRepository.CHANNEL_CANARY
            } else if (isPixelDevice) {
                PixelDeviceRepository.CHANNEL_BETA
            } else {
                PixelDeviceRepository.CHANNEL_DEV
            }
        }

    /** "Android 17" or "Android 17 QPR1". */
    private fun releaseLabel(version: Int, qpr: Int): String =
        if (qpr > 0) getString(R.string.pif_android_version_qpr, version, qpr)
        else getString(R.string.pif_android_version, version)

    /** Fetch channel picker (Beta/Canary on Pixels; Developer Preview/Beta/Canary otherwise). */
    private fun showChannelDialog() {
        val channels = availableChannels()
        val rows = channels.map { channel ->
            when (channel) {
                PixelDeviceRepository.CHANNEL_DEV -> twoLineRow(
                    getString(R.string.pif_channel_dev),
                    getString(R.string.pif_channel_dev_summary),
                )
                PixelDeviceRepository.CHANNEL_BETA -> twoLineRow(
                    getString(R.string.pif_channel_beta),
                    getString(R.string.pif_channel_beta_summary),
                )
                else -> twoLineRow(
                    getString(R.string.pif_channel_canary),
                    getString(R.string.pif_channel_canary_summary),
                )
            }
        }.toTypedArray()
        val selected = channels.indexOf(activeChannel()).coerceAtLeast(0)
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.pif_select_channel)
            .setSingleChoiceItems(rows, selected) { dialog, which ->
                dialog.dismiss()
                fetchDevicesForChannel(channels.getOrElse(which) { channels.first() })
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** A dialog row: [title], with [summary] as a smaller second line when there is one. */
    private fun twoLineRow(title: String, summary: String?): CharSequence {
        if (summary.isNullOrEmpty()) return title
        val attrs = requireContext().obtainStyledAttributes(
            intArrayOf(android.R.attr.textColorSecondary))
        val secondary = try { attrs.getColor(0, 0) } finally { attrs.recycle() }
        return SpannableStringBuilder(title).append('\n').apply {
            val start = length
            append(summary)
            setSpan(RelativeSizeSpan(0.85f), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(secondary), start, length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    /** Drops every spoof* flag so the framework's defaults apply again. Keeps the fingerprint. */
    private fun showResetAdvancedDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.pif_reset_advanced_title)
            .setMessage(R.string.pif_reset_advanced_message)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                try {
                    val existing = Settings.Secure.getString(
                        requireContext().contentResolver, PIF_CONFIG_KEY)
                    val json = JSONObject(existing ?: return@setPositiveButton)
                    json.keys().asSequence().filter { it.startsWith("spoof") }.toList()
                        .forEach { json.remove(it) }
                    Settings.Secure.putString(
                        requireContext().contentResolver, PIF_CONFIG_KEY, json.toString(2))
                    stopGmsPackages()
                    refreshStatus()
                } catch (e: Exception) {
                    toast(getString(R.string.pif_failed, e.message ?: ""))
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun populateConfigDetails(data: Map<String, String>) {
        val category = findPreference<PreferenceCategory>("pif_config_details_category") ?: return
        category.removeAll()

        if (data.isEmpty()) return

        val intKeys = setOf("DEVICE_INITIAL_SDK_INT", "SDK_INT")

        val displayOrder = listOf(
            "MODEL", "MANUFACTURER", "BRAND", "PRODUCT", "DEVICE",
            "FINGERPRINT", "SECURITY_PATCH", "ID", "RELEASE", "DEVICE_INITIAL_SDK_INT"
        )

        for (key in displayOrder) {
            val value = data[key] ?: continue
            category.addPreference(androidx.preference.EditTextPreference(requireContext()).apply {
                this.title = key
                this.summary = value
                this.text = value
                dialogTitle = key
                setOnPreferenceChangeListener { _, newValue ->
                    val v = (newValue as? String)?.trim() ?: return@setOnPreferenceChangeListener false
                    if (v.isEmpty()) {
                        toast(getString(R.string.pif_failed, "Value cannot be empty"))
                        return@setOnPreferenceChangeListener false
                    }
                    if (key in intKeys && v.toIntOrNull() == null) {
                        toast(getString(R.string.pif_failed, "Must be a valid integer"))
                        return@setOnPreferenceChangeListener false
                    }
                    if (key == "FINGERPRINT" && !PixelDeviceRepository.isValidFingerprint(v)) {
                        toast(getString(R.string.pif_failed, getString(R.string.pif_invalid_fingerprint)))
                        return@setOnPreferenceChangeListener false
                    }
                    updateConfigValue(key, v, manualEdit = true)
                    true
                }
            })
        }

        data.keys.filter {
            it !in displayOrder
                && !it.startsWith("spoof")
                && !it.startsWith("_")
                && it != "DEBUG"
                && it != "verboseLogs"
                && it != "manually_imported"
        }
            .forEach { key ->
                category.addPreference(androidx.preference.EditTextPreference(requireContext()).apply {
                    this.title = key
                    this.summary = data[key]
                    this.text = data[key]
                    dialogTitle = key
                    setOnPreferenceChangeListener { _, newValue ->
                        val v = (newValue as? String)?.trim() ?: return@setOnPreferenceChangeListener false
                        if (v.isEmpty()) {
                            toast(getString(R.string.pif_failed, "Value cannot be empty"))
                            return@setOnPreferenceChangeListener false
                        }
                        if (key in intKeys && v.toIntOrNull() == null) {
                            toast(getString(R.string.pif_failed, "Must be a valid integer"))
                            return@setOnPreferenceChangeListener false
                        }
                        updateConfigValue(key, v, manualEdit = true)
                        true
                    }
                })
            }
    }

    private fun showDeleteDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.pif_delete_title, PIF_CONFIG_NAME))
            .setMessage(R.string.pif_delete_message)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                try {
                    Settings.Secure.putString(
                        requireContext().contentResolver,
                        PIF_CONFIG_KEY,
                        null
                    )
                    clearAutoFetchCooldown()
                    toast(getString(R.string.pif_deleted, PIF_CONFIG_NAME))
                    refreshStatus()
                } catch (e: Exception) {
                    toast(getString(R.string.pif_failed, e.message ?: ""))
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun fetchDevicesForChannel(channel: String) {
        val fetchPref = findPreference<Preference>("pif_fetch_beta") ?: return
        fetchPref.summary = getString(R.string.pif_fetching)
        fetchPref.isEnabled = false
        manualFetchInFlight = true

        scope.launch {
            var dialogShown = false
            try {
                val ctx = requireContext()
                val profiles = withContext(Dispatchers.IO) {
                    PixelDeviceRepository.getProfilesForChannel(ctx, channel, true)
                }

                if (profiles.isEmpty()) {
                    toast(getString(R.string.pif_failed, getString(R.string.pif_no_devices_found)))
                    return@launch
                }

                // The framework's order (chain kind, own device, freshness), so the
                // list matches what the auto-refresh would pick.
                val sortedProfiles = PixelDeviceRepository.sortProfiles(ctx, profiles)
                val recommended =
                    PixelDeviceRepository.getDefaultPifCodename(ctx, sortedProfiles)
                // The release the channel is on goes in the title; a row only names its
                // own when it differs (an older beta kept for a dropped device, or a stable
                // build standing in for a device with no canary yet).
                val newest = sortedProfiles.filter { it.androidVersion > 0 }
                    .maxWithOrNull(compareBy({ it.androidVersion }, { it.qpr }))
                val rows = sortedProfiles.map {
                    val name = if (it.codename == recommended) {
                        "${it.model} — ${getString(R.string.pif_recommended_suffix)}"
                    } else {
                        it.model
                    }
                    val summary = when {
                        it.source == PixelDeviceRepository.SOURCE_STABLE ->
                            getString(R.string.pif_stable_build)
                        it.androidVersion > 0 && newest != null &&
                            (it.androidVersion != newest.androidVersion || it.qpr != newest.qpr) ->
                            releaseLabel(it.androidVersion, it.qpr)
                        else -> null
                    }
                    twoLineRow(name, summary)
                }.toTypedArray()
                // Preselect the device the active config already spoofs if it is on this
                // channel and still offered; otherwise the recommended one.
                val preselectedIndex = sortedProfiles
                    .indexOfFirst { channel == activeChannel() && it.device == activeConfigData["DEVICE"] }
                    .takeIf { it >= 0 }
                    ?: sortedProfiles.indexOfFirst { it.codename == recommended }
                        .let { if (it < 0) 0 else it }
                val title = getString(R.string.pif_select_device) +
                    (newest?.let { " · ${releaseLabel(it.androidVersion, it.qpr)}" } ?: "")

                dialogShown = true
                AlertDialog.Builder(requireContext())
                    .setTitle(title)
                    .setSingleChoiceItems(rows, preselectedIndex) { dialog, which ->
                        dialog.dismiss()
                        saveProfileAsPif(sortedProfiles[which])
                    }
                    .setNegativeButton(android.R.string.cancel) { _, _ ->
                        manualFetchInFlight = false
                    }
                    .setOnCancelListener {
                        manualFetchInFlight = false
                    }
                    .show()
            } catch (e: CancellationException) {
                // The page closed mid-fetch and onDestroy cancelled the scope.
                manualFetchInFlight = false
                throw e
            } catch (e: Exception) {
                manualFetchInFlight = false
                if (isAdded) toast(getString(R.string.pif_failed, e.message ?: ""))
            } finally {
                if (!dialogShown) manualFetchInFlight = false
                // The fetch reads several Google pages and can outlive the page by a minute.
                if (isAdded) {
                    fetchPref.summary = getString(R.string.pif_fetch_pixel_beta_summary)
                    fetchPref.isEnabled = true
                }
            }
        }
    }

    private fun saveProfileAsPif(profile: PixelDeviceRepository.PixelProfile) {
        val fetchPref = findPreference<Preference>("pif_fetch_beta")
        fetchPref?.summary = getString(R.string.pif_generating)
        fetchPref?.isEnabled = false
        manualFetchInFlight = true

        scope.launch {
            try {
                if (!isPifEnabled) return@launch
                if (!PixelDeviceRepository.isValidFingerprint(profile.fingerprint)) {
                    toast(getString(R.string.pif_failed, getString(R.string.pif_invalid_fingerprint)))
                    return@launch
                }
                val pifJson = buildProfileConfig(
                    Settings.Secure.getString(requireContext().contentResolver, PIF_CONFIG_KEY),
                    profile,
                )
                withContext(Dispatchers.IO) {
                    Settings.Secure.putString(
                        requireContext().contentResolver,
                        PIF_CONFIG_KEY,
                        pifJson.toString(2)
                    )
                    updatePatchDateIfSimple(requireContext().contentResolver, profile.securityPatch)
                }
                markAutoFetchDone()
                killGmsWithConfirmation {
                    toast(getString(R.string.pif_fetched_model, profile.model))
                    refreshStatus()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isAdded) toast(getString(R.string.pif_failed, e.message ?: ""))
            } finally {
                manualFetchInFlight = false
                if (isAdded) {
                    fetchPref?.summary = getString(R.string.pif_fetch_pixel_beta_summary)
                    fetchPref?.isEnabled = true
                }
            }
        }
    }

    /**
     * Updates a key-value pair in the active config stored in Settings.Secure.
     * If no config exists yet, creates a new JSON object with just this value.
     */
    private fun updateConfigValue(key: String, value: String, manualEdit: Boolean = false) {
        try {
            val existing = Settings.Secure.getString(requireContext().contentResolver, PIF_CONFIG_KEY)
            val json = try { JSONObject(existing ?: "") } catch (e: Exception) { JSONObject() }
            json.put(key, value)
            if (key == "FINGERPRINT") {
                // These describe the old fingerprint. Drop them so the framework derives them
                // from the new one (PlayIntegritySpoofService.deriveFieldsFromFingerprint).
                // MODEL and MANUFACTURER can't be derived and stay as edited.
                listOf("BRAND", "PRODUCT", "DEVICE", "ID", "INCREMENTAL", "TYPE", "TAGS",
                    "RELEASE", "_canary_month", "_canary_release_date",
                    PixelDeviceRepository.CONFIG_ANDROID_VERSION_KEY,
                    PixelDeviceRepository.CONFIG_QPR_KEY).forEach { json.remove(it) }
            }
            // A hand-edited field must survive the auto-refresh, which skips manually_imported.
            if (manualEdit) json.put("manually_imported", true)
            Settings.Secure.putString(
                requireContext().contentResolver,
                PIF_CONFIG_KEY,
                json.toString(2)
            )
            stopGmsPackages()
            refreshStatus()
        } catch (e: Exception) {
            toast(getString(R.string.pif_failed, e.message ?: ""))
        }
    }

    private fun stopGmsPackages() {
        try {
            val am = requireContext().getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.forceStopPackage(VENDING_PACKAGE)
            am.forceStopPackage(DROIDGUARD_PACKAGE)
            am.forceStopPackage(GMS_PACKAGE)
            am.forceStopPackage(GMS_PERSISTENT_PACKAGE)
            am.forceStopPackage(RKPD_PACKAGE)
            am.forceStopPackage(GSF_PACKAGE)
            am.forceStopPackage(CONTACT_KEYS_PACKAGE)
            am.forceStopPackage(SAFETY_CORE_PACKAGE)
            am.forceStopPackage(VELVET_PACKAGE)
            am.forceStopPackage(MESSAGING_PACKAGE)
            am.forceStopPackage(CARRIER_SERVICES_PACKAGE)
        } catch (_: Exception) {}
    }

    private fun wipeVendingData() {
        try {
            requireContext().packageManager.clearApplicationUserData(
                VENDING_PACKAGE, null)
        } catch (_: Exception) {}
    }

    /**
     * Force-stops the GMS/Vending package family immediately (no data loss, safe
     * to run without confirmation), then prompts before wiping Play Store app data,
     * since that's destructive (signed-in state, download queue, etc.) and the
     * fingerprint/config change itself doesn't strictly require it.
     */
    private fun killGmsWithConfirmation(onDone: () -> Unit) {
        stopGmsPackages()
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.pif_wipe_playstore_title)
            .setMessage(R.string.pif_wipe_playstore_message)
            .setPositiveButton(R.string.pif_wipe_confirm) { _, _ ->
                wipeVendingData()
                onDone()
            }
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                onDone()
            }
            .show()
    }

    private fun toast(msg: String) {
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }

    override fun getMetricsCategory(): Int = MetricsProto.MetricsEvent.VIEW_UNKNOWN

    companion object {
        private const val TAG = "PlayIntegrityFix"
        internal const val PIF_CONFIG_KEY = "spoof_pif_config"
        private const val PIF_CONFIG_NAME = "pif.json"
        private const val VENDING_PACKAGE           = "com.android.vending"
        private const val DROIDGUARD_PACKAGE        = "com.google.android.gms.unstable"
        private const val GMS_PACKAGE               = "com.google.android.gms"
        private const val GMS_PERSISTENT_PACKAGE    = "com.google.android.gms.persistent"
        private const val RKPD_PACKAGE              = "com.google.android.rkpdapp"
        private const val GSF_PACKAGE               = "com.google.android.gsf"
        private const val CONTACT_KEYS_PACKAGE      = "com.google.android.contactkeys"
        private const val SAFETY_CORE_PACKAGE       = "com.google.android.safetycore"
        private const val VELVET_PACKAGE            = "com.google.android.googlequicksearchbox"
        private const val MESSAGING_PACKAGE         = "com.google.android.apps.messaging"
        private const val CARRIER_SERVICES_PACKAGE  = "com.google.android.ims"
        private const val PIF_ENABLED_KEY = "spoof_pif_enabled"
        private const val PIF_DEFAULT_PROP = "ro.rr.spoof.pif"
        internal const val LAST_AUTO_FETCH_KEY = "spoof_pif_last_auto_fetch"

        /** Rows of the channel picker, in order. */
        private val CHANNELS = listOf(
            PixelDeviceRepository.CHANNEL_DEV,
            PixelDeviceRepository.CHANNEL_BETA,
            PixelDeviceRepository.CHANNEL_CANARY,
        )

        /** Pixels don't offer the Developer Preview channel option. */
        private val PIXEL_CHANNELS = listOf(
            PixelDeviceRepository.CHANNEL_BETA,
            PixelDeviceRepository.CHANNEL_CANARY,
        )

        private data class Flag(val name: String, val default: Boolean)

        // PIFork's advanced flags with the framework's defaults (PlayIntegritySpoofService).
        // spoofProvider is off there, where PIFork defaults it to on, because it would bypass
        // the keybox attestation done in the same call.
        private val FLAG_PREFS = mapOf(
            "pif_spoof_build" to Flag("spoofBuild", true),
            "pif_spoof_props" to Flag("spoofProps", true),
            "pif_spoof_provider" to Flag("spoofProvider", false),
            "pif_spoof_signature" to Flag("spoofSignature", false),
        )

        private fun isFlagOn(value: String?, default: Boolean): Boolean =
            if (value.isNullOrEmpty()) default else value == "1" || value.equals("true", true)

        /** spoofVendingSdk is a level: 0 off, 1 = SDK 32, N > 1 = SDK N. */
        private fun isVendingSdkOn(value: String?): Boolean =
            value.equals("true", true) || (value?.toIntOrNull() ?: 0) > 0

        // PIXEL_DEVICE_GENERATION removed — use PixelDeviceRepository.GENERATION_ORDER

        /**
         * Config for [profile]. Only the spoof flags (spoofVendingFinger,
         * spoofVendingSdk, ...) and log settings are carried over from [existing],
         * so picking or refreshing a fingerprint doesn't silently put them back to
         * the service's defaults; everything describing the old fingerprint is
         * dropped.
         */
        private fun buildProfileConfig(
            existing: String?,
            profile: PixelDeviceRepository.PixelProfile,
        ): JSONObject {
            val old = try { JSONObject(existing ?: "") } catch (_: Exception) { JSONObject() }
            return JSONObject().apply {
                old.keys().asSequence()
                    .filter { it.startsWith("spoof") || it == "verboseLogs" || it == "DEBUG" }
                    .forEach { put(it, old.get(it)) }
                put("MANUFACTURER", profile.brand.replaceFirstChar { it.uppercase() })
                put("BRAND", profile.brand)
                put("MODEL", profile.model)
                put("PRODUCT", profile.product)
                put("DEVICE", profile.device)
                put("FINGERPRINT", profile.fingerprint)
                put("SECURITY_PATCH", profile.securityPatch)
                put("DEVICE_INITIAL_SDK_INT", PixelDeviceRepository.getInitialSdkInt(profile.device))
                // Channel, release and canary expiry, shared with RrSpoofManager.
                PixelDeviceRepository.putProfileMetadata(this, profile)
                put("manually_imported", false)
            }
        }

        private fun isManuallyImportedConfig(raw: String?): Boolean {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return false
            if (!trimmed.startsWith("{")) return true
            return try {
                JSONObject(trimmed).optBoolean("manually_imported", false)
            } catch (_: Exception) {
                false
            }
        }

        /**
         * Writes [patch] to PATCH_KEY only when the existing value is empty or
         * a plain YYYY-MM-DD date. Per-package block content (lines containing
         * '[', '=', or 'system=no') is preserved unchanged so that TEE-SIM
         * style configs are not overwritten by canary auto-fetch.
         */
        private fun updatePatchDateIfSimple(
            resolver: android.content.ContentResolver,
            patch: String,
        ) {
            val existing = Settings.Secure.getString(resolver, TrickyStore.PATCH_KEY) ?: ""
            val isSimple = existing.isEmpty() ||
                existing.trim().matches(Regex("""\d{4}-\d{2}-\d{2}"""))
            if (isSimple) {
                Settings.Secure.putString(resolver, TrickyStore.PATCH_KEY, patch)
            }
        }

        /**
         * Given a canary month string (YYYY-MM), estimates the expiry date as
         * ~6 weeks from the 1st of that month (or from [releaseDate] when known)
         * and returns a human-readable string: "expires YYYY-MM-DD" or
         * "expired YYYY-MM-DD" if past.
         */
        private fun getCanaryExpiryString(canaryMonth: String, releaseDate: String? = null): String? {
            val daysLeft = PixelDeviceRepository.getDaysUntilExpiry(canaryMonth, releaseDate) ?: return null
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            val expiry = java.util.Date(System.currentTimeMillis() + daysLeft * 24 * 60 * 60 * 1000)
            val expiryStr = sdf.format(expiry)
            return if (daysLeft < 0) "expired $expiryStr" else "expires $expiryStr"
        }

        /**
         * Reads the config from a JSON string (stored in Settings.Secure).
         * Also handles legacy prop-format strings in case an old value is present.
         */
        private fun readConfigData(content: String): Map<String, String> {
            return try {
                val result = mutableMapOf<String, String>()
                val trimmed = content.trim()
                if (trimmed.startsWith("{")) {
                    val json = JSONObject(trimmed)
                    json.keys().forEach { key -> result[key] = json.optString(key, "") }
                } else {
                    trimmed.lines().forEach { line ->
                        val l = line.trim()
                        if (l.isNotEmpty() && !l.startsWith("#") && !l.startsWith("//")) {
                            val eq = l.indexOf('=')
                            if (eq > 0) result[l.substring(0, eq).trim()] = l.substring(eq + 1).trim()
                        }
                    }
                }
                result
            } catch (e: Exception) {
                Log.e(TAG, "Failed to read config", e)
                emptyMap()
            }
        }

        /**
         * Normalises an imported PIF payload (JSON or prop-format) to a JSON string
         * suitable for storage in Settings.Secure.
         */
        private fun normalizePifPayload(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return "{}"
            if (trimmed.startsWith("{")) return trimmed
            val json = JSONObject()
            trimmed.lines().forEach { line ->
                val stripped = line.trim()
                if (stripped.isEmpty() || stripped.startsWith("#") || stripped.startsWith("//")) return@forEach
                val eq = stripped.indexOf('=')
                if (eq > 0) {
                    val key = stripped.substring(0, eq).trim()
                    val value = stripped.substring(eq + 1).trim().substringBefore('#').trim()
                    if (key.isNotEmpty()) json.put(key, value)
                }
            }
            return json.toString(2)
        }
    }
}
