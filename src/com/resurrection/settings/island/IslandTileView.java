/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** A deck's tile: a drawing on the accent's dark gradient, ringed while it's the one chosen. */
abstract class IslandTileView extends View {
    private static final long FRAME_MS = 33;

    final IslandUi mUi;
    final RectF mBox = new RectF();
    private final Paint mTile = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRingBox = new RectF();
    private final Path mShape = new Path();
    private final Runnable mRedraw = this::invalidate;

    IslandTileView(Context context, IslandUi ui) {
        super(context);
        mUi = ui;
        mRing.setStyle(Paint.Style.STROKE);
        mRing.setStrokeWidth(2.5f * ui.density);
        mRing.setColor(ui.accent);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Draws over the tile, inside {@link #mBox}. */
    abstract void drawInside(Canvas canvas);

    Shader background() {
        return new LinearGradient(0, mBox.top, 0, mBox.bottom, mUi.hsl(0.7f, 0.17f),
                mUi.hsl(0.35f, 0.08f), Shader.TileMode.CLAMP);
    }

    /** Takes over the song on the stage. */
    void refresh() {
        mTile.setShader(background());
        invalidate();
    }

    /** Draws once more, in the same frame as the other tiles; 30 times a second at most. */
    final void drawSoon() {
        removeCallbacks(mRedraw);
        postDelayed(mRedraw, FRAME_MS - SystemClock.uptimeMillis() % FRAME_MS);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        final float d = mUi.density;
        mBox.set(3 * d, 3 * d, w - 3 * d, h - 3 * d);
        mRingBox.set(mBox);
        mRingBox.inset(-1.25f * d, -1.25f * d);
        mShape.rewind();
        mShape.addRoundRect(mBox, 16 * d, 16 * d, Path.Direction.CW);
        mTile.setShader(background());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float d = mUi.density;
        canvas.drawRoundRect(mBox, 16 * d, 16 * d, mTile);
        canvas.save();
        canvas.clipPath(mShape);
        drawInside(canvas);
        canvas.restore();
        if (isSelected()) {
            canvas.drawRoundRect(mRingBox, 17.25f * d, 17.25f * d, mRing);
        }
    }
}
