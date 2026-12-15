/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.statusbar;

import android.content.Context;
import android.content.res.TypedArray;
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

public class DualRowDeckPreference extends Preference {
    private final CharSequence[] mEntries;
    private final int[] mValues;
    private View[] mColumns = new View[0];
    private DualRowThumbView[] mTiles = new DualRowThumbView[0];
    private DualRowPainter mPainter;
    private DualRowBar mBar;
    private DualRowLook mLook;

    public DualRowDeckPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.remixer_dual_row_deck);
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

    void update(DualRowBar bar, DualRowLook look) {
        mBar = bar;
        mLook = look;
        if (mPainter != null) {
            mPainter.refresh();
        }
        push();
    }

    private void push() {
        if (mBar == null) {
            return;
        }
        final int value = mLook.get(getKey());
        for (int i = 0; i < mTiles.length; i++) {
            mTiles[i].set(mBar, mLook.tile().set(getKey(), mValues[i]));
            mColumns[i].setSelected(mValues[i] == value);
        }
    }

    private void pick(int entry) {
        Settings.System.putIntForUser(getContext().getContentResolver(), getKey(),
                mValues[entry], UserHandle.USER_CURRENT);
        for (int i = 0; i < mColumns.length; i++) {
            mColumns[i].setSelected(i == entry);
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
        final int ends = DualRowSettings.RIGHT_TOP.equals(getKey())
                ? DualRowThumbView.RIGHT : DualRowThumbView.LEFT;
        final LinearLayout deck = (LinearLayout) holder.findViewById(R.id.dual_row_deck);
        deck.removeAllViews();
        mColumns = new View[mEntries.length];
        mTiles = new DualRowThumbView[mEntries.length];
        LinearLayout row = null;
        for (int i = 0; i < mEntries.length; i++) {
            final int entry = i;
            if (i % 2 == 0) {
                row = new LinearLayout(context);
                final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = i == 0 ? 0 : Math.round(8 * ui.density);
                deck.addView(row, lp);
            }
            mTiles[i] = new DualRowThumbView(context, ui, mPainter, ends);
            mColumns[i] = ui.deckColumn(context, mTiles[i], mEntries[i], i % 2);
            mColumns[i].setEnabled(enabled);
            mColumns[i].setAlpha(enabled ? 1f : 0.5f);
            mColumns[i].setOnClickListener(v -> pick(entry));
            row.addView(mColumns[i]);
        }
        if (mEntries.length % 2 != 0) {
            final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 0, 1f);
            lp.setMarginStart(Math.round(4 * ui.density));
            row.addView(new View(context), lp);
        }
        push();
    }
}
