/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.statusbar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import com.resurrection.settings.island.IslandUi;

final class DualRowThumbView extends View {
    static final int LEFT = 0;
    static final int RIGHT = 1;
    static final int BOTH = 2;

    private static final float INSET = 3;
    private static final float SPAN = 160;
    private static final float END_SPAN = 110;
    private static final float GAP = 4;

    private final DualRowPainter mPainter;
    private final float mDensity;
    private final int mEnds;
    private final Paint mRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRingBox = new RectF();
    private DualRowPainter.Frame mFrame;

    DualRowThumbView(Context context, IslandUi ui, DualRowPainter painter, int ends) {
        super(context);
        mPainter = painter;
        mDensity = ui.density;
        mEnds = ends;
        mRing.setStyle(Paint.Style.STROKE);
        mRing.setStrokeWidth(2.5f * ui.density);
        mRing.setColor(ui.accent);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void set(DualRowBar bar, DualRowLook look) {
        mFrame = mPainter.frame(bar, look, DualRowPainter.THUMB, false, false);
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        final float d = mDensity;
        mRingBox.set(INSET * d, INSET * d, w - INSET * d, h - INSET * d);
        mRingBox.inset(-1.25f * d, -1.25f * d);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mFrame == null) {
            return;
        }
        final DualRowBar bar = mFrame.bar;
        final float w = getWidth() / mDensity - 2 * INSET;
        final float h = getHeight() / mDensity - 2 * INSET;
        if (mEnds == BOTH) {
            final float half = (w - GAP) / 2;
            final float scale = Math.min(half / END_SPAN, h / bar.height);
            mPainter.draw(canvas, mFrame, INSET, INSET, half, h, scale, 0, 12, mDensity);
            mPainter.draw(canvas, mFrame, INSET + half + GAP, INSET, half, h, scale,
                    bar.width - half / scale, 12, mDensity);
        } else {
            final float scale = Math.min(w / SPAN, h / bar.height);
            mPainter.draw(canvas, mFrame, INSET, INSET, w, h, scale,
                    mEnds == RIGHT ? bar.width - w / scale : 0, 16, mDensity);
        }
        if (isSelected()) {
            canvas.drawRoundRect(mRingBox, 17.25f * mDensity, 17.25f * mDensity, mRing);
        }
    }
}
