/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import com.android.settings.R;
import com.android.systemui.rr.island.render.IslandSpring;

import java.util.Locale;

/** How an opening card moves with the chosen feel, over RR's own spring. */
public class IslandCurveView extends View {
    private static final int SPAN_MS = 620;
    private static final int STEP_MS = 5;

    private final IslandUi mUi;
    private final String mOwnName;
    private final String mStart = String.format(Locale.getDefault(), "%d", 0);
    private final String mSpan;
    private final Paint mMark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mOwn = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mChosen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mName = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mQuiet = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();
    private int mFeel;
    private String mFeelName = "";

    public IslandCurveView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mUi = new IslandUi(context);
        mOwnName = context.getResources().getStringArray(R.array.island_feel_entries)[0];
        mSpan = context.getString(R.string.island_feel_span,
                String.format(Locale.getDefault(), "%.2f", SPAN_MS / 1000f));
        final float d = mUi.density;
        mMark.setStyle(Paint.Style.STROKE);
        mMark.setStrokeWidth(d);
        mMark.setColor(mUi.outline);
        mMark.setPathEffect(new DashPathEffect(new float[] {3 * d, 5 * d}, 0));
        mOwn.setStyle(Paint.Style.STROKE);
        mOwn.setStrokeWidth(2 * d);
        mOwn.setColor(mUi.muted);
        mChosen.setStyle(Paint.Style.STROKE);
        mChosen.setStrokeWidth(3 * d);
        mChosen.setStrokeCap(Paint.Cap.ROUND);
        mChosen.setColor(getResources().getConfiguration().isNightModeActive()
                ? mUi.hsl(1f, 0.78f) : mUi.accent);
        final float size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12.5f,
                getResources().getDisplayMetrics());
        mName.setTextSize(size);
        mName.setTypeface(Typeface.create(Typeface.DEFAULT, 600, false));
        mName.setColor(mUi.text);
        mQuiet.setTextSize(size);
        mQuiet.setTypeface(Typeface.create(Typeface.DEFAULT, 500, false));
        mQuiet.setColor(mUi.muted);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setFeel(int feel, CharSequence name) {
        mFeel = feel;
        mFeelName = name.toString();
        invalidate();
    }

    private float y(float value) {
        return (96 - 68 * value) * mUi.density;
    }

    private void trace(Canvas canvas, int feel, float left, float right, Paint paint) {
        final IslandSpring spring = new IslandSpring(300f, 0.86f, 0.0001f);
        spring.animateTo(1f, 0, feel);
        mPath.rewind();
        mPath.moveTo(left, y(0));
        for (int t = STEP_MS; t <= SPAN_MS; t += STEP_MS) {
            spring.update(t);
            mPath.lineTo(left + (right - left) * t / SPAN_MS, y(spring.getValue()));
        }
        canvas.drawPath(mPath, paint);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float d = mUi.density;
        final float names = Math.max(mName.measureText(mFeelName), mQuiet.measureText(mOwnName));
        final float left = 2 * d;
        final float right = getWidth() - Math.max(92 * d, names + 11 * d);
        canvas.drawLine(left, y(1), right, y(1), mMark);
        if (mFeel != 0) {
            trace(canvas, 0, left, right, mOwn);
            canvas.drawText(mOwnName, right + 9 * d, y(1) + 19 * d, mQuiet);
        }
        trace(canvas, mFeel, left, right, mChosen);
        canvas.drawText(mFeelName, right + 9 * d, y(1) + d, mName);
        canvas.drawText(mStart, left, 111 * d, mQuiet);
        canvas.drawText(mSpan, right - mQuiet.measureText(mSpan), 111 * d, mQuiet);
    }
}
