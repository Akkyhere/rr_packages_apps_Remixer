/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;

import androidx.core.graphics.ColorUtils;

import com.android.systemui.rr.island.render.IslandDismiss;
import com.android.systemui.rr.island.render.IslandPreviewView;
import com.android.systemui.rr.island.render.IslandRenderer;

/** A glass card part of the way out, in one of {@link IslandDismiss}'s styles; a pick sends it. */
final class IslandDismissView extends IslandTileView {
    /** Where each style waits, of its whole run. */
    private static final float[] REST = {0.3f, 0.5f, 0.72f, 0.4f, 0.42f, 0.74f};
    private static final float SLOW = 1.9f;
    private static final float BEFORE_MS = 120;
    private static final float AFTER_MS = 260;

    // The tile is this wide; the card and the camera are in the same units.
    private static final float SPAN = 415;
    private static final float WIDTH = 351;
    private static final float HEIGHT = 176;
    private static final float CORNER = 34;
    private static final RectF CARD = new RectF(32, 14, 32 + WIDTH, 14 + HEIGHT);
    private static final RectF LENS = new RectF(192.5f, 19, 222.5f, 49);

    private final IslandPreviewView mStage;
    private final IslandRenderer mRenderer;
    private final IslandDismiss mExit = new IslandDismiss(1f);
    private final int mStyle;
    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPlace = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mCard = new RectF();
    private final RectF mLens = new RectF();
    private final Path mOutline = new Path();
    private final int mBody;
    private final int mEdge;
    private long mSentAt;

    IslandDismissView(Context context, IslandUi ui, IslandPreviewView stage,
            IslandRenderer renderer, int style) {
        super(context, ui);
        mStage = stage;
        mRenderer = renderer;
        mStyle = style;
        mBody = ColorUtils.blendARGB(ui.hsl(0.22f, 0.186f), ui.accent, 0.1f);
        mEdge = ColorUtils.blendARGB(ui.accent, Color.WHITE, 0.25f);
        mLine.setStyle(Paint.Style.STROKE);
        mLine.setStrokeWidth(5);
        mPlace.setStyle(Paint.Style.STROKE);
        mPlace.setStrokeWidth(3);
        mPlace.setColor(0x33FFFFFF);
        mPlace.setPathEffect(new DashPathEffect(new float[] {11, 9}, 0));
    }

    /** Runs it once, slowed down. */
    void send() {
        if (mSentAt == 0) {
            mSentAt = SystemClock.uptimeMillis();
            invalidate();
        }
    }

    @Override
    void drawInside(Canvas canvas) {
        mExit.drag(mStyle, 0, WIDTH, 0, false);
        mExit.send(mStyle, 1, 96);
        final float length = mExit.getDuration();
        float t = length * REST[mStyle];
        if (mSentAt != 0) {
            t = (SystemClock.uptimeMillis() - mSentAt) / SLOW - BEFORE_MS;
            if (t > length + AFTER_MS) {
                mSentAt = 0;
                t = length * REST[mStyle];
            } else {
                postInvalidateOnAnimation();
            }
        }
        canvas.translate(mBox.left, mBox.top);
        canvas.scale(mBox.width() / SPAN, mBox.width() / SPAN);
        canvas.drawRoundRect(CARD.left + 2, CARD.top + 2, CARD.right - 2, CARD.bottom - 2,
                CORNER, CORNER, mPlace);
        if (t <= length) {
            drawCard(canvas, Math.max(0, t), length);
        }
        mRenderer.drawLens(canvas, LENS.centerX(), LENS.centerY(), LENS.width() / 2);
    }

    private void drawCard(Canvas canvas, float t, float length) {
        mExit.step(t);
        float dx = mExit.getDx();
        float turn = mExit.getTurn();
        float alpha = mExit.getAlpha();
        float corner = CORNER;
        mCard.set(CARD);
        if (mStyle == IslandDismiss.THROW) {
            final float k = t / length;
            dx = (WIDTH + 36) * (1 - (float) Math.pow(1 - k, 2.2));
            turn = 1.8f * k;
            alpha = 1 - 0.85f * k;
        } else {
            mLens.set(LENS);
            mLens.offset(-dx, -mExit.getDy());
            corner = mExit.outline(mCard, CORNER, mLens);
        }
        final int count = canvas.saveLayerAlpha(null, Math.round(255 * alpha));
        canvas.translate(dx, mExit.getDy());
        mFill.setColor(mBody);
        canvas.drawRoundRect(mCard, corner, corner, mFill);
        mLine.setColor(mEdge);
        mCard.inset(2.5f, 2.5f);
        canvas.drawRoundRect(mCard, corner - 2.5f, corner - 2.5f, mLine);
        mCard.inset(-2.5f, -2.5f);
        mOutline.rewind();
        mOutline.addRoundRect(mCard, corner, corner, Path.Direction.CW);
        canvas.clipPath(mOutline);
        if (mExit.getInner() > 0) {
            canvas.saveLayerAlpha(mCard, Math.round(255 * mExit.getInner()));
            canvas.save();
            final boolean gulped = mStyle == IslandDismiss.CAMERA;
            final float fit = mCard.width() / WIDTH;
            final float pivot = gulped || mStyle == IslandDismiss.THROW ? 0 : HEIGHT / 2;
            canvas.translate(mCard.centerX(), gulped ? mCard.top
                    : mCard.top + pivot * mCard.height() / HEIGHT);
            canvas.rotate(turn);
            canvas.scale(fit, gulped ? fit : mCard.height() / HEIGHT);
            canvas.translate(-WIDTH / 2, -pivot);
            drawSong(canvas);
            canvas.restore();
            if (mExit.getGone() > 0 && canvas.isHardwareAccelerated()) {
                mExit.burn(canvas, mCard);
            }
        }
        if (mExit.getFlip() != 0) {
            canvas.drawColor(ColorUtils.setAlphaComponent(Color.BLACK, (int) Math.round(
                    127 * Math.sin(Math.toRadians(Math.abs(mExit.getFlip()))))));
        }
        canvas.restoreToCount(count);
    }

    private void drawSong(Canvas canvas) {
        mRenderer.drawRound(canvas, mStage.getCover(), 62, 92, 72, 18, 1f);
        bar(canvas, 116, 70, 150, 17, 8, 0xE0FFFFFF);
        bar(canvas, 116, 100, 96, 13, 6, 0x6BFFFFFF);
        bar(canvas, 26, 145, 299, 9, 4, 0x38FFFFFF);
        bar(canvas, 26, 145, 120, 9, 4, mEdge);
    }

    private void bar(Canvas canvas, float x, float y, float w, float h, float r, int color) {
        mFill.setColor(color);
        canvas.drawRoundRect(x, y, x + w, y + h, r, r, mFill);
    }
}
