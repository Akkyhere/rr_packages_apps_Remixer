/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.display;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * Static 0-fps-idle preview of the 24-hour circadian color temperature ramp (6500 K daytime
 * down to the user's chosen night floor). Only redraws when settings change.
 */
public class CircadianCurveView extends View {
    private static final float DAY_KELVIN = 6500f;
    private static final float MIN_KELVIN = 2700f;
    private static final int SAMPLES = 48;
    private static final int COOL_COLOR = 0xFF9AC5FF;
    private static final int WARM_COLOR = 0xFFFF9E44;

    private final Paint mStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mGrid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mCurve = new Path();
    private final Path mArea = new Path();
    private final float mDensity;

    private int mKelvinMin = EyeComfortSettings.DEFAULT_KELVIN_MIN;
    private boolean mActive = false;

    public CircadianCurveView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mDensity = getResources().getDisplayMetrics().density;
        mStroke.setStyle(Paint.Style.STROKE);
        mStroke.setStrokeWidth(2.5f * mDensity);
        mStroke.setStrokeCap(Paint.Cap.ROUND);
        mStroke.setStrokeJoin(Paint.Join.ROUND);
        mFill.setStyle(Paint.Style.FILL);
        mGrid.setStyle(Paint.Style.STROKE);
        mGrid.setStrokeWidth(Math.max(1f, mDensity));
        mGrid.setColor(context.getColor(
                com.android.internal.R.color.materialColorOutlineVariant));
    }

    public void setState(boolean active, int kelvinMin) {
        final int clamped = Math.max(EyeComfortSettings.MIN_KELVIN,
                Math.min(EyeComfortSettings.MAX_KELVIN, kelvinMin));
        if (mActive == active && mKelvinMin == clamped) {
            return;
        }
        mActive = active;
        mKelvinMin = clamped;
        rebuildPath(getWidth(), getHeight());
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            mStroke.setShader(new LinearGradient(0f, 0f, w, 0f,
                    new int[] {WARM_COLOR, COOL_COLOR, COOL_COLOR, WARM_COLOR},
                    new float[] {0f, 0.28f, 0.68f, 1f}, Shader.TileMode.CLAMP));
            mFill.setShader(new LinearGradient(0f, 0f, 0f, h,
                    0x38FF9E44, 0x059AC5FF, Shader.TileMode.CLAMP));
            rebuildPath(w, h);
        }
    }

    private void rebuildPath(int w, int h) {
        mCurve.rewind();
        mArea.rewind();
        if (w <= 0 || h <= 0) {
            return;
        }
        final float padY = 8f * mDensity;
        final float usableH = Math.max(1f, h - 2f * padY);
        final float floorKelvin = mActive ? mKelvinMin : DAY_KELVIN;
        for (int i = 0; i <= SAMPLES; i++) {
            final float frac = i / (float) SAMPLES;
            final float x = frac * w;
            // Raised-cosine solar ramp centered at midday (frac = 0.42 ~ 13:00).
            final float solar = (float) (0.5 + 0.5 * Math.cos((frac - 0.42) * 2.0 * Math.PI));
            final float smooth = solar * solar * (3f - 2f * solar);
            final float kelvin = floorKelvin + (DAY_KELVIN - floorKelvin) * smooth;
            final float norm = (kelvin - MIN_KELVIN) / (DAY_KELVIN - MIN_KELVIN);
            final float y = padY + usableH * (1f - Math.max(0f, Math.min(1f, norm)));
            if (i == 0) {
                mCurve.moveTo(x, y);
                mArea.moveTo(x, h);
                mArea.lineTo(x, y);
            } else {
                mCurve.lineTo(x, y);
                mArea.lineTo(x, y);
            }
        }
        mArea.lineTo(w, h);
        mArea.close();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final int w = getWidth();
        final int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        final float midY = h * 0.5f;
        canvas.drawLine(0f, midY, w, midY, mGrid);
        mFill.setAlpha(mActive ? 255 : 90);
        mStroke.setAlpha(mActive ? 255 : 115);
        canvas.drawPath(mArea, mFill);
        canvas.drawPath(mCurve, mStroke);
    }
}
