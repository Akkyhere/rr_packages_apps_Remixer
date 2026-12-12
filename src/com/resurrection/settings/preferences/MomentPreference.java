/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.preferences;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.AttributeSet;
import android.view.View;

import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settingslib.Utils;

import lineageos.preference.SystemSettingSwitchPreference;

/**
 * An edge light moment: a switch, and a color dot that opens the color picker. The color is kept
 * in {@code <key>_color}; 0 means the moment's own default, the accent for most.
 */
public class MomentPreference extends SystemSettingSwitchPreference {
    private static final String NOTIFICATIONS = "edge_light_moment_notifications";
    private static final String CRIMSON = "crimson";
    private static final String MONET = "monet";
    private static final String PRISM = "prism";
    private static final int CRIMSON_COLOR = 0xFFFF003F;
    private static final int[] SPECTRUM = {0xFFFF003F, 0xFFFFB02E, 0xFF3DDC84, 0xFF3FA0FF,
            0xFFB45CFF, 0xFFFF003F};

    private String mPalette;

    public MomentPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        updateDot();
    }

    public static boolean isPreset(String palette) {
        return CRIMSON.equals(palette) || MONET.equals(palette) || PRISM.equals(palette);
    }

    public void setPalette(String palette) {
        mPalette = palette;
        updateDot();
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        View frame = holder.findViewById(android.R.id.icon_frame);
        if (frame == null) {
            frame = holder.findViewById(androidx.preference.R.id.icon_frame);
        }
        if (frame == null) {
            return;
        }
        boolean pick = hasColor() && !isPreset(mPalette);
        frame.setOnClickListener(pick ? v -> SystemSettingColorPreference.showDialog(getContext(),
                getTitle(), color(), () -> store(0), this::store) : null);
        frame.setClickable(pick);
        frame.setContentDescription(pick
                ? getContext().getString(R.string.edge_light_moment_color) : null);
    }

    /** Notifications keep the color chosen under Look. */
    private boolean hasColor() {
        return !NOTIFICATIONS.equals(getKey());
    }

    private int defaultColor() {
        switch (getKey()) {
            case "edge_light_moment_alarms":
                return 0xFFFFB02E;
            case "edge_light_moment_plugged":
                return 0xFF3DDC84;
            case "edge_light_moment_battery_low":
                return 0xFFFF3030;
            default:
                return Utils.getColorAccentDefaultColor(getContext());
        }
    }

    private int color() {
        int color = hasColor() ? Settings.System.getIntForUser(getContext().getContentResolver(),
                getKey() + "_color", 0, UserHandle.USER_CURRENT) : 0;
        return color != 0 ? color : defaultColor();
    }

    private void store(int color) {
        Settings.System.putIntForUser(getContext().getContentResolver(), getKey() + "_color",
                color, UserHandle.USER_CURRENT);
        updateDot();
    }

    private void updateDot() {
        boolean preset = hasColor() && isPreset(mPalette);
        int color = !preset ? color()
                : CRIMSON.equals(mPalette) ? CRIMSON_COLOR
                : Utils.getColorAccentDefaultColor(getContext());
        GradientDrawable dot = SystemSettingColorPreference.dot(getContext(), color);
        if (preset && PRISM.equals(mPalette)) {
            dot.setGradientType(GradientDrawable.SWEEP_GRADIENT);
            dot.setColors(SPECTRUM);
        }
        int size = Math.round(18 * getContext().getResources().getDisplayMetrics().density);
        dot.setSize(size, size);
        setIcon(dot);
    }
}
