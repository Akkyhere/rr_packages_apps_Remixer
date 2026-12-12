/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import com.android.systemui.rr.island.render.IslandRenderer;

final class IslandRingStyleView extends View {
    private final IslandUi mUi;
    private final IslandRenderer mRenderer;
    private final Paint mTile = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mTileBox = new RectF();
    private final RectF mRingBox = new RectF();
    private int mLevel;
    private boolean mPlugged;
    private int mWidth;
    private int mGap;

    IslandRingStyleView(Context context, IslandUi ui, int style, int accent) {
        super(context);
        mUi = ui;
        mRenderer = new IslandRenderer(context);
        mRenderer.setBatteryStyle(style);
        mRenderer.setAccent(accent);
        mRing.setStyle(Paint.Style.STROKE);
        mRing.setStrokeWidth(2.5f * ui.density);
        mRing.setColor(ui.accent);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setRing(int level, boolean plugged, int width, int gap) {
        if (level == mLevel && plugged == mPlugged && width == mWidth && gap == mGap) {
            return;
        }
        mLevel = level;
        mPlugged = plugged;
        mWidth = width;
        mGap = gap;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        final float d = mUi.density;
        mTileBox.set(3 * d, 3 * d, w - 3 * d, h - 3 * d);
        mRingBox.set(mTileBox);
        mRingBox.inset(-1.25f * d, -1.25f * d);
        mTile.setShader(new LinearGradient(0, mTileBox.top, 0, mTileBox.bottom,
                mUi.hsl(0.7f, 0.17f), mUi.hsl(0.35f, 0.08f), Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float d = mUi.density;
        canvas.drawRoundRect(mTileBox, 16 * d, 16 * d, mTile);
        final float cx = mTileBox.centerX();
        final float cy = mTileBox.centerY();
        final float lens = 9 * d;
        final float width = mWidth * d;
        mRenderer.drawLens(canvas, cx, cy, lens);
        mRenderer.drawBatteryRing(canvas, cx, cy, lens + mGap * d + width / 2f, 0f, 0f, width,
                mRenderer.batteryColor(mLevel, mPlugged), mLevel / 100f, 1f,
                mPlugged ? 2f * width : 0f);
        if (isSelected()) {
            canvas.drawRoundRect(mRingBox, 17.25f * d, 17.25f * d, mRing);
        }
    }
}
