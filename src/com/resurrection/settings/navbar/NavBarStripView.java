/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.resurrection.settings.navbar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

public class NavBarStripView extends View {
    private static final float SCALE = 17f / 24f;

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float mRadius;
    private Drawable[] mIcons = new Drawable[0];

    public NavBarStripView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mRadius = 11 * getResources().getDisplayMetrics().density;
        mPaint.setColor(0xFF120C0E);
    }

    void setIcons(Drawable[] icons, int color) {
        mIcons = icons;
        for (Drawable icon : icons) {
            if (icon != null) {
                icon.setTint(color);
            }
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), mRadius, mRadius, mPaint);
        float step = getWidth() / (mIcons.length + 1f);
        for (int i = 0; i < mIcons.length; i++) {
            if (mIcons[i] != null) {
                NavBarStageView.drawIcon(canvas, mIcons[i], step * (i + 1), getHeight() / 2f,
                        SCALE, 0);
            }
        }
    }
}
