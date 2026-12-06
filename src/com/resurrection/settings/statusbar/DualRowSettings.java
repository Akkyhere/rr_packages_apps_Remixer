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
import com.resurrection.settings.island.IslandSegmentsPreference;

import java.text.DecimalFormat;

public class DualRowSettings extends SettingsPreferenceFragment {
    static final String ON = "use_dual_statusbar_mod";
    static final String SIDES = "dual_statusbar_sides";
    static final String LEFT_TOP = "dual_statusbar_left_top";
    static final String RIGHT_TOP = "dual_statusbar_right_top";
    static final String NOTIF_ICONS = "dual_statusbar_notif_icons";
    static final String CORNERS = "dual_statusbar_corners";
    static final String LOCKSCREEN = "dual_statusbar_lockscreen";
    static final String LANDSCAPE = "dual_statusbar_landscape";
    static final String CLEARANCE = "dual_statusbar_clearance";
    static final String GAP = "dual_statusbar_gap";
    static final String TRAFFIC_PILL = "dual_statusbar_traffic_pill";
    static final String BATTERY_LINE = "dual_statusbar_battery_line";
    static final String DAY_COLOR = "dual_statusbar_day_color";
    static final int LEFT_ONLY = 1;
    static final int RIGHT_ONLY = 2;
    static final int ICONS_TOP = 1;
    static final int STACK = 2;
    static final int SPEED_TOP = 2;
    static final int NETWORK_TOP = 3;
    static final int BIG_DAY = 3;
    private static final String[] KEYS = {ON, SIDES, LEFT_TOP, RIGHT_TOP, NOTIF_ICONS, CORNERS,
            LOCKSCREEN, LANDSCAPE, TRAFFIC_PILL, BATTERY_LINE, DAY_COLOR};
    private static final String[] SIZES = {CLEARANCE, "statusbar_extra_padding_top",
            "statusbar_extra_padding_start", "statusbar_extra_padding_end", GAP};

    private final ContentObserver mObserver = new ContentObserver(
            new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            update();
        }
    };
    private final DualRowStepperPreference[] mSteppers =
            new DualRowStepperPreference[SIZES.length];
    private DualRowStagePreference mStage;
    private DualRowPresetsPreference mPresets;
    private IslandSegmentsPreference mSides;
    private IslandSegmentsPreference mPill;
    private IslandSegmentsPreference mDay;
    private DualRowDeckPreference mLeftTop;
    private DualRowDeckPreference mRightTop;
    private DualRowStepperPreference mGap;
    private Preference mMaster;
    private Preference mLockscreen;
    private Preference mLandscape;
    private Preference mReset;

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);
        addPreferencesFromResource(R.xml.remixer_dual_row);
        mStage = findPreference("dual_row_stage");
        mPresets = findPreference("dual_row_presets");
        mSides = findPreference(SIDES);
        mPill = findPreference(TRAFFIC_PILL);
        mDay = findPreference(DAY_COLOR);
        mMaster = findPreference(ON);
        mLeftTop = findPreference(LEFT_TOP);
        mRightTop = findPreference(RIGHT_TOP);
        mLockscreen = findPreference(LOCKSCREEN);
        mLandscape = findPreference(LANDSCAPE);
        mReset = findPreference("dual_row_reset");
        mGap = findPreference(GAP);
        for (int i = 0; i < SIZES.length; i++) {
            mSteppers[i] = findPreference(SIZES[i]);
        }
        mReset.setOnPreferenceClickListener(preference -> {
            for (String key : SIZES) {
                Settings.System.putInt(getContentResolver(), key, 0);
            }
            return true;
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        final ContentResolver resolver = getContentResolver();
        for (String key : KEYS) {
            resolver.registerContentObserver(Settings.System.getUriFor(key), false, mObserver);
        }
        for (String key : SIZES) {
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
        final DualRowLook look = DualRowLook.read(getContentResolver(), portrait.notifications);
        final float avail = portrait.height - portrait.top;
        final float slack = Math.max(0, avail - 2 * portrait.icon);
        final int room = Math.min(6, (int) slack);
        mMaster.setEnabled(portrait.fits);
        mMaster.setSummary(!portrait.fits
                ? getString(R.string.dual_row_too_short, dp(portrait.height))
                : look.on ? getString(R.string.dual_row_on,
                        dp((avail - Math.max(-slack, Math.min(slack, look.gap))) / 2))
                : getString(R.string.dual_row_off));
        mGap.setRange(-room, room);
        mGap.setEnabled(room > 0);
        mGap.setSummary(room > 0 ? getString(R.string.dual_row_gap_summary, room)
                : getString(R.string.dual_row_gap_none));
        mLeftTop.setEnabled(look.sides != RIGHT_ONLY);
        mLeftTop.setSummary(look.sides == RIGHT_ONLY ? R.string.dual_row_left_one
                : R.string.dual_row_left_top_summary);
        mRightTop.setEnabled(look.sides != LEFT_ONLY);
        mRightTop.setSummary(look.sides == LEFT_ONLY ? R.string.dual_row_right_one
                : R.string.dual_row_right_top_summary);
        mLockscreen.setEnabled(look.sides != LEFT_ONLY && look.right != SPEED_TOP);
        mLockscreen.setSummary(look.sides == LEFT_ONLY ? R.string.dual_row_lockscreen_needs_right
                : look.right == SPEED_TOP ? R.string.dual_row_lockscreen_speed
                : R.string.dual_row_lockscreen_summary);
        mPill.setEnabled(look.sides != LEFT_ONLY);
        mPill.setSummary(look.sides == LEFT_ONLY ? R.string.dual_row_lockscreen_needs_right
                : look.traffic == DualRowLook.END ? R.string.dual_row_pill_summary
                : R.string.dual_row_pill_off);
        final boolean bigDay = look.left == BIG_DAY && look.sides != RIGHT_ONLY;
        mDay.setEnabled(bigDay);
        mDay.setSummary(bigDay ? R.string.dual_row_day_summary : R.string.dual_row_day_off);
        mSides.sync();
        mPill.sync();
        mLandscape.setEnabled(landscape.fits);
        mLandscape.setSummary(landscape.fits ? R.string.dual_row_landscape_summary
                : R.string.dual_row_landscape_too_short);
        mSteppers[0].setEnabled(portrait.gap > 0);
        mSteppers[0].setSummary(portrait.gap > 0 ? R.string.dual_row_clearance_summary
                : R.string.dual_row_clearance_none);
        boolean sized = false;
        for (DualRowStepperPreference stepper : mSteppers) {
            stepper.sync();
            sized |= stepper.value() != 0;
        }
        mReset.setEnabled(sized);
        mStage.update(portrait, landscape, look);
        mPresets.update(portrait, look);
        mLeftTop.update(portrait, look);
        mRightTop.update(portrait, look);
    }

    static String dp(float value) {
        return new DecimalFormat("0.#").format(value);
    }

    @Override
    public int getMetricsCategory() {
        return MetricsEvent.VIEW_UNKNOWN;
    }
}
