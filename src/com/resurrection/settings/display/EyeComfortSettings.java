/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.display;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;

import com.android.internal.logging.nano.MetricsProto.MetricsEvent;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.resurrection.settings.preferences.SystemSettingSeekBarPreference;

/** Remixer > Display > Circadian eye comfort: solar Kelvin ramp, low-nit curve and PWM bridge. */
public class EyeComfortSettings extends SettingsPreferenceFragment {
    public static final String KEY_CIRCADIAN = "rr_circadian_eye_comfort";
    public static final String KEY_KELVIN_MIN = "rr_circadian_kelvin_min";
    public static final String KEY_EYE_HEALTH_CURVE = "rr_eye_health_curve";
    public static final String KEY_PWM_MODE = "rr_display_pwm_mode";
    public static final int MIN_KELVIN = 2700;
    public static final int MAX_KELVIN = 4500;
    public static final int DEFAULT_KELVIN_MIN = 3000;

    private static final String KEY_PREVIEW = "eye_comfort_preview";
    private static final String KEY_PWM_CATEGORY = "eye_comfort_pwm_category";
    private static final String KEY_PWM_SUPPORTED_GLOBAL = "rr_display_pwm_supported";

    private final ContentObserver mObserver = new ContentObserver(
            new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            refreshPreview();
        }
    };

    private CircadianPreviewPreference mPreview;
    private SystemSettingSeekBarPreference mKelvinSlider;

    /** Summary shown on the entry row in Remixer Miscellaneous. */
    public static CharSequence summary(Context context) {
        final ContentResolver resolver = context.getContentResolver();
        final boolean active = Settings.System.getIntForUser(resolver, KEY_CIRCADIAN, 0,
                UserHandle.USER_CURRENT) != 0;
        if (active) {
            final int kelvin = clampKelvin(Settings.System.getIntForUser(resolver, KEY_KELVIN_MIN,
                    DEFAULT_KELVIN_MIN, UserHandle.USER_CURRENT));
            return context.getString(R.string.eye_comfort_summary_active, kelvin);
        }
        return context.getString(R.string.eye_comfort_summary);
    }

    /** ColorDisplayService sets it when it found an anti-flicker node it can write. */
    public static boolean isPwmSupported(Context context) {
        return Settings.Global.getInt(context.getContentResolver(),
                KEY_PWM_SUPPORTED_GLOBAL, 0) == 1;
    }

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);
        addPreferencesFromResource(R.xml.remixer_eye_comfort);
        final Context context = getPrefContext();
        mPreview = findPreference(KEY_PREVIEW);
        mKelvinSlider = findPreference(KEY_KELVIN_MIN);
        if (mKelvinSlider != null) {
            mKelvinSlider.setExtraChangeListener((slider, value, fromUser) -> {
                if (fromUser && mPreview != null) {
                    mPreview.updateState(isCircadianActive(), clampKelvin(Math.round(value)));
                }
            });
        }
        if (!isPwmSupported(context)) {
            removePreference(KEY_PWM_CATEGORY);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        final ContentResolver resolver = getContentResolver();
        resolver.registerContentObserver(Settings.System.getUriFor(KEY_CIRCADIAN), false,
                mObserver);
        resolver.registerContentObserver(Settings.System.getUriFor(KEY_KELVIN_MIN), false,
                mObserver);
        refreshPreview();
    }

    @Override
    public void onStop() {
        getContentResolver().unregisterContentObserver(mObserver);
        super.onStop();
    }

    private boolean isCircadianActive() {
        return Settings.System.getIntForUser(getContentResolver(), KEY_CIRCADIAN, 0,
                UserHandle.USER_CURRENT) != 0;
    }

    private void refreshPreview() {
        if (mPreview == null) {
            return;
        }
        final int kelvin = clampKelvin(Settings.System.getIntForUser(getContentResolver(),
                KEY_KELVIN_MIN, DEFAULT_KELVIN_MIN, UserHandle.USER_CURRENT));
        mPreview.updateState(isCircadianActive(), kelvin);
    }

    private static int clampKelvin(int kelvin) {
        return Math.max(MIN_KELVIN, Math.min(MAX_KELVIN, kelvin));
    }

    @Override
    public int getMetricsCategory() {
        return MetricsEvent.VIEW_UNKNOWN;
    }
}
