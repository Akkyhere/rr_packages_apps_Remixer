package com.resurrection.settings.edgelight;

import android.os.Bundle;
import android.os.SystemClock;
import android.os.UserHandle;
import android.provider.Settings;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;

import com.android.internal.logging.nano.MetricsProto.MetricsEvent;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.resurrection.settings.preferences.MomentPreference;

/** Edge lighting: a live preview, then the options SystemUI's EdgeLightView reads. */
public class EdgeLightSettings extends SettingsPreferenceFragment {
    private static final String KEY_COLOR_MODE = "edge_light_color_mode";
    private static final String KEY_CUSTOM_COLOR = "edge_light_custom_color";
    private static final String COLOR_MODE_CUSTOM = "custom";
    private static final String KEY_MOMENTS = "edge_light_moments";
    private static final String KEY_MOMENTS_FOOTER = "edge_light_moments_footer";
    private static final String KEY_PALETTE = "rr_edge_scene_palette";
    private static final String KEY_PLAY = "edge_light_moment_play";
    private static final String KEY_PREVIEW = "rr_edge_scene_preview";
    private static final String[] SCENES = {"alert", "call", "alarm", "plugged", "battery_low",
            "unlock", "media"};
    private static final int[] SCENE_TITLES = {R.string.edge_light_moment_alerts,
            R.string.edge_light_moment_calls, R.string.edge_light_moment_alarms,
            R.string.edge_light_moment_plugged, R.string.edge_light_moment_battery_low,
            R.string.edge_light_moment_unlock, R.string.edge_light_moment_media};

    private AlertDialog mPlayDialog;

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);
        addPreferencesFromResource(R.xml.remixer_edge_light);

        ListPreference mode = findPreference(KEY_COLOR_MODE);
        Preference custom = findPreference(KEY_CUSTOM_COLOR);
        custom.setVisible(COLOR_MODE_CUSTOM.equals(mode.getValue()));
        mode.setOnPreferenceChangeListener((preference, value) -> {
            custom.setVisible(COLOR_MODE_CUSTOM.equals(value));
            return true;
        });

        ListPreference palette = findPreference(KEY_PALETTE);
        applyPalette(palette.getValue());
        palette.setOnPreferenceChangeListener((preference, value) -> {
            applyPalette((String) value);
            return true;
        });
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mPlayDialog != null) {
            mPlayDialog.dismiss();
            mPlayDialog = null;
        }
    }

    @Override
    public boolean onPreferenceTreeClick(Preference preference) {
        if (!KEY_PLAY.equals(preference.getKey())) {
            return super.onPreferenceTreeClick(preference);
        }
        CharSequence[] titles = new CharSequence[SCENE_TITLES.length];
        for (int i = 0; i < titles.length; i++) {
            titles[i] = getText(SCENE_TITLES[i]);
        }
        mPlayDialog = new AlertDialog.Builder(getContext())
                .setTitle(preference.getTitle())
                .setItems(titles, (dialog, which) -> Settings.System.putStringForUser(
                        getContext().getContentResolver(), KEY_PREVIEW,
                        SCENES[which] + ":" + SystemClock.uptimeMillis(), UserHandle.USER_CURRENT))
                .show();
        return true;
    }

    private void applyPalette(String palette) {
        PreferenceGroup moments = findPreference(KEY_MOMENTS);
        for (int i = 0; i < moments.getPreferenceCount(); i++) {
            Preference moment = moments.getPreference(i);
            if (moment instanceof MomentPreference) {
                ((MomentPreference) moment).setPalette(palette);
            }
        }
        findPreference(KEY_MOMENTS_FOOTER).setTitle(MomentPreference.isPreset(palette)
                ? R.string.edge_light_moments_footer_preset : R.string.edge_light_moments_footer);
    }

    @Override
    public int getMetricsCategory() {
        return MetricsEvent.VIEW_UNKNOWN;
    }
}
