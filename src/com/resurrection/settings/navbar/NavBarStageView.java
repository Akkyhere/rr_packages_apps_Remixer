/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.resurrection.settings.navbar;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.format.DateFormat;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.PathParser;

import com.android.settings.R;

import java.util.Date;
import java.util.Locale;

public class NavBarStageView extends View {
    static final int MONO = 0xFFF0DEE0;
    static final int TINT_HOME = 1;
    static final int TINT_ALL = 2;

    private static final int BACK = 0;
    private static final int HOME = 1;
    private static final float SCALE = 0.75f;
    private static final int[] BAR_DP = {32, 38, 44};
    private static final float[][] SPOTS = {{0.22f, 0.5f, 0.78f}, {0.36f, 0.5f, 0.64f},
            {0.14f, 0.3f, 0.46f}, {0.54f, 0.7f, 0.86f}};
    private static final float[][] TYPING_SPOTS = {{0.27f, 0.5f, 0.73f}, {0.39f, 0.5f, 0.61f},
            {0.21f, 0.34f, 0.47f}, {0.53f, 0.66f, 0.79f}};
    private static final String[][] KEYS = {
            {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
            {"", "z", "x", "c", "v", "b", "n", "m", ""},
            {"?123", ",", " ", ".", ""}};
    private static final String SEARCH = "M15.5 14h-.8l-.3-.3A6.5 6.5 0 1 0 14 15.5l.3.3v.8l5 5 "
            + "1.5-1.5-5-5zm-6 0a4.5 4.5 0 1 1 0-9 4.5 4.5 0 0 1 0 9z";
    private static final String[] DOCK = {
            "M6.6 10.8c1.4 2.8 3.8 5.1 6.6 6.6l2.2-2.2c.3-.3.7-.4 1-.2 1.1.4 2.3.6 3.6.6.6 0 1 "
                    + ".4 1 1V20c0 .6-.4 1-1 1C10.6 21 3 13.4 3 4c0-.6.4-1 1-1h3.5c.6 0 1 .4 1 1 "
                    + "0 1.3.2 2.5.6 3.6.1.3 0 .7-.2 1l-2.3 2.2z",
            "M20 2H4c-1.1 0-2 .9-2 2v18l4-4h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2z",
            "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20zm6.9 6h-2.9c-.3-1.3-.8-2.5-1.4-3.6 1.8.6 3.4 "
                    + "1.9 4.3 3.6zM12 4c.8 1.2 1.5 2.5 1.9 4h-3.8c.4-1.4 1.1-2.8 1.9-4zM4.3 14a8 8 "
                    + "0 0 1 0-4h3.4c-.1.7-.1 1.3-.1 2s.1 1.3.1 2H4.3zm.8 2h3c.3 1.3.8 2.5 1.4 3.6"
                    + "-1.8-.6-3.4-1.9-4.4-3.6zm3-8h-3c1-1.7 2.5-3 4.4-3.6-.6 1.1-1.1 2.3-1.4 3.6z"
                    + "M12 20c-.8-1.2-1.5-2.5-1.9-4h3.8c-.4 1.4-1.1 2.8-1.9 4zm2.3-6H9.7c-.1-.7-.2"
                    + "-1.3-.2-2s.1-1.3.2-2h4.7c.1.7.2 1.3.2 2s-.1 1.3-.3 2zm.3 5.6c.6-1.1 1.1-2.3 "
                    + "1.4-3.6h3c-1 1.7-2.5 3-4.4 3.6zm1.8-5.6c.1-.7.1-1.3.1-2s-.1-1.3-.1-2h3.4a8 "
                    + "8 0 0 1 0 4h-3.4z",
            "M12 15.2a3.2 3.2 0 1 0 0-6.4 3.2 3.2 0 0 0 0 6.4zM9 2 7.2 4H4c-1.1 0-2 .9-2 2v12c0 "
                    + "1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2h-3.2L15 2H9z"};
    private static final String CHEVRON_START =
            "M15.41 16.59L10.83 12l4.58-4.59L14 6l-6 6 6 6 1.41-1.41z";
    private static final String CHEVRON_END =
            "M8.59 16.59L13.17 12 8.59 7.41 10 6l6 6-6 6-1.41-1.41z";
    private static final long RIPPLE_MS = 2800;
    private static final long CARET_MS = 1100;

    private final float mDp;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFade = new Paint();
    private final Path mFrame = new Path();
    private final Path mScreen = new Path();
    private final Path mBubble = new Path();
    private final RectF mRect = new RectF();
    private final Path mSearch = PathParser.createPathFromPathData(SEARCH);
    private final Path[] mDock = new Path[DOCK.length];
    private final Path mChevronStart = PathParser.createPathFromPathData(CHEVRON_START);
    private final Path mChevronEnd = PathParser.createPathFromPathData(CHEVRON_END);
    private final Typeface mLight = Typeface.create("sans-serif-light", Typeface.NORMAL);
    private final Typeface mMedium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final String mSearchLabel;
    private final String mReply;
    private final String mDraft;
    private final int mAccent;
    private Shader mWallpaper;
    private Drawable[] mIcons = new Drawable[3];
    private Drawable mArrowStart;
    private Drawable mArrowEnd;
    private int mHighlight;
    private boolean mSwap;
    private boolean mTyping;
    private int mLayout;
    private int mHeight = 1;
    private int mTint;
    private String mTime = "";
    private String mDate = "";

    public NavBarStageView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mDp = getResources().getDisplayMetrics().density;
        for (int i = 0; i < DOCK.length; i++) {
            mDock[i] = PathParser.createPathFromPathData(DOCK[i]);
        }
        mFade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        mSearchLabel = context.getString(R.string.navbar_style_mock_search);
        mReply = context.getString(R.string.navbar_style_mock_reply);
        mDraft = context.getString(R.string.navbar_style_mock_draft);
        mAccent = context.getColor(android.R.color.system_accent1_200);
        mHighlight = mAccent;
    }

    void setIcons(Drawable[] icons) {
        mIcons = icons;
        invalidate();
    }

    void setArrows(Drawable start, Drawable end) {
        mArrowStart = start;
        mArrowEnd = end;
    }

    void setHighlight(int color) {
        mHighlight = color;
    }

    void set(boolean swap, boolean typing, int layout, int height, int tint) {
        mSwap = swap;
        mTyping = typing;
        mLayout = layout;
        mHeight = height;
        mTint = tint;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Date now = new Date();
        mTime = DateFormat.format(DateFormat.is24HourFormat(getContext()) ? "H:mm" : "h:mm", now)
                .toString();
        mDate = DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(),
                "EEEMMMd"), now).toString();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        float left = 24 * mDp;
        float right = w - 24 * mDp;
        float top = 56 * mDp;
        float bottom = h - 18 * mDp;
        float border = 5 * mDp;
        mFrame.rewind();
        bottomRounded(mFrame, left, top, right, bottom, 38 * mDp);
        mScreen.rewind();
        bottomRounded(mScreen, left + border, top, right - border, bottom - border, 33 * mDp);
        float lean = (bottom - top) * 0.088f;
        mWallpaper = new LinearGradient(w / 2f - lean, top, w / 2f + lean, bottom,
                new int[] {0xFF4A3A44, 0xFF241A22, 0xFF0D0A0E}, new float[] {0f, 0.45f, 1f},
                Shader.TileMode.CLAMP);
        mFade.setShader(new LinearGradient(0, top, 0, top + (bottom - top) * 0.24f, 0,
                0xFF000000, Shader.TileMode.CLAMP));
    }

    private static void bottomRounded(Path path, float l, float t, float r, float b, float radius) {
        path.addRoundRect(l, t, r, b, new float[] {0, 0, 0, 0, radius, radius, radius, radius},
                Path.Direction.CW);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mWallpaper == null) {
            return;
        }
        boolean moving = ValueAnimator.areAnimatorsEnabled() && isShown();
        long now = moving ? getDrawingTime() : 0;
        float w = getWidth();
        float h = getHeight();
        float border = 5 * mDp;
        float top = 56 * mDp;
        float left = 24 * mDp + border;
        float right = w - 24 * mDp - border;
        float bottom = h - 18 * mDp - border;
        int layer = canvas.saveLayer(0, top, w, h, null);
        mPaint.setColor(0xFF0B0809);
        canvas.drawPath(mFrame, mPaint);
        canvas.save();
        canvas.clipPath(mScreen);
        mPaint.setShader(mWallpaper);
        canvas.drawRect(left, top, right, bottom, mPaint);
        mPaint.setShader(null);
        float bar = bottom - BAR_DP[mHeight] * mDp;
        if (mTyping) {
            drawTyping(canvas, left, top, right, bar, now);
        } else {
            drawHome(canvas, left, right, bar);
        }
        drawBar(canvas, left, bar, right, bottom, now);
        canvas.restore();
        canvas.drawRect(0, top, w, h, mFade);
        canvas.restoreToCount(layer);
        if (moving) {
            postInvalidateOnAnimation();
        }
    }

    private void drawHome(Canvas canvas, float left, float right, float bottom) {
        float start = left + 18 * mDp;
        float end = right - 18 * mDp;
        float y = bottom - 12 * mDp;
        mPaint.setColor(0x21FFFFFF);
        mRect.set(start, y - 38 * mDp, end, y);
        canvas.drawRoundRect(mRect, 19 * mDp, 19 * mDp, mPaint);
        float mid = y - 19 * mDp;
        glyph(canvas, mSearch, start + 23 * mDp, mid, 18 * mDp, 0xC7FFFFFF);
        text(canvas, mSearchLabel, start + 42 * mDp, mid, 13, Typeface.DEFAULT, 0xC7FFFFFF,
                Paint.Align.LEFT);
        y -= 52 * mDp;
        float step = (end - start - 46 * mDp) / (mDock.length - 1);
        for (int i = 0; i < mDock.length; i++) {
            float cx = start + 23 * mDp + i * step;
            mPaint.setColor(0x24FFFFFF);
            canvas.drawCircle(cx, y - 23 * mDp, 23 * mDp, mPaint);
            glyph(canvas, mDock[i], cx, y - 23 * mDp, 22 * mDp, 0xD9FFFFFF);
        }
        y -= 60 * mDp;
        line(canvas, mDate, start, y - 4 * mDp, 12, Typeface.DEFAULT, 0xBFFFFFFF, 0);
        line(canvas, mTime, start, y - 26 * mDp, 46, mLight, 0xEBFFFFFF, -0.02f);
    }

    private void drawTyping(Canvas canvas, float left, float top, float right, float bottom,
            long now) {
        mPaint.setColor(0xFF191113);
        canvas.drawRect(left, top, right, bottom, mPaint);
        float key = 25 * mDp;
        float keyGap = 4 * mDp;
        float board = bottom - (10 + KEYS.length * 25 + (KEYS.length - 1) * 5) * mDp;
        mPaint.setColor(0xFF221A1C);
        canvas.drawRect(left, board, right, bottom, mPaint);
        float y = board + 6 * mDp;
        for (int row = 0; row < KEYS.length; row++) {
            String[] keys = KEYS[row];
            float pad = (row == 1 ? 18 : 4) * mDp;
            float flex = 0;
            for (int k = 0; k < keys.length; k++) {
                flex += weight(row, k, keys);
            }
            float unit = (right - left - 2 * pad - (keys.length - 1) * keyGap) / flex;
            float x = left + pad;
            for (int k = 0; k < keys.length; k++) {
                float width = unit * weight(row, k, keys);
                boolean wide = row >= 2 && (k == 0 || k == keys.length - 1);
                boolean enter = row == KEYS.length - 1 && k == keys.length - 1;
                mPaint.setColor(enter ? mHighlight : wide ? 0xFF4A3D41 : 0xFF3A3033);
                mRect.set(x, y, x + width, y + key);
                canvas.drawRoundRect(mRect, 6 * mDp, 6 * mDp, mPaint);
                if (!keys[k].trim().isEmpty()) {
                    text(canvas, keys[k], x + width / 2, y + key / 2, 11, Typeface.DEFAULT, MONO,
                            Paint.Align.CENTER);
                }
                x += width + keyGap;
            }
            y += key + 5 * mDp;
        }
        float field = board - 8 * mDp;
        float mid = field - 17 * mDp;
        mRect.set(left + 10 * mDp, field - 34 * mDp, right - 10 * mDp, field);
        mPaint.setColor(0xFF2A2224);
        canvas.drawRoundRect(mRect, 17 * mDp, 17 * mDp, mPaint);
        float textStart = mRect.left + 14 * mDp;
        text(canvas, mDraft, textStart, mid, 12, Typeface.DEFAULT, MONO, Paint.Align.LEFT);
        if (now == 0 || now % CARET_MS < CARET_MS / 2) {
            float caret = textStart + mText.measureText(mDraft) + 2 * mDp;
            mPaint.setColor(mHighlight);
            mRect.set(caret, mid - 7.5f * mDp, caret + 2 * mDp, mid + 7.5f * mDp);
            canvas.drawRoundRect(mRect, mDp, mDp, mPaint);
        }
        mText.setTypeface(mMedium);
        mText.setTextSize(12 * mDp);
        float bubbleBottom = field - 42 * mDp;
        float bubbleRight = right - 12 * mDp;
        float bubbleLeft = bubbleRight - mText.measureText(mReply) - 24 * mDp;
        float r = 16 * mDp;
        float tail = 4 * mDp;
        mBubble.rewind();
        mBubble.addRoundRect(bubbleLeft, bubbleBottom - 30 * mDp, bubbleRight, bubbleBottom,
                new float[] {r, r, r, r, tail, tail, r, r}, Path.Direction.CW);
        mPaint.setColor(mHighlight);
        canvas.drawPath(mBubble, mPaint);
        text(canvas, mReply, bubbleLeft + 12 * mDp, bubbleBottom - 15 * mDp, 12, mMedium,
                0xFF2B0710, Paint.Align.LEFT);
    }

    private static float weight(int row, int k, String[] keys) {
        if (" ".equals(keys[k])) {
            return 5;
        }
        return row >= 2 && (k == 0 || k == keys.length - 1) ? 1.5f : 1;
    }

    private void drawBar(Canvas canvas, float left, float top, float right, float bottom,
            long now) {
        if (mTyping) {
            mPaint.setColor(0xFF221A1C);
            canvas.drawRect(left, top, right, bottom, mPaint);
        }
        float width = right - left;
        float cy = (top + bottom) / 2;
        float[] spots = (mTyping ? TYPING_SPOTS : SPOTS)[mLayout];
        for (int i = 0; i < spots.length; i++) {
            int button = mSwap ? spots.length - 1 - i : i;
            float cx = left + spots[i] * width;
            if (button == HOME && !mTyping && now != 0) {
                ripple(canvas, cx, cy, now);
            }
            Drawable icon = mIcons[button];
            if (icon != null) {
                icon.setTint(color(button));
                drawIcon(canvas, icon, cx, cy, SCALE, button == BACK && mTyping ? -90 : 0);
            }
        }
        if (mTyping) {
            int color = mTint == TINT_ALL ? mAccent : MONO;
            arrow(canvas, mArrowStart, mChevronStart, left + 0.07f * width, cy, color);
            arrow(canvas, mArrowEnd, mChevronEnd, left + 0.93f * width, cy, color);
        }
    }

    private int color(int button) {
        return mTint == TINT_ALL || (mTint == TINT_HOME && button == HOME) ? mAccent : MONO;
    }

    private void arrow(Canvas canvas, Drawable icon, Path fallback, float cx, float cy,
            int color) {
        if (icon != null) {
            icon.setTint(color);
            drawIcon(canvas, icon, cx, cy, SCALE, 0);
        } else {
            glyph(canvas, fallback, cx, cy, 20 * SCALE * mDp, color);
        }
    }

    private void ripple(Canvas canvas, float cx, float cy, long now) {
        float t = (now % RIPPLE_MS) / (float) RIPPLE_MS;
        if (t < 0.45f) {
            return;
        }
        float grow = ease((t - 0.45f) / 0.55f);
        float alpha = t < 0.52f ? ease((t - 0.45f) / 0.07f) : 1 - ease((t - 0.52f) / 0.48f);
        mPaint.setColor(ColorUtils.setAlphaComponent(mAccent, Math.round(0x4D * alpha)));
        canvas.drawCircle(cx, cy, 20 * mDp * (0.35f + 0.8f * grow), mPaint);
    }

    private static float ease(float t) {
        float u = 1 - Math.max(0, Math.min(1, t));
        return 1 - u * u * u;
    }

    private void glyph(Canvas canvas, Path path, float cx, float cy, float size, int color) {
        canvas.save();
        canvas.translate(cx - size / 2, cy - size / 2);
        canvas.scale(size / 24, size / 24);
        mPaint.setColor(color);
        canvas.drawPath(path, mPaint);
        canvas.restore();
    }

    private void text(Canvas canvas, String s, float x, float cy, float sizeDp, Typeface face,
            int color, Paint.Align align) {
        mText.setTypeface(face);
        mText.setTextSize(sizeDp * mDp);
        mText.setColor(color);
        mText.setTextAlign(align);
        mText.setLetterSpacing(0);
        canvas.drawText(s, x, cy - (mText.ascent() + mText.descent()) / 2, mText);
    }

    private void line(Canvas canvas, String s, float x, float baseline, float sizeDp,
            Typeface face, int color, float spacing) {
        mText.setTypeface(face);
        mText.setTextSize(sizeDp * mDp);
        mText.setColor(color);
        mText.setTextAlign(Paint.Align.LEFT);
        mText.setLetterSpacing(spacing);
        canvas.drawText(s, x, baseline, mText);
    }

    static void drawIcon(Canvas canvas, Drawable icon, float cx, float cy, float scale,
            float rotation) {
        int w = Math.round(icon.getIntrinsicWidth() * scale);
        int h = Math.round(icon.getIntrinsicHeight() * scale);
        if (w <= 0 || h <= 0) {
            return;
        }
        icon.setBounds(-w / 2, -h / 2, w - w / 2, h - h / 2);
        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate(rotation);
        icon.draw(canvas);
        canvas.restore();
    }
}
