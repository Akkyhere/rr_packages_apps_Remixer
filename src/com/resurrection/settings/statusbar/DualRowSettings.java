/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.statusbar;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.Resources;
import android.database.ContentObserver;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Surface;

import androidx.preference.Preference;

import com.android.internal.logging.nano.MetricsProto.MetricsEvent;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;

public class DualRowSettings extends SettingsPreferenceFragment {
    static final String ON = "use_dual_statusbar_mod";
    static final String SIDES = "dual_statusbar_sides";
    static final String LEFT_TOP = "dual_statusbar_left_top";
    static final String RIGHT_TOP = "dual_statusbar_right_top";
    static final String NOTIF_ICONS = "dual_statusbar_notif_icons";
    static final String CORNERS = "dual_statusbar_corners";
    static final String LOCKSCREEN = "dual_statusbar_lockscreen";
    static final String LANDSCAPE = "dual_statusbar_landscape";
    static final int LEFT_ONLY = 1;
    static final int RIGHT_ONLY = 2;
    private static final String[] KEYS = {ON, SIDES, LEFT_TOP, RIGHT_TOP, NOTIF_ICONS, CORNERS,
            LOCKSCREEN, LANDSCAPE, "statusbar_extra_padding_start",
            "statusbar_extra_padding_top", "statusbar_extra_padding_end"};

    private final ContentObserver mObserver = new ContentObserver(
            new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            update();
        }
    };
    private DualRowStagePreference mStage;
    private Preference mMaster;
    private Preference mLeftTop;
    private Preference mRightTop;
    private Preference mLockscreen;
    private Preference mLandscape;

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);
        addPreferencesFromResource(R.xml.remixer_dual_row);
        mStage = findPreference("dual_row_stage");
        mMaster = findPreference(ON);
        mLeftTop = findPreference(LEFT_TOP);
        mRightTop = findPreference(RIGHT_TOP);
        mLockscreen = findPreference(LOCKSCREEN);
        mLandscape = findPreference(LANDSCAPE);
    }

    @Override
    public void onStart() {
        super.onStart();
        final ContentResolver resolver = getContentResolver();
        for (String key : KEYS) {
            resolver.registerContentObserver(Settings.System.getUriFor(key), false, mObserver);
        }
        update();
    }

    @Override
    public void onStop() {
        getContentResolver().unregisterContentObserver(mObserver);
        super.onStop();
    }

    private void update() {
        final Context context = getContext();
        if (context == null) {
            return;
        }
        final Resources systemUi = DualRowBar.systemUi(context);
        final DualRowBar portrait = new DualRowBar(context, systemUi, Surface.ROTATION_0);
        final DualRowBar landscape = new DualRowBar(context, systemUi, Surface.ROTATION_90);
        final int sides = Settings.System.getInt(getContentResolver(), SIDES, 0);
        final boolean on = Settings.System.getInt(getContentResolver(), ON, 0) != 0;
        mMaster.setEnabled(portrait.fits);
        mMaster.setSummary(!portrait.fits ? R.string.dual_row_too_short
                : on ? R.string.dual_row_on : R.string.dual_row_off);
        mLeftTop.setEnabled(sides != RIGHT_ONLY);
        mLeftTop.setSummary(sides == RIGHT_ONLY ? R.string.dual_row_left_one
                : R.string.dual_row_left_top_summary);
        mRightTop.setEnabled(sides != LEFT_ONLY);
        mRightTop.setSummary(sides == LEFT_ONLY ? R.string.dual_row_right_one
                : R.string.dual_row_right_top_summary);
        mLockscreen.setEnabled(sides != LEFT_ONLY);
        mLockscreen.setSummary(sides == LEFT_ONLY ? R.string.dual_row_lockscreen_needs_right
                : R.string.dual_row_lockscreen_summary);
        mLandscape.setEnabled(landscape.fits);
        mLandscape.setSummary(landscape.fits ? R.string.dual_row_landscape_summary
                : R.string.dual_row_landscape_too_short);
        mStage.update(portrait, landscape);
    }

    @Override
    public int getMetricsCategory() {
        return MetricsEvent.VIEW_UNKNOWN;
    }
}
