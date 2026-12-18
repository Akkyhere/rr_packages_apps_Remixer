/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.content.res.TypedArray;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.AttributeSet;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.systemui.rr.island.render.IslandPreviewView;
import com.android.systemui.rr.island.render.SpectrumPalette;

/** The spectrum's colours, a disc for each, and a line about the one chosen. */
public class IslandColorsPreference extends Preference {
    private final CharSequence[] mNames;
    private final CharSequence[] mNotes;
    private final SpectrumPalette mPalette = new SpectrumPalette();
    private IslandColorView[] mDots = new IslandColorView[0];
    private TextView mNote;
    private IslandPreviewView mStage;

    public IslandColorsPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.remixer_island_colors);
        setSelectable(false);
        setPersistent(false);
        final TypedArray a = context.obtainStyledAttributes(attrs,
                new int[] {android.R.attr.entries});
        mNames = a.getTextArray(0);
        a.recycle();
        mNotes = context.getResources().getTextArray(R.array.island_spectrum_color_notes);
    }

    void setStage(IslandPreviewView stage) {
        mStage = stage;
    }

    private void pick(int color) {
        Settings.System.putIntForUser(getContext().getContentResolver(), getKey(), color,
                UserHandle.USER_CURRENT);
        callChangeListener(color);
        sync();
    }

    /** Takes the stage's colours and marks the chosen disc. */
    void sync() {
        if (mDots.length == 0) {
            return;
        }
        final int chosen = Settings.System.getIntForUser(getContext().getContentResolver(),
                getKey(), SpectrumPalette.ALBUM, UserHandle.USER_CURRENT);
        for (int i = 0; i < mDots.length; i++) {
            mStage.setPalette(mPalette, i);
            mDots[i].setColors(mPalette, i == SpectrumPalette.RAINBOW);
            mDots[i].setSelected(i == chosen);
        }
        if (chosen >= 0 && chosen < mNames.length) {
            mNote.setText(getContext().getString(R.string.island_spectrum_color_note,
                    mNames[chosen], mNotes[chosen]));
        }
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final Context context = getContext();
        final IslandUi ui = new IslandUi(context);
        final boolean enabled = isEnabled();
        mNote = (TextView) holder.findViewById(R.id.island_color_note);
        final LinearLayout row = (LinearLayout) holder.findViewById(R.id.island_colors);
        row.removeAllViews();
        mDots = new IslandColorView[mNames.length];
        for (int i = 0; i < mNames.length; i++) {
            final int color = i;
            mDots[i] = new IslandColorView(context, ui);
            mDots[i].setContentDescription(mNames[i]);
            mDots[i].setEnabled(enabled);
            mDots[i].setAlpha(enabled ? 1f : 0.5f);
            mDots[i].setOnClickListener(v -> pick(color));
            row.addView(mDots[i], new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        sync();
    }
}
