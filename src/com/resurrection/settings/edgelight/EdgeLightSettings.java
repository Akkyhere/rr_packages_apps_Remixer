package com.resurrection.settings.edgelight;

import android.os.Bundle;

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
