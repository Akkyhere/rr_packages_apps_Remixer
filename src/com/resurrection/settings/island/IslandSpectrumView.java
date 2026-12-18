/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;

import com.android.systemui.rr.island.render.IslandPreviewView;
import com.android.systemui.rr.island.render.IslandRenderer;
import com.android.systemui.rr.island.render.IslandSpectrum;
import com.android.systemui.rr.island.render.SpectrumBands;
import com.android.systemui.rr.island.render.SpectrumPalette;

/** One of the spectrum's styles, playing along with the stage. */
final class IslandSpectrumView extends IslandTileView {
    /** How many bands fill a tile, by style; the three rings have their own. */
    private static final int[] BANDS = {12, 12, 10, 12, 13, 18, 13, 0, 0, 0, 12, 12};

    private final IslandPreviewView mStage;
    private final IslandRenderer mRenderer;
    private final IslandSpectrum mSpectrum;
    private final SpectrumPalette mPalette = new SpectrumPalette();
    private final int mStyle;
    private int mColor;

    IslandSpectrumView(Context context, IslandUi ui, IslandPreviewView stage,
            IslandRenderer renderer, int style) {
        super(context, ui);
        mStage = stage;
        mRenderer = renderer;
        mSpectrum = new IslandSpectrum(ui.density);
        mStyle = style;
    }

    void setColor(int color) {
        mColor = color;
        invalidate();
    }

    @Override
    void drawInside(Canvas canvas) {
        final float d = mUi.density;
        final long now = SystemClock.uptimeMillis();
        mStage.getBeat().step(now);
        final SpectrumBands bands = mStage.getBeat().getBands();
        mStage.setPalette(mPalette, mColor);
        if (IslandSpectrum.Companion.isRing(mStyle)) {
            final float cx = mBox.centerX();
            final float cy = mBox.centerY();
            mSpectrum.ring(canvas, mStyle, bands, mPalette, cx, cy,
                    mBox.height() / 2f - 5 * d, 12 * d, now, 1f);
            mRenderer.drawRound(canvas, mStage.getCover(), cx, cy, 20 * d, 10 * d, 1f);
        } else {
            final float width = mBox.width() - 22 * d;
            mSpectrum.line(canvas, mStyle, bands, mPalette, mBox.left + 11 * d, mBox.top + 12 * d,
                    width, mBox.height() - 24 * d, now, BANDS[mStyle], 1f, width, false);
        }
        if (bands.moving(now) || mStyle == IslandSpectrum.PEAKS && !mSpectrum.getResting()) {
            drawSoon();
        }
    }
}
