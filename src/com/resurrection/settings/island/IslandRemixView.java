/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;

import androidx.core.graphics.ColorUtils;

import com.android.systemui.rr.island.render.IslandFace;
import com.android.systemui.rr.island.render.IslandPreviewView;
import com.android.systemui.rr.island.render.IslandRenderer;
import com.android.systemui.rr.island.render.SampleBeat;
import com.android.systemui.rr.island.render.SpectrumPalette;

/** A Remix's own pill over a patch of its colours. It only moves while it's the one chosen. */
final class IslandRemixView extends IslandTileView {
    /** How much of the island's width a tile shows, in dp. */
    private static final float SPAN = 154;

    private final IslandPreviewView mStage;
    private final IslandRemix mRemix;
    private final IslandRenderer mRenderer;
    private final SpectrumPalette mPalette = new SpectrumPalette();
    private final RectF mPill = new RectF();
    private final float mLens;
    private IslandFace mFace;

    IslandRemixView(Context context, IslandUi ui, IslandPreviewView stage, IslandRemix remix) {
        super(context, ui);
        mStage = stage;
        mRemix = remix;
        mFace = stage.music();
        mRenderer = new IslandRenderer(context);
        mRenderer.setLook(remix.get(IslandSettings.LOOK));
        mRenderer.setSurface(remix.get(IslandSettings.SURFACE));
        mRenderer.setRimMode(remix.get(IslandSettings.RIM));
        mRenderer.setAccent(context.getColor(android.R.color.system_accent1_400));
        mRenderer.setAlbumTint(remix.get(IslandSettings.ALBUM_TINT) != 0);
        mRenderer.setSpectrumStyle(remix.get(IslandSettings.SPECTRUM_STYLE));
        mRenderer.setSpectrumColor(remix.get(IslandSettings.SPECTRUM_COLOR));
        mRenderer.setBands(remix.get(IslandSettings.BARS) != 0 ? stage.getBeat().getBands() : null);
        final float d = ui.density;
        mPill.set(7 * d, -18.67f * d, 147 * d, 18.67f * d);
        mLens = 13.67f * d;
    }

    @Override
    void refresh() {
        mFace = mStage.music();
        super.refresh();
    }

    @Override
    Shader background() {
        mStage.setPalette(mPalette, mRemix.get(IslandSettings.SPECTRUM_COLOR));
        mPalette.drift(0.4f);
        return new LinearGradient(mBox.left, mBox.top, mBox.right, mBox.bottom,
                new int[] {shade(0f, 0.62f), shade(0.5f, 0.74f), shade(1f, 0.58f)}, null,
                Shader.TileMode.CLAMP);
    }

    private int shade(float at, float black) {
        return ColorUtils.blendARGB(mPalette.at(at), Color.BLACK, black);
    }

    @Override
    void drawInside(Canvas canvas) {
        final float d = mUi.density;
        final long now = SystemClock.uptimeMillis();
        final SampleBeat beat = mStage.getBeat();
        beat.step(now);
        mRenderer.setBarsRest(beat.getPlaying() ? 0f : 1f);
        canvas.translate(mBox.left, mBox.centerY());
        canvas.scale(mBox.width() / (SPAN * d), mBox.width() / (SPAN * d));
        mRenderer.drawBody(canvas, mPill, mRenderer.rimColor(mFace), 0, 1f,
                mRenderer.tintOf(mFace));
        mRenderer.drawWell(canvas, mPill.centerX(), 0, mLens, 0, mPill.height() / 2f, 0);
        mRenderer.drawContent(canvas, mFace, 0, mPill.left + mRenderer.getLeadInset(),
                mPill.centerX() - mLens, mPill.right - mRenderer.getTrailInset(),
                mPill.centerX() + mLens, 1f, now, 0, true, true);
        mRenderer.drawLens(canvas, mPill.centerX(), 0, mLens, 0, 0);
        if (isSelected() && beat.getBands().moving(now)) {
            drawSoon();
        }
    }
}
