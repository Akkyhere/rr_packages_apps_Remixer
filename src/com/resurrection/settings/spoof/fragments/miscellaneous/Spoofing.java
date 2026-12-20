/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package com.resurrection.settings.spoof.fragments.miscellaneous;

import android.app.ActivityManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.IPackageDataObserver;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.SwitchPreferenceCompat;

import com.android.internal.logging.nano.MetricsProto.MetricsEvent;
import com.android.internal.util.rr.PixelPropsUtils;
import com.android.settings.R;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settingslib.search.SearchIndexable;

import com.resurrection.settings.spoof.utils.PreferenceUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

@SearchIndexable
public class Spoofing extends SettingsPreferenceFragment implements
        Preference.OnPreferenceChangeListener {

    private static final String TAG = "Spoofing";

    private static final String KEY_FEATURES_CATEGORY = "spoofing_features_category";
    private static final String KEY_APP_SPECIFIC_CATEGORY = "spoofing_app_specific_category";
    private static final String KEY_ATTESTATION_MODE = "spoof_attestation_mode";
    private static final String KEY_RESET_PLAYSTORE = "spoof_reset_playstore";
    private static final String KEY_RESET_WALLET_RCS = "spoof_reset_wallet_rcs";
    private static final String PI_PHOTOS_SPOOF = "pi_photos_spoof";
    private static final String PI_SNAPCHAT_SPOOF = "pi_snapchat_spoof";
    private static final String KEY_TENSOR_TARGETS = "tensor_targets_settings";
    private static final String KEY_RESET_DEFAULTS = "spoofing_reset_defaults";
    private static final String WALLET_RESET_NONCE_KEY = "spoof_wallet_reset_nonce";

    private static final String PHOTOS_PACKAGE = "com.google.android.apps.photos";
    private static final String SNAPCHAT_PACKAGE = "com.snapchat.android";
    private static final String VENDING_PACKAGE = "com.android.vending";
    private static final String GMS_PACKAGE = "com.google.android.gms";
    private static final String WALLET_PACKAGE = "com.google.android.apps.walletnfcrel";
    private static final String MESSAGING_PACKAGE = "com.google.android.apps.messaging";
    private static final String CARRIER_SERVICES_PACKAGE = "com.google.android.ims";

    private static final int ATTESTATION_MODE_KEYBOX_AND_PIF = 0;
    private static final int ATTESTATION_MODE_PIF_ONLY = 1;

    private static final String[] PLAYSTORE_RESET_PACKAGES = {
            VENDING_PACKAGE,
            "com.google.android.gms.unstable",
            "com.google.android.gms",
            "com.google.android.gms.persistent",
            "com.google.android.gsf",
    };

    private static final String[] WALLET_RCS_PACKAGES = {
            WALLET_PACKAGE,
            MESSAGING_PACKAGE,
            CARRIER_SERVICES_PACKAGE,
            "com.google.android.gms.unstable",
            "com.google.android.gms",
            "com.google.android.gms.persistent",
            "com.google.android.gsf",
            "com.google.android.rkpdapp",
    };

    private static final String[] GMS_RCS_PACKAGES = {
            "com.google.android.gms.unstable",
            "com.google.android.gms",
            "com.google.android.gms.persistent",
            VENDING_PACKAGE,
            WALLET_PACKAGE,
            MESSAGING_PACKAGE,
            CARRIER_SERVICES_PACKAGE,
    };

    private PreferenceCategory mFeaturesCategory;
    private PreferenceCategory mAppSpecificCategory;
    private ListPreference mAttestationMode;
    private Preference mResetPlayStore;
    private Preference mResetWalletRcs;
    private SwitchPreferenceCompat mPhotosSpoof;
    private SwitchPreferenceCompat mSnapchatSpoof;
    private Preference mTensorTargets;

    private Handler mHandler;
    private Runnable mPendingKill;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.spoofing);

        mHandler = new Handler(Looper.getMainLooper());

        mFeaturesCategory = (PreferenceCategory) findPreference(KEY_FEATURES_CATEGORY);
        mAppSpecificCategory = (PreferenceCategory) findPreference(KEY_APP_SPECIFIC_CATEGORY);
        mAttestationMode = (ListPreference) findPreference(KEY_ATTESTATION_MODE);
        mResetPlayStore = findPreference(KEY_RESET_PLAYSTORE);
        mResetWalletRcs = findPreference(KEY_RESET_WALLET_RCS);
        mPhotosSpoof = (SwitchPreferenceCompat) findPreference(PI_PHOTOS_SPOOF);
        mSnapchatSpoof = (SwitchPreferenceCompat) findPreference(PI_SNAPCHAT_SPOOF);
        mTensorTargets = findPreference(KEY_TENSOR_TARGETS);

        if (mAttestationMode != null) {
            mAttestationMode.setOnPreferenceChangeListener(this);
        }
        if (mResetPlayStore != null) {
            mResetPlayStore.setOnPreferenceClickListener(pref -> {
                showResetPlayStoreDialog();
                return true;
            });
        }
        if (mResetWalletRcs != null) {
            mResetWalletRcs.setOnPreferenceClickListener(pref -> {
                showResetWalletRcsDialog();
                return true;
            });
        }

        // Tensor targets: only relevant on non-Tensor devices
        if (mTensorTargets != null && PixelPropsUtils.isTensorPixelDevice()) {
            mFeaturesCategory.removePreference(mTensorTargets);
        }
        mPhotosSpoof = initAppSpoof(mPhotosSpoof, PHOTOS_PACKAGE);
        mSnapchatSpoof = initAppSpoof(mSnapchatSpoof, SNAPCHAT_PACKAGE);

        final Preference resetDefaults = findPreference(KEY_RESET_DEFAULTS);
        if (resetDefaults != null) {
            resetDefaults.setOnPreferenceClickListener(pref -> {
                showResetDefaultsDialog();
                return true;
            });
        }

        refreshAttestationMode();
    }

    private void refreshAttestationMode() {
        final Context ctx = getContext();
        if (ctx == null || mAttestationMode == null) return;
        final int mode = Settings.Secure.getInt(ctx.getContentResolver(),
                Settings.Secure.SPOOF_ATTESTATION_MODE, ATTESTATION_MODE_KEYBOX_AND_PIF);
        final int clamped = mode == ATTESTATION_MODE_PIF_ONLY
                ? ATTESTATION_MODE_PIF_ONLY : ATTESTATION_MODE_KEYBOX_AND_PIF;
        mAttestationMode.setValue(Integer.toString(clamped));
        mAttestationMode.setSummary(clamped == ATTESTATION_MODE_PIF_ONLY
                ? getString(R.string.spoof_attestation_mode_pif_only)
                : getString(R.string.spoof_attestation_mode_keybox_pif));
    }

    private void showResetPlayStoreDialog() {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.spoof_reset_playstore_dialog_title)
                .setMessage(R.string.spoof_reset_playstore_dialog_message)
                .setPositiveButton(R.string.spoof_reset_playstore_confirm,
                        (dialog, which) -> resetPlayStoreCertification())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void resetPlayStoreCertification() {
        final Context ctx = getContext();
        if (ctx == null) return;
        forceStopPackages(ctx, PLAYSTORE_RESET_PACKAGES);
        try {
            ctx.getPackageManager().clearApplicationUserData(VENDING_PACKAGE,
                    new IPackageDataObserver.Stub() {
                        @Override
                        public void onRemoveCompleted(String packageName, boolean succeeded) {
                            mHandler.post(() -> {
                                if (!isAdded()) return;
                                forceStopPackages(requireContext(), PLAYSTORE_RESET_PACKAGES);
                                Toast.makeText(requireContext(),
                                        succeeded
                                                ? R.string.spoof_reset_playstore_done
                                                : R.string.spoof_reset_playstore_failed,
                                        Toast.LENGTH_SHORT).show();
                            });
                        }
                    });
        } catch (Exception e) {
            Log.e(TAG, "Failed to clear Play Store user data", e);
            Toast.makeText(ctx, R.string.spoof_reset_playstore_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void showResetWalletRcsDialog() {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.spoof_reset_wallet_rcs_dialog_title)
                .setMessage(R.string.spoof_reset_wallet_rcs_dialog_message)
                .setPositiveButton(R.string.spoof_reset_wallet_rcs_confirm,
                        (dialog, which) -> resetWalletAndRcs())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void resetWalletAndRcs() {
        final Context ctx = getContext();
        if (ctx == null) return;
        // Request an unconditional in-process clear of GMS's TapAndPay / Pay
        // databases and prefs on its next startup before force-stopping GMS.
        try {
            ContentResolver cr = ctx.getContentResolver();
            long prevNonce = Settings.Secure.getLong(cr, WALLET_RESET_NONCE_KEY, 0L);
            long nextNonce = Math.max(Math.max(1L, System.currentTimeMillis()), prevNonce + 1L);
            Settings.Secure.putLong(cr, WALLET_RESET_NONCE_KEY, nextNonce);
        } catch (Exception e) {
            Log.w(TAG, "Failed to schedule GMS TapAndPay state reset", e);
        }
        forceStopPackages(ctx, WALLET_RCS_PACKAGES);

        final PackageManager pm = ctx.getPackageManager();
        for (String pkg : new String[] { GMS_PACKAGE, MESSAGING_PACKAGE }) {
            if (!isPackageInstalled(pm, pkg)) continue;
            try {
                pm.deleteApplicationCacheFiles(pkg, null);
            } catch (Exception e) {
                Log.w(TAG, "Cache clear skipped for " + pkg, e);
            }
        }

        final List<String> dataClearTargets = new ArrayList<>();
        for (String pkg : new String[] { WALLET_PACKAGE, CARRIER_SERVICES_PACKAGE }) {
            if (isPackageInstalled(pm, pkg)) {
                dataClearTargets.add(pkg);
            }
        }

        if (dataClearTargets.isEmpty()) {
            forceStopPackages(ctx, WALLET_RCS_PACKAGES);
            Toast.makeText(ctx, R.string.spoof_reset_wallet_rcs_done, Toast.LENGTH_SHORT).show();
            return;
        }

        final AtomicInteger remaining = new AtomicInteger(dataClearTargets.size());
        final AtomicBoolean allSucceeded = new AtomicBoolean(true);
        final Runnable finish = () -> {
            if (remaining.decrementAndGet() != 0) return;
            mHandler.post(() -> {
                if (!isAdded()) return;
                forceStopPackages(requireContext(), WALLET_RCS_PACKAGES);
                Toast.makeText(requireContext(),
                        allSucceeded.get()
                                ? R.string.spoof_reset_wallet_rcs_done
                                : R.string.spoof_reset_wallet_rcs_failed,
                        Toast.LENGTH_SHORT).show();
            });
        };

        for (String pkg : dataClearTargets) {
            try {
                pm.clearApplicationUserData(pkg, new IPackageDataObserver.Stub() {
                    @Override
                    public void onRemoveCompleted(String packageName, boolean succeeded) {
                        if (!succeeded) {
                            allSucceeded.set(false);
                            Log.w(TAG, "clearApplicationUserData failed for " + packageName);
                        }
                        finish.run();
                    }
                });
            } catch (Exception e) {
                allSucceeded.set(false);
                Log.e(TAG, "Failed to clear user data for " + pkg, e);
                finish.run();
            }
        }
    }

    private static boolean isPackageInstalled(PackageManager pm, String pkg) {
        try {
            pm.getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private static void forceStopPackages(Context ctx, String[] packages) {
        final ActivityManager am = ctx.getSystemService(ActivityManager.class);
        if (am == null) return;
        for (String pkg : packages) {
            try {
                am.forceStopPackage(pkg);
            } catch (Exception e) {
                Log.w(TAG, "Force-stop failed for " + pkg, e);
            }
        }
    }

    private void showResetDefaultsDialog() {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.spoofing_reset_defaults_dialog_title)
                .setMessage(R.string.spoofing_reset_defaults_dialog_message)
                .setPositiveButton(R.string.spoofing_reset_defaults_confirm, (dialog, which) -> {
                    try {
                        Settings.Secure.putInt(requireContext().getContentResolver(),
                                Settings.Secure.SPOOF_ATTESTATION_MODE,
                                ATTESTATION_MODE_KEYBOX_AND_PIF);
                        TrickyStore.resetAllSpoofDefaults(requireContext());
                        forceStopPackages(requireContext(), GMS_RCS_PACKAGES);
                        refreshAttestationMode();
                        Toast.makeText(requireContext(),
                                R.string.spoofing_reset_defaults_done, Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Log.e(TAG, "Failed to reset spoof defaults", e);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * Checks whether {@code pkg} is installed. If not, removes {@code pref} from the
     * app-specific category and returns null. If installed, syncs the checked state from
     * Settings.Secure and registers the change listener, then returns the preference unchanged.
     */
    private SwitchPreferenceCompat initAppSpoof(SwitchPreferenceCompat pref, String pkg) {
        if (pref == null) return null;
        try {
            getContext().getPackageManager().getPackageInfo(pkg, 0);
        } catch (PackageManager.NameNotFoundException e) {
            mAppSpecificCategory.removePreference(pref);
            return null;
        }
        // SecureSettingSwitchPreference already syncs checked state from Settings.Secure
        pref.setOnPreferenceChangeListener(this);
        return pref;
    }

    private void scheduleKill(String pkg) {
        if (mPendingKill != null) {
            mHandler.removeCallbacks(mPendingKill);
        }
        Toast.makeText(getContext(), R.string.spoofing_applying_changes, Toast.LENGTH_SHORT).show();
        mPendingKill = () -> killIfRunning(pkg);
        mHandler.postDelayed(mPendingKill, 500);
    }

    private void killIfRunning(String pkg) {
        try {
            ActivityManager am = (ActivityManager)
                    getContext().getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return;
            for (ActivityManager.RunningAppProcessInfo proc : am.getRunningAppProcesses()) {
                if (proc.pkgList == null) continue;
                for (String p : proc.pkgList) {
                    if (pkg.equals(p)) {
                        am.forceStopPackage(pkg);
                        Log.d(TAG, "Killed: " + pkg);
                        return;
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Kill failed: " + pkg, e);
        }
    }

    // killGooglePackages() removed — pixel props kill logic moved to PixelPropsSettings fragment

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference == mAttestationMode) {
            try {
                final int mode = Integer.parseInt(String.valueOf(newValue));
                Settings.Secure.putInt(requireContext().getContentResolver(),
                        Settings.Secure.SPOOF_ATTESTATION_MODE, mode);
                forceStopPackages(requireContext(), GMS_RCS_PACKAGES);
                Toast.makeText(requireContext(),
                        R.string.spoof_attestation_mode_applied, Toast.LENGTH_SHORT).show();
                refreshAttestationMode();
            } catch (Exception e) {
                Log.e(TAG, "Failed to update attestation mode", e);
            }
            return true;
        }
        if (mSnapchatSpoof == null && mPhotosSpoof == null) return true;
        if (preference == mSnapchatSpoof) {
            scheduleKill(SNAPCHAT_PACKAGE);
        } else if (preference == mPhotosSpoof) {
            scheduleKill(PHOTOS_PACKAGE);
        }
        return true;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mHandler != null && mPendingKill != null) {
            mHandler.removeCallbacks(mPendingKill);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        getActivity().setTitle(R.string.spoofing_title);
        PreferenceUtils.reloadCustomPrimarySwitches(getPreferenceScreen());
        refreshAttestationMode();
    }

    @Override
    public int getMetricsCategory() {
        return MetricsEvent.VIEW_UNKNOWN;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.spoofing);
}
