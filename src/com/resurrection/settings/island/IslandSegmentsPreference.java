/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.AttributeSet;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;

/** One segment per entry, kept as an int. */
public class IslandSegmentsPreference extends Preference {
    private final CharSequence[] mEntries;
    private final int[] mValues;
    private TextView[] mSegments = new TextView[0];

    public IslandSegmentsPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.remixer_island_segments);
        setSelectable(false);
        setPersistent(false);
        final TypedArray a = context.obtainStyledAttributes(attrs,
                new int[] {android.R.attr.entries, android.R.attr.entryValues});
        mEntries = a.getTextArray(0);
        final CharSequence[] values = a.getTextArray(1);
        a.recycle();
        mValues = new int[mEntries.length];
        for (int i = 0; i < mValues.length; i++) {
            mValues[i] = values == null ? i : Integer.parseInt(values[i].toString());
        }
    }

    int read(String key, int def) {
        return Settings.System.getIntForUser(getContext().getContentResolver(), key, def,
                UserHandle.USER_CURRENT);
    }

    void write(String key, int value) {
        Settings.System.putIntForUser(getContext().getContentResolver(), key, value,
                UserHandle.USER_CURRENT);
    }

    private int value() {
        final int value = read(getKey(), mValues[0]);
        for (int i = 0; i < mValues.length; i++) {
            if (mValues[i] == value) {
                return i;
            }
        }
        return -1;
    }

    public void sync() {
        final int value = value();
        for (int i = 0; i < mSegments.length; i++) {
            mSegments[i].setSelected(i == value);
        }
    }

    private void pick(int entry) {
        write(getKey(), mValues[entry]);
        callChangeListener(mValues[entry]);
        for (int i = 0; i < mSegments.length; i++) {
            mSegments[i].setSelected(i == entry);
        }
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final Context context = getContext();
        final IslandUi ui = new IslandUi(context);
        final boolean enabled = isEnabled();
        final LinearLayout track = (LinearLayout) holder.findViewById(R.id.island_segments);
        final GradientDrawable shape = new GradientDrawable();
        shape.setColor(ui.track);
        shape.setStroke(Math.round(ui.density), ui.outline);
        shape.setCornerRadius(23 * ui.density);
        track.setBackground(shape);
        track.setAlpha(enabled ? 1f : 0.5f);
        track.removeAllViews();
        mSegments = new TextView[mEntries.length];
        final int value = value();
        for (int i = 0; i < mEntries.length; i++) {
            final int entry = i;
            final TextView segment = ui.pill(context, mEntries[i],
                    IslandUi.selected(ui.accent, Color.TRANSPARENT), null,
                    IslandUi.selected(ui.onAccent, ui.muted), 38, 700);
            final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    Math.round(38 * ui.density), 1f);
            lp.setMarginStart(i == 0 ? 0 : Math.round(4 * ui.density));
            segment.setPadding(0, 0, 0, 0);
            segment.setSelected(i == value);
            segment.setEnabled(enabled);
            segment.setOnClickListener(v -> pick(entry));
            segment.setAccessibilityDelegate(IslandUi.RADIO);
            track.addView(segment, lp);
            mSegments[i] = segment;
        }
    }
}
