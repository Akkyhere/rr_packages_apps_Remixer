/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.statusbar;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;

import com.android.settings.R;

public class DualRowStageView extends View {
    static final int HOME = 0;
    static final int CLOSE = 1;
    static final int LOCK = 2;
    static final int SIDEWAYS = 3;

    private static final float GAP = 8;
    private static final float CLOSE_SPAN = 96;
    private static final float FLOOR = 30;
    private static final float RADIUS = 14;

    private final DualRowPainter mPainter;
    private final float mDensity;
    private final String[] mViews;
    private DualRowBar mPortrait;
    private DualRowBar mLandscape;
    private DualRowLook mLook;
    private DualRowPainter.Frame mHome;
    private DualRowPainter.Frame mLock;
    private DualRowPainter.Frame mSideways;
    private Runnable mOnState;
    private int mView = HOME;
    private int mScene = DualRowPainter.BUSY;
    private String mState = "";
    private boolean mActive;
    private float mScale;
    private float mHalf;
    private float mClose;
    private float mHeight;

    public DualRowStageView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mDensity = getResources().getDisplayMetrics().density;
        mPainter = new DualRowPainter(context);
        mViews = getResources().getStringArray(R.array.dual_row_views);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    void setOnState(Runnable onState) {
        mOnState = onState;
    }

    void setView(int view) {
        mView = view;
        describe();
        invalidate();
    }

    void setScene(int scene) {
        mScene = scene;
        rebuild();
    }

    void update(DualRowBar portrait, DualRowBar landscape, DualRowLook look) {
        mPainter.refresh();
        mPortrait = portrait;
        mLandscape = landscape;
        mLook = look;
        rebuild();
        requestLayout();
    }

    String state() {
        return mState;
    }

    boolean active() {
        return mActive;
    }

    private void rebuild() {
        if (mPortrait == null) {
            return;
        }
        mHome = mPainter.frame(mPortrait, mLook, mScene, false, false);
        mLock = mPainter.frame(mPortrait, mLook, mScene, true, false);
        mSideways = mPainter.frame(mLandscape, mLook, mScene, false, true);
        describe();
        invalidate();
    }

    private void describe() {
        if (mHome == null) {
            return;
        }
        final DualRowPainter.Frame frame = mView == LOCK ? mLock
                : mView == SIDEWAYS ? mSideways : mHome;
        mActive = frame.start || frame.end;
        mState = getContext().getString(mView == CLOSE ? (!mActive ? R.string.dual_row_one
                : mLook.corners ? R.string.dual_row_clears : R.string.dual_row_lined_up)
                : frame.start && frame.end ? R.string.dual_row_both
                : frame.start ? R.string.dual_row_left
                : frame.end ? R.string.dual_row_right : R.string.dual_row_one);
        setContentDescription(mViews[mView] + ", " + mState);
        if (mOnState != null) {
            mOnState.run();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        mHeight = 0;
        if (mPortrait != null) {
            final float inner = width / mDensity;
            mScale = inner / mPortrait.width;
            mHalf = (inner - GAP) / 2;
            mClose = mHalf / CLOSE_SPAN;
            mHeight = Math.max(mPortrait.height * mScale + FLOOR, Math.max(
                    mPortrait.height * mClose + GAP, mLandscape.height * mScale + FLOOR));
        }
        setMeasuredDimension(width, Math.round(mHeight * mDensity));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mHome == null) {
            return;
        }
        final float inner = getWidth() / mDensity;
        final float second = mHalf + GAP;
        switch (mView) {
            case CLOSE -> {
                mPainter.draw(canvas, mHome, 0, 0, mHalf, mHeight, mClose, 0, RADIUS, mDensity);
                mPainter.draw(canvas, mHome, second, 0, mHalf, mHeight, mClose,
                        mPortrait.width - mHalf / mClose, RADIUS, mDensity);
            }
            case LOCK -> mPainter.draw(canvas, mLock, 0, 0, inner, mHeight, mScale, 0, RADIUS,
                    mDensity);
            case SIDEWAYS -> {
                mPainter.draw(canvas, mSideways, 0, 0, mHalf, mHeight, mScale, 0, RADIUS,
                        mDensity);
                mPainter.draw(canvas, mSideways, second, 0, mHalf, mHeight, mScale,
                        mLandscape.width - mHalf / mScale, RADIUS, mDensity);
            }
            default -> mPainter.draw(canvas, mHome, 0, 0, inner, mHeight, mScale, 0, RADIUS,
                    mDensity);
        }
    }
}
