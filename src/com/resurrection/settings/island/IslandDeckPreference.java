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
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.systemui.rr.island.render.IslandPreviewView;

/** A titled deck with a tile per entry, the chosen one kept as an int. */
abstract class IslandDeckPreference extends Preference {
    private final CharSequence[] mNames;
    private final int mAcross;
    private final int mTileDp;
    private View[] mColumns = new View[0];
    private TextView mNote;
    IslandPreviewView mStage;

    IslandDeckPreference(Context context, AttributeSet attrs, int across, int tileDp) {
        super(context, attrs);
        setLayoutResource(R.layout.remixer_island_deck);
        setSelectable(false);
        setPersistent(false);
        final TypedArray a = context.obtainStyledAttributes(attrs,
                new int[] {android.R.attr.entries});
        mNames = a.getTextArray(0);
        a.recycle();
        mAcross = across;
        mTileDp = tileDp;
    }

    abstract View tile(Context context, IslandUi ui, IslandPreviewView stage, int entry);

    /** The stage whose music and colours the tiles share. */
    final void setStage(IslandPreviewView stage) {
        mStage = stage;
    }

    int chosen() {
        return Settings.System.getIntForUser(getContext().getContentResolver(), getKey(), 0,
                UserHandle.USER_CURRENT);
    }

    void pick(int entry) {
        Settings.System.putIntForUser(getContext().getContentResolver(), getKey(), entry,
                UserHandle.USER_CURRENT);
        callChangeListener(entry);
        sync();
    }

    /** A line under the deck about the chosen entry, if it needs one. */
    CharSequence note(int chosen) {
        return null;
    }

    /** Marks the chosen tile in place; no view is rebuilt for a pick. */
    void sync() {
        final int chosen = chosen();
        for (int i = 0; i < mColumns.length; i++) {
            mColumns[i].setSelected(i == chosen);
        }
        if (mNote != null) {
            final CharSequence note = note(chosen);
            mNote.setText(note);
            mNote.setVisibility(note == null ? View.GONE : View.VISIBLE);
        }
    }

    /** Another song is on: the tiles take its cover and colours. */
    void refresh() {
        for (View column : mColumns) {
            ((IslandTileView) ((ViewGroup) column).getChildAt(0)).refresh();
        }
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final Context context = getContext();
        final IslandUi ui = new IslandUi(context);
        final boolean enabled = isEnabled();
        final LinearLayout deck = (LinearLayout) holder.findViewById(R.id.island_deck);
        deck.removeAllViews();
        mNote = (TextView) holder.findViewById(R.id.island_deck_note);
        mColumns = new View[mNames.length];
        LinearLayout row = null;
        for (int i = 0; i < mNames.length; i++) {
            final int entry = i;
            if (i % mAcross == 0) {
                row = new LinearLayout(context);
                final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = i == 0 ? 0 : Math.round(6 * ui.density);
                deck.addView(row, lp);
            }
            final View tile = tile(context, ui, mStage, i);
            mColumns[i] = ui.deckColumn(context, tile, mNames[i], i % mAcross);
            tile.getLayoutParams().height = Math.round(mTileDp * ui.density);
            mColumns[i].setEnabled(enabled);
            mColumns[i].setAlpha(enabled ? 1f : 0.5f);
            mColumns[i].setOnClickListener(v -> pick(entry));
            row.addView(mColumns[i]);
        }
        sync();
    }
}
