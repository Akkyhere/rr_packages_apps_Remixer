/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.TextView;

import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.systemui.rr.island.render.IslandPreviewView;

/** How the island's springs feel, with the curve and a line about the one chosen. */
public class IslandFeelPreference extends IslandSegmentsPreference {
    private final CharSequence[] mNames;
    private final CharSequence[] mNotes;
    private IslandCurveView mCurve;
    private TextView mNote;
    private IslandPreviewView mStage;

    public IslandFeelPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.remixer_island_feel);
        mNames = context.getResources().getTextArray(R.array.island_feel_entries);
        mNotes = context.getResources().getTextArray(R.array.island_feel_notes);
    }

    void setStage(IslandPreviewView stage) {
        mStage = stage;
    }

    @Override
    void write(String key, int value) {
        super.write(key, value);
        show(value);
        mStage.setFeel(value);
        mStage.replayFeel();
    }

    @Override
    public void sync() {
        super.sync();
        show(read(getKey(), 0));
    }

    private void show(int feel) {
        if (mCurve != null && feel >= 0 && feel < mNames.length) {
            mCurve.setFeel(feel, mNames[feel]);
            mNote.setText(mNotes[feel]);
        }
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        mCurve = (IslandCurveView) holder.findViewById(R.id.island_curve);
        mCurve.setAlpha(isEnabled() ? 1f : 0.5f);
        mNote = (TextView) holder.findViewById(R.id.island_feel_note);
        show(read(getKey(), 0));
    }
}
