/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import com.android.settings.R;
import com.android.systemui.rr.island.render.IslandPreviewView;
import com.android.systemui.rr.island.render.IslandRenderer;
import com.android.systemui.rr.island.render.IslandSpectrum;

/** The twelve spectrum styles, each playing in the colours picked below them. */
public class IslandSpectrumPreference extends IslandDeckPreference {
    private final IslandSpectrumView[] mTiles = new IslandSpectrumView[IslandSpectrum.MATRIX + 1];
    private IslandRenderer mRenderer;
    private int mColor;

    public IslandSpectrumPreference(Context context, AttributeSet attrs) {
        super(context, attrs, 4, 62);
    }

    void setColor(int color) {
        mColor = color;
        refresh();
    }

    /** Another colour or song: the tiles take it over and play on. */
    void refresh() {
        for (IslandSpectrumView tile : mTiles) {
            if (tile != null) {
                tile.setColor(mColor);
            }
        }
    }

    @Override
    View tile(Context context, IslandUi ui, IslandPreviewView stage, int entry) {
        if (mRenderer == null) {
            mRenderer = new IslandRenderer(context);
        }
        mTiles[entry] = new IslandSpectrumView(context, ui, stage, mRenderer, entry);
        mTiles[entry].setColor(mColor);
        return mTiles[entry];
    }

    @Override
    CharSequence note(int chosen) {
        return chosen == IslandSpectrum.BARS || IslandSpectrum.Companion.pillBands(chosen) > 0
                ? null : getContext().getString(R.string.island_spectrum_card_only);
    }
}
