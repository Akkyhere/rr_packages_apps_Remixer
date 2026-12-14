/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.statusbar;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.graphics.PathParser;

import com.android.settings.R;
import com.resurrection.settings.island.IslandUi;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class DualRowStageView extends View {
    static final int QUIET = 0;
    static final int BUSY = 1;
    static final int CALL = 2;

    private static final int TEXT = 0;
    private static final int ICON = 1;
    private static final int BATTERY = 2;
    private static final int CHIP = 3;
    private static final int TRAFFIC = 4;
    private static final int DOT = 5;

    private static final int WIFI = 0;
    private static final int SIGNAL_3 = 1;
    private static final int SIGNAL_4 = 2;
    private static final int BLUETOOTH = 3;
    private static final int ALARM = 4;
    private static final int DND = 5;
    private static final int VIBRATE = 6;
    private static final int CHAT = 7;
    private static final int MAIL = 8;
    private static final int SEND = 9;
    private static final int PLAY = 10;
    private static final int EVENT = 11;
    private static final int BAG = 12;
    private static final int DOWNLOAD = 13;
    private static final int CLOUD = 14;
    private static final int PHONE = 15;
    private static final String[][] ICONS = {
            {"M12 20.5.8 9.3C3.8 6.6 7.7 5 12 5s8.2 1.6 11.2 4.3z", null, null},
            {"M3 15h3.5v6H3zM8 11h3.5v10H8zM13 7h3.5v14H13z", "M18 3h3.5v18H18z", null},
            {"M3 15h3.5v6H3zM8 11h3.5v10H8zM13 7h3.5v14H13zM18 3h3.5v18H18z", null, null},
            {null, null, "M7 7l10 10-5 4V3l5 4L7 17"},
            {null, null, "M12 20a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM12 10v3.5l2 1.5M5 3.5 2.5 6"
                    + "M19 3.5 21.5 6"},
            {"M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zM7 11h10v2H7z", null, null},
            {null, null, "M9 4h6a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z"
                    + "M4.5 8v8M19.5 8v8M1.5 10v4M22.5 10v4"},
            {"M4 3h16a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H7l-5 4V5a2 2 0 0 1 2-2z", null, null},
            {null, null, "M3.5 6h17v12h-17zM3.5 7l8.5 6 8.5-6"},
            {"M2 21 23 12 2 3v7l15 2-15 2z", null, null},
            {"M3 5h18a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z"
                    + "M10 9v6l5-3z", null, null},
            {null, null, "M4.5 6h15v14h-15zM4.5 10h15M8.5 3v4M15.5 3v4"},
            {null, null, "M5 8h14l-1 12H6zM9 8V6.5a3 3 0 0 1 6 0V8"},
            {null, null, "M12 4v11M7 10l5 5 5-5M5 20h14"},
            {"M7 19a5 5 0 0 1-.6-9.96A6 6 0 0 1 18 8a4.5 4.5 0 0 1-.5 11z", null, null},
            {"M6.6 10.8a15 15 0 0 0 6.6 6.6l2.2-2.2a1 1 0 0 1 1-.25c1.1.37 2.3.57 3.6.57"
                    + "a1 1 0 0 1 1 1V20a1 1 0 0 1-1 1A17 17 0 0 1 3 4a1 1 0 0 1 1-1h3.5"
                    + "a1 1 0 0 1 1 1c0 1.25.2 2.45.57 3.57a1 1 0 0 1-.25 1z", null, null},
    };
    private static final int[][] NOTIFICATIONS = {
            {CHAT, MAIL},
            {CHAT, MAIL, SEND, PLAY, EVENT, BAG, DOWNLOAD},
            {CHAT, MAIL, SEND, PLAY, EVENT}};
    private static final int[][] STATUS = {
            {WIFI},
            {ALARM, DND, BLUETOOTH, VIBRATE, WIFI},
            {BLUETOOTH, WIFI}};
    private static final int[] SIGNAL = {SIGNAL_4, SIGNAL_3, SIGNAL_3};
    private static final float[] WALL_STOPS = {0f, 0.48f, 1f};
    private static final float PAD = 12;
    private static final float GAP = 8;
    private static final float CAPTION = 15;
    private static final float UP_CLOSE = 96;
    private static final float NOTIFICATION = 22;
    private static final float MORE = 10;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int FAINT = 0x61FFFFFF;

    private final float mDensity;
    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mWall = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();
    private final RectF mRect = new RectF();
    private final Path[][] mIcons = new Path[ICONS.length][3];
    private final String[] mCaptions;
    private final String[] mLabels;
    private final String[] mStates = new String[4];
    private final boolean[] mActive = new boolean[4];
    private final int mWindow;
    private final int mCaption;
    private final int mAccent;
    private final int[] mHomeWall;
    private final int[] mLockWall;
    private DualRowBar mPortrait;
    private DualRowBar mLandscape;
    private Shader mHomeShader;
    private Shader mLockShader;
    private Shader mSidewaysShader;
    private List<Row> mHome = new ArrayList<>();
    private List<Row> mLock = new ArrayList<>();
    private List<Row> mSideways = new ArrayList<>();
    private int mScene = BUSY;
    private boolean mOn;
    private int mSides;
    private boolean mNotificationsTop;
    private boolean mIconsTop;
    private int mLimit;
    private boolean mCorners;
    private boolean mLockscreen;
    private boolean mLandscapeOn;
    private int mLevel;
    private String mTime = "";
    private String mCarrier = "";
    private float mScale;
    private float mHalf;
    private float mClose;
    private float mHomeHeight;
    private float mCloseHeight;
    private float mSidewaysHeight;

    public DualRowStageView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mDensity = getResources().getDisplayMetrics().density;
        final IslandUi ui = new IslandUi(context);
        mWindow = ui.hsl(0.25f, 0.02f);
        mCaption = ui.hsl(0.2f, 0.8f);
        mAccent = ui.accent;
        mHomeWall = new int[] {ui.hsl(0.47f, 0.2f), ui.hsl(0.35f, 0.11f), ui.hsl(0.29f, 0.055f)};
        mLockWall = new int[] {ui.hsl(0.24f, 0.16f), ui.hsl(0.22f, 0.08f), ui.hsl(0.2f, 0.04f)};
        mCaptions = new String[] {
                context.getString(R.string.dual_row_home),
                context.getString(R.string.dual_row_up_close),
                context.getString(R.string.dual_row_lockscreen),
                context.getString(R.string.dual_row_landscape_ends)};
        final Locale locale = getResources().getConfiguration().getLocales().get(0);
        mLabels = new String[mCaptions.length];
        for (int i = 0; i < mCaptions.length; i++) {
            mLabels[i] = mCaptions[i].toUpperCase(locale);
        }
        for (int i = 0; i < ICONS.length; i++) {
            for (int j = 0; j < 3; j++) {
                if (ICONS[i][j] != null) {
                    mIcons[i][j] = PathParser.createPathFromPathData(ICONS[i][j]);
                }
            }
            if (mIcons[i][0] != null) {
                mIcons[i][0].setFillType(Path.FillType.EVEN_ODD);
            }
        }
        mStroke.setStyle(Paint.Style.STROKE);
        mStroke.setStrokeCap(Paint.Cap.ROUND);
        mStroke.setStrokeJoin(Paint.Join.ROUND);
        mStroke.setStrokeWidth(2.2f);
        mStroke.setColor(WHITE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    void setScene(int scene) {
        mScene = scene;
        rebuild();
    }

    void update(DualRowBar portrait, DualRowBar landscape) {
        final Context context = getContext();
        final ContentResolver resolver = context.getContentResolver();
        mPortrait = portrait;
        mLandscape = landscape;
        mOn = Settings.System.getInt(resolver, DualRowSettings.ON, 0) != 0;
        mSides = Settings.System.getInt(resolver, DualRowSettings.SIDES, 0);
        mNotificationsTop = Settings.System.getInt(resolver, DualRowSettings.LEFT_TOP, 0) != 0;
        mIconsTop = Settings.System.getInt(resolver, DualRowSettings.RIGHT_TOP, 0) != 0;
        mLimit = mOn && mSides != DualRowSettings.RIGHT_ONLY
                ? Settings.System.getInt(resolver, DualRowSettings.NOTIF_ICONS,
                        portrait.notifications)
                : portrait.notifications;
        mCorners = Settings.System.getInt(resolver, DualRowSettings.CORNERS, 1) != 0;
        mLockscreen = Settings.System.getInt(resolver, DualRowSettings.LOCKSCREEN, 1) != 0;
        mLandscapeOn = Settings.System.getInt(resolver, DualRowSettings.LANDSCAPE, 0) != 0;
        mLevel = Math.max(0, Math.min(100, context.getSystemService(BatteryManager.class)
                .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)));
        mTime = DateFormat.format(DateFormat.is24HourFormat(context) ? "H:mm" : "h:mm",
                System.currentTimeMillis()).toString();
        final TelephonyManager telephony = context.getSystemService(TelephonyManager.class);
        final String carrier = telephony == null ? null : telephony.getNetworkOperatorName();
        mCarrier = TextUtils.isEmpty(carrier)
                ? context.getString(com.android.internal.R.string.lockscreen_carrier_default)
                : carrier;
        mHomeShader = wall(portrait, mHomeWall, 0.18f);
        mLockShader = wall(portrait, mLockWall, 0.5f);
        mSidewaysShader = wall(landscape, mHomeWall, 0.18f);
        rebuild();
        requestLayout();
    }

    private void rebuild() {
        if (mPortrait == null) {
            return;
        }
        final boolean fits = mPortrait.fits;
        final boolean sideways = mLandscape.fits && mLandscapeOn;
        final boolean left = mOn && mSides != DualRowSettings.RIGHT_ONLY;
        final boolean right = mOn && mSides != DualRowSettings.LEFT_ONLY;
        mHome = rows(mPortrait, left && fits, right && fits, false);
        mLock = rows(mPortrait, false, right && fits && mLockscreen, true);
        mSideways = rows(mLandscape, left && sideways, right && sideways, false);
        mActive[0] = (left || right) && fits;
        mStates[0] = state(left && fits, right && fits);
        mActive[1] = mActive[0] && mCorners;
        mStates[1] = getContext().getString(!mActive[0] ? R.string.dual_row_one
                : mCorners ? R.string.dual_row_clears : R.string.dual_row_lined_up);
        mActive[2] = right && fits && mLockscreen;
        mStates[2] = state(false, mActive[2]);
        mActive[3] = (left || right) && sideways;
        mStates[3] = state(left && sideways, right && sideways);
        final StringBuilder description = new StringBuilder();
        for (int i = 0; i < mCaptions.length; i++) {
            description.append(mCaptions[i]).append(", ").append(mStates[i]).append(". ");
        }
        setContentDescription(description.toString().trim());
        invalidate();
    }

    private String state(boolean left, boolean right) {
        return getContext().getString(left && right ? R.string.dual_row_both
                : left ? R.string.dual_row_left : right ? R.string.dual_row_right
                : R.string.dual_row_one);
    }

    private static Shader wall(DualRowBar bar, int[] colors, float x) {
        return new RadialGradient(bar.width * x, 0, bar.width * 1.1f, colors, WALL_STOPS,
                Shader.TileMode.CLAMP);
    }

    private List<Row> rows(DualRowBar bar, boolean dualStart, boolean dualEnd,
            boolean lockscreen) {
        final List<Row> rows = new ArrayList<>();
        final float h = bar.height - bar.top;
        final float half = h / 2;
        final float end = bar.start + bar.side + bar.gap;
        if (lockscreen) {
            final List<Item> carrier = new ArrayList<>();
            carrier.add(text(mCarrier, 14, 500, 0, 0));
            rows.add(new Row(bar.start, bar.top, bar.side, h, false, carrier));
        } else if (!dualStart) {
            final List<Item> items = clock();
            items.addAll(icons(bar.side - width(items)));
            rows.add(new Row(bar.start, bar.top, bar.side, h, false, items));
        } else {
            final float inset = mCorners ? bar.stepIn(false, half) : 0;
            rows.add(new Row(bar.start, bar.top, bar.side, half, false,
                    startPad(mNotificationsTop ? icons(bar.side - inset) : clock(), inset)));
            rows.add(new Row(bar.start, bar.top + half, bar.side, half, false,
                    mNotificationsTop ? clock() : icons(bar.side)));
        }
        if (!dualEnd) {
            final List<Item> items = endPad(status(), 6);
            items.addAll(battery());
            rows.add(new Row(end, bar.top, bar.side, h, true, endPad(items, 4)));
        } else {
            final float inset = mCorners ? bar.stepIn(true, half) : 0;
            rows.add(new Row(end, bar.top, bar.side, half, true,
                    mIconsTop ? endPad(status(), 10 + inset) : endPad(battery(), 4 + inset)));
            rows.add(new Row(end, bar.top + half, bar.side, half, true,
                    mIconsTop ? endPad(battery(), 4) : endPad(status(), 10)));
        }
        return rows;
    }

    private List<Item> clock() {
        final List<Item> items = new ArrayList<>();
        items.add(text(mTime, 14, 500, 0, 2));
        if (mScene == BUSY) {
            items.add(new Item(ICON, null, 15, 0, CLOUD, 15, 0, 2));
            items.add(text("12°", 13, 500, 0, 4));
        }
        return items;
    }

    private List<Item> icons(float room) {
        final List<Item> items = new ArrayList<>();
        if (mScene == CALL) {
            font(12, 700);
            final Item chip = new Item(CHIP, "0:42", 12, 700, PHONE,
                    30 + mText.measureText("0:42"), 0, 6);
            items.add(chip);
            room -= chip.width + chip.mr;
        }
        Item traffic = null;
        if (mScene == BUSY) {
            font(8.5f, 700);
            traffic = new Item(TRAFFIC, null, 8.5f, 700, 0, mText.measureText("MB/s"), 4, 0);
            room -= traffic.width + traffic.ml;
        }
        final int[] notifications = NOTIFICATIONS[mScene];
        final int count = notifications.length;
        final int shown = count <= mLimit && count * NOTIFICATION <= room ? count
                : Math.max(0, Math.min(mLimit, (int) ((room - MORE) / NOTIFICATION)));
        for (int i = 0; i < shown; i++) {
            items.add(new Item(ICON, null, 16, 0, notifications[i], NOTIFICATION, 0, 0));
        }
        if (shown < count) {
            items.add(new Item(DOT, null, 0, 0, 0, 4, 3, 3));
        }
        if (traffic != null) {
            items.add(traffic);
        }
        return items;
    }

    private List<Item> status() {
        final List<Item> items = new ArrayList<>();
        for (int icon : STATUS[mScene]) {
            items.add(new Item(ICON, null, 15, 0, icon, 18, 0, 0));
        }
        items.add(text("5G", 10, 700, 1, 1));
        items.add(new Item(ICON, null, 15, 0, SIGNAL[mScene], 16, 0, 0));
        return items;
    }

    private List<Item> battery() {
        final List<Item> items = new ArrayList<>();
        items.add(new Item(BATTERY, String.valueOf(mLevel), 9.5f, 700, 0, 26.6f, 0, 0));
        return items;
    }

    private Item text(String text, float size, int weight, float ml, float mr) {
        font(size, weight);
        return new Item(TEXT, text, size, weight, 0, mText.measureText(text), ml, mr);
    }

    private static List<Item> startPad(List<Item> items, float pad) {
        if (!items.isEmpty()) {
            items.get(0).ml += pad;
        }
        return items;
    }

    private static List<Item> endPad(List<Item> items, float pad) {
        if (!items.isEmpty()) {
            items.get(items.size() - 1).mr += pad;
        }
        return items;
    }

    private static float width(List<Item> items) {
        float width = 0;
        for (Item item : items) {
            width += item.ml + item.width + item.mr;
        }
        return width;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        float height = 2 * PAD;
        if (mPortrait != null) {
            final float inner = width / mDensity - 2 * PAD;
            mScale = inner / mPortrait.width;
            mHalf = (inner - GAP) / 2;
            mClose = mHalf / UP_CLOSE;
            mHomeHeight = mPortrait.height * mScale + 14;
            mCloseHeight = mPortrait.height * mClose + 8;
            mSidewaysHeight = mLandscape.height * mScale + 14;
            height += 4 * (CAPTION + GAP) + 3 * GAP + 2 * mHomeHeight + mCloseHeight
                    + mSidewaysHeight;
        }
        setMeasuredDimension(width, Math.round(height * mDensity));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mPortrait == null) {
            return;
        }
        final float inner = getWidth() / mDensity - 2 * PAD;
        final float second = PAD + mHalf + GAP;
        float y = caption(canvas, 0, PAD);
        window(canvas, PAD, y, inner, mHomeHeight, mPortrait, mHome, mScale, false, mHomeShader);
        y = caption(canvas, 1, y + mHomeHeight + GAP);
        window(canvas, PAD, y, mHalf, mCloseHeight, mPortrait, mHome, mClose, false, mHomeShader);
        window(canvas, second, y, mHalf, mCloseHeight, mPortrait, mHome, mClose, true,
                mHomeShader);
        y = caption(canvas, 2, y + mCloseHeight + GAP);
        window(canvas, PAD, y, inner, mHomeHeight, mPortrait, mLock, mScale, false, mLockShader);
        y = caption(canvas, 3, y + mHomeHeight + GAP);
        window(canvas, PAD, y, mHalf, mSidewaysHeight, mLandscape, mSideways, mScale, false,
                mSidewaysShader);
        window(canvas, second, y, mHalf, mSidewaysHeight, mLandscape, mSideways, mScale, true,
                mSidewaysShader);
    }

    private float caption(Canvas canvas, int index, float y) {
        final float d = mDensity;
        font(12 * d, 600);
        final float baseline = (y + CAPTION / 2) * d - (mText.ascent() + mText.descent()) / 2;
        mText.setColor(mCaption);
        mText.setLetterSpacing(0.06f);
        canvas.drawText(mLabels[index], (PAD + 4) * d, baseline, mText);
        mText.setLetterSpacing(0);
        mText.setColor(mActive[index] ? mAccent : mCaption);
        mText.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(mStates[index], getWidth() - (PAD + 4) * d, baseline, mText);
        mText.setTextAlign(Paint.Align.LEFT);
        return y + CAPTION + GAP;
    }

    private void window(Canvas canvas, float x, float y, float w, float h, DualRowBar bar,
            List<Row> rows, float scale, boolean end, Shader wall) {
        final float d = mDensity;
        canvas.save();
        mRect.set(x * d, y * d, (x + w) * d, (y + h) * d);
        mPath.reset();
        mPath.addRoundRect(mRect, 14 * d, 14 * d, Path.Direction.CW);
        canvas.clipPath(mPath);
        canvas.drawColor(mWindow);
        canvas.translate(mRect.left + (end ? (w - bar.width * scale) * d : 0), mRect.top);
        canvas.scale(scale * d, scale * d);
        mRect.set(0, 0, bar.width, h / scale);
        mPath.reset();
        mPath.addRoundRect(mRect, bar.corners, Path.Direction.CW);
        mWall.setShader(wall);
        canvas.drawPath(mPath, mWall);
        if (bar.cutout != null) {
            mFill.setColor(0xFF000000);
            canvas.drawPath(bar.cutout, mFill);
        }
        for (Row row : rows) {
            float left = row.end ? row.x + row.w - width(row.items) : row.x;
            final float cy = row.y + row.h / 2;
            canvas.save();
            canvas.clipRect(row.x, row.y, row.x + row.w, row.y + row.h);
            for (Item item : row.items) {
                left += item.ml;
                draw(canvas, item, left, cy);
                left += item.width + item.mr;
            }
            canvas.restore();
        }
        canvas.restore();
    }

    private void draw(Canvas canvas, Item item, float x, float cy) {
        switch (item.kind) {
            case TEXT -> {
                font(item.size, item.weight);
                mText.setColor(WHITE);
                canvas.drawText(item.text, x, baseline(cy), mText);
            }
            case ICON -> icon(canvas, item.icon, item.size, x + (item.width - item.size) / 2,
                    cy - item.size / 2);
            case BATTERY -> {
                mRect.set(x, cy - 6.25f, x + 24, cy + 6.25f);
                mFill.setColor(FAINT);
                canvas.drawRoundRect(mRect, 4, 4, mFill);
                canvas.save();
                mPath.reset();
                mPath.addRoundRect(mRect, 4, 4, Path.Direction.CW);
                canvas.clipPath(mPath);
                mFill.setColor(WHITE);
                canvas.drawRect(x, mRect.top, x + 24 * mLevel / 100f, mRect.bottom, mFill);
                canvas.restore();
                font(item.size, item.weight);
                mText.setColor(0xFF120C0D);
                mText.setTextAlign(Paint.Align.CENTER);
                canvas.drawText(item.text, x + 12, baseline(cy), mText);
                mText.setTextAlign(Paint.Align.LEFT);
                mRect.set(x + 25, cy - 2.25f, x + 26.6f, cy + 2.25f);
                mFill.setColor(FAINT);
                canvas.drawRoundRect(mRect, 0.8f, 0.8f, mFill);
            }
            case CHIP -> {
                mRect.set(x, cy - 10, x + item.width, cy + 10);
                mFill.setColor(0xFF188038);
                canvas.drawRoundRect(mRect, 10, 10, mFill);
                icon(canvas, PHONE, 12, x + 6, cy - 6);
                font(item.size, item.weight);
                mText.setColor(WHITE);
                canvas.drawText(item.text, x + 22, baseline(cy), mText);
            }
            case TRAFFIC -> {
                font(item.size, item.weight);
                mText.setColor(WHITE);
                mText.setTextAlign(Paint.Align.RIGHT);
                canvas.drawText("1.2", x + item.width, baseline(cy - 4.5f), mText);
                canvas.drawText("MB/s", x + item.width, baseline(cy + 4.5f), mText);
                mText.setTextAlign(Paint.Align.LEFT);
            }
            default -> {
                mFill.setColor(WHITE);
                canvas.drawCircle(x + 2, cy, 2, mFill);
            }
        }
    }

    private void icon(Canvas canvas, int icon, float size, float x, float y) {
        final Path[] paths = mIcons[icon];
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(size / 24, size / 24);
        mFill.setColor(WHITE);
        if (paths[0] != null) {
            canvas.drawPath(paths[0], mFill);
        }
        if (paths[1] != null) {
            mFill.setColor(0x4DFFFFFF);
            canvas.drawPath(paths[1], mFill);
        }
        if (paths[2] != null) {
            canvas.drawPath(paths[2], mStroke);
        }
        canvas.restore();
    }

    private void font(float size, int weight) {
        mText.setTextSize(size);
        mText.setTypeface(Typeface.create(Typeface.DEFAULT, weight, false));
    }

    private float baseline(float cy) {
        return cy - (mText.ascent() + mText.descent()) / 2;
    }

    private static final class Item {
        final int kind;
        final String text;
        final float size;
        final int weight;
        final int icon;
        final float width;
        float ml;
        float mr;

        Item(int kind, String text, float size, int weight, int icon, float width, float ml,
                float mr) {
            this.kind = kind;
            this.text = text;
            this.size = size;
            this.weight = weight;
            this.icon = icon;
            this.width = width;
            this.ml = ml;
            this.mr = mr;
        }
    }

    private static final class Row {
        final float x;
        final float y;
        final float w;
        final float h;
        final boolean end;
        final List<Item> items;

        Row(float x, float y, float w, float h, boolean end, List<Item> items) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.end = end;
            this.items = items;
        }
    }
}
