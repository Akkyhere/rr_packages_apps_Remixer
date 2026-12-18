/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;

import com.android.systemui.rr.island.render.SpectrumPalette;

import java.util.Arrays;

/** A disc in one of the spectrum's colours, ringed while it's the one chosen. */
final class IslandColorView extends View {
    private static final float PHASE = 0.3f;
    private static final double SLANT = Math.toRadians(25);

    private final IslandUi mUi;
    private final Paint mDisc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int[] mColors = new int[0];

    IslandColorView(Context context, IslandUi ui) {
        super(context);
        mUi = ui;
        mRing.setStyle(Paint.Style.STROKE);
        mRing.setStrokeWidth(2.5f * ui.density);
        mRing.setColor(ui.accent);
        final GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);
        final RippleDrawable ripple = new RippleDrawable(ColorStateList.valueOf(ui.ripple), null,
                mask);
        final int size = Math.round(40 * ui.density);
        ripple.setLayerSize(0, size, size);
        ripple.setLayerGravity(0, Gravity.CENTER);
        setBackground(ripple);
        setAccessibilityDelegate(IslandUi.RADIO);
    }

    void setColors(SpectrumPalette palette, boolean wheel) {
        palette.drift(PHASE);
        final int[] colors = new int[wheel ? 7 : 3];
        for (int i = 0; i < colors.length; i++) {
            colors[i] = palette.at(i / (colors.length - 1f) * (wheel ? 0.9f : 1f));
        }
        if (!Arrays.equals(colors, mColors)) {
            mColors = colors;
            shade();
        }
    }

    private float radius() {
        return Math.min(14.5f * mUi.density, getWidth() * 14.5f / 39f);
    }

    private void shade() {
        if (getWidth() == 0 || mColors.length == 0) {
            return;
        }
        final float x = (float) Math.cos(SLANT);
        final float y = (float) Math.sin(SLANT);
        final float reach = radius() * (x + y);
        final float cx = getWidth() / 2f;
        final float cy = getHeight() / 2f;
        mDisc.setShader(new LinearGradient(cx - x * reach, cy - y * reach, cx + x * reach,
                cy + y * reach, mColors, null, Shader.TileMode.CLAMP));
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        shade();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float cx = getWidth() / 2f;
        final float cy = getHeight() / 2f;
        canvas.drawCircle(cx, cy, radius(), mDisc);
        if (isSelected()) {
            canvas.drawCircle(cx, cy, radius() + 4.25f * mUi.density, mRing);
        }
    }
}
