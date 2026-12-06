/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.statusbar;

import android.content.ContentResolver;
import android.content.Context;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.resurrection.settings.island.IslandUi;

public class DualRowPresetsPreference extends Preference {
    private static final String[] KEYS = {DualRowSettings.SIDES, DualRowSettings.LEFT_TOP,
            DualRowSettings.RIGHT_TOP, DualRowSettings.TRAFFIC_PILL};
    private static final int[][] PRESETS = {
            {0, 0, 0, 0},
            {0, DualRowSettings.BIG_DAY, 0, 1},
            {0, 0, DualRowSettings.SPEED_TOP, 1},
            {0, DualRowSettings.STACK, DualRowSettings.ICONS_TOP, 0},
            {DualRowSettings.RIGHT_ONLY, 0, 0, 0}};

    private View[] mColumns = new View[0];
    private DualRowThumbView[] mTiles = new DualRowThumbView[0];
    private DualRowPainter mPainter;
    private DualRowBar mBar;
    private DualRowLook mLook;

    public DualRowPresetsPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.remixer_dual_row_deck);
        setSelectable(false);
        setPersistent(false);
    }

    void update(DualRowBar bar, DualRowLook look) {
        mBar = bar;
        mLook = look;
        setSummary(getContext().getResources()
                .getStringArray(R.array.dual_row_preset_summaries)[chosen()]);
        if (mPainter != null) {
            mPainter.refresh();
        }
        push();
    }

    private int chosen() {
        for (int i = 0; i < PRESETS.length; i++) {
            boolean match = true;
            for (int k = 0; k < KEYS.length; k++) {
                match &= mLook.get(KEYS[k]) == PRESETS[i][k];
            }
            if (match) {
                return i;
            }
        }
        return PRESETS.length;
    }

    private void push() {
        if (mBar == null) {
            return;
        }
        final int chosen = chosen();
        for (int i = 0; i < mTiles.length; i++) {
            final DualRowLook look = mLook.tile();
            if (i < PRESETS.length) {
                for (int k = 0; k < KEYS.length; k++) {
                    look.set(KEYS[k], PRESETS[i][k]);
                }
            } else {
                look.set(DualRowSettings.SIDES, mLook.sides);
            }
            mTiles[i].set(mBar, look);
            mColumns[i].setSelected(i == chosen);
        }
    }

    private void pick(int preset) {
        final ContentResolver resolver = getContext().getContentResolver();
        for (int k = 0; k < KEYS.length; k++) {
            Settings.System.putIntForUser(resolver, KEYS[k], PRESETS[preset][k],
                    UserHandle.USER_CURRENT);
        }
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final Context context = getContext();
        final IslandUi ui = new IslandUi(context);
        if (mPainter == null) {
            mPainter = new DualRowPainter(context);
        }
        final boolean enabled = isEnabled();
        final String[] names = context.getResources().getStringArray(R.array.dual_row_presets);
        final String[] summaries = context.getResources()
                .getStringArray(R.array.dual_row_preset_summaries);
        final LinearLayout deck = (LinearLayout) holder.findViewById(R.id.dual_row_deck);
        deck.removeAllViews();
        mColumns = new View[names.length];
        mTiles = new DualRowThumbView[names.length];
        LinearLayout row = null;
        for (int i = 0; i < names.length; i++) {
            final int preset = i;
            if (i % 2 == 0) {
                row = new LinearLayout(context);
                final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = i == 0 ? 0 : Math.round(8 * ui.density);
                deck.addView(row, lp);
            }
            mTiles[i] = new DualRowThumbView(context, ui, mPainter, DualRowThumbView.BOTH);
            mColumns[i] = ui.deckColumn(context, mTiles[i], names[i], i % 2);
            mColumns[i].setContentDescription(names[i] + ", " + summaries[i]);
            mColumns[i].setEnabled(enabled);
            mColumns[i].setAlpha(enabled ? 1f : 0.5f);
            if (i < PRESETS.length) {
                mColumns[i].setOnClickListener(v -> pick(preset));
            }
            row.addView(mColumns[i]);
        }
        if (names.length % 2 != 0) {
            final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 0, 1f);
            lp.setMarginStart(Math.round(4 * ui.density));
            row.addView(new View(context), lp);
        }
        push();
    }
}
