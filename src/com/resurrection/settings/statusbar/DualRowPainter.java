/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.statusbar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.telephony.TelephonyManager;
import android.text.TextUtils;
import android.text.format.DateFormat;

import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.PathParser;

import com.resurrection.settings.island.IslandUi;

import java.util.ArrayList;
import java.util.List;

final class DualRowPainter {
    static final int QUIET = 0;
    static final int BUSY = 1;
    static final int CALL = 2;
    static final int THUMB = 3;

    private static final int TEXT = 0;
    private static final int ICON = 1;
    private static final int BATTERY = 2;
    private static final int CHIP = 3;
    private static final int TRAFFIC = 4;
    private static final int DOT = 5;
    private static final int STACK = 6;
    private static final int BIG = 7;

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
            {CHAT, MAIL, SEND, PLAY, EVENT},
            {CHAT, MAIL, SEND, PLAY}};
    private static final int[][] STATUS = {
            {},
            {ALARM, DND, BLUETOOTH, VIBRATE},
            {BLUETOOTH},
            {BLUETOOTH}};
    private static final int[] SIGNAL = {SIGNAL_4, SIGNAL_3, SIGNAL_3, SIGNAL_3};
    private static final float[] WALL_STOPS = {0f, 0.48f, 1f};
    private static final float NOTIFICATION = 22;
    private static final float MORE = 10;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int FAINT = 0x61FFFFFF;

    private final Context mContext;
    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mEdge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mWall = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();
    private final RectF mRect = new RectF();
    private final Path[][] mIcons = new Path[ICONS.length][3];
    private final int mWindow;
    private final int mAccent;
    private final int[] mHomeWall;
    private final int[] mLockWall;
    private int mLevel;
    private boolean mCharging;
    private String mTime = "";
    private String mDate = "";
    private String mDayOfMonth = "";
    private String mWeekday = "";
    private String mCarrier = "";
    private Frame mFrame;

    DualRowPainter(Context context) {
        mContext = context;
        final IslandUi ui = new IslandUi(context);
        mWindow = ui.hsl(0.25f, 0.02f);
        mAccent = context.getColor(android.R.color.system_accent1_300);
        mHomeWall = new int[] {ui.hsl(0.47f, 0.2f), ui.hsl(0.35f, 0.11f), ui.hsl(0.29f, 0.055f)};
        mLockWall = new int[] {ui.hsl(0.24f, 0.16f), ui.hsl(0.22f, 0.08f), ui.hsl(0.2f, 0.04f)};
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
        mEdge.setStyle(Paint.Style.STROKE);
        mEdge.setStrokeWidth(0.65f);
        refresh();
    }

    void refresh() {
        final BatteryManager battery = mContext.getSystemService(BatteryManager.class);
        mLevel = Math.max(0, Math.min(100,
                battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)));
        mCharging = battery.isCharging();
        final long now = System.currentTimeMillis();
        mTime = DateFormat.format(DateFormat.is24HourFormat(mContext) ? "H:mm" : "h:mm", now)
                .toString();
        mDate = DateFormat.format("EEE d", now).toString();
        mDayOfMonth = DateFormat.format("dd", now).toString();
        mWeekday = DateFormat.format("EEE", now).toString();
        final TelephonyManager telephony = mContext.getSystemService(TelephonyManager.class);
        final String carrier = telephony == null ? null : telephony.getNetworkOperatorName();
        mCarrier = TextUtils.isEmpty(carrier)
                ? mContext.getString(com.android.internal.R.string.lockscreen_carrier_default)
                : carrier;
    }

    Frame frame(DualRowBar bar, DualRowLook look, int scene, boolean lock, boolean sideways) {
        final Frame frame = new Frame(bar, new RadialGradient(bar.width * (lock ? 0.5f : 0.18f),
                0, bar.width * 1.1f, lock ? mLockWall : mHomeWall, WALL_STOPS,
                Shader.TileMode.CLAMP));
        final boolean allow = bar.fits && (!sideways || look.landscape);
        frame.start = allow && !lock && look.left();
        frame.end = allow && (lock ? look.lockRows() : look.right());
        final boolean busy = !lock && (scene == BUSY || scene == THUMB);
        final int weather = busy ? look.weather : DualRowLook.NONE;
        final int traffic = busy ? look.traffic : DualRowLook.NONE;
        final int limit = look.left() ? look.icons : bar.notifications;
        final float avail = bar.height - bar.top;
        final float slack = Math.max(0, avail - 2 * bar.icon);
        final float gap = frame.start || frame.end
                ? Math.max(-slack, Math.min(slack, look.gap)) : 0;
        final float half = (avail - gap) / 2;
        final float lower = bar.top + half + gap;
        final boolean tall = frame.start && (look.left == DualRowSettings.STACK
                || look.left == DualRowSettings.BIG_DAY);
        frame.gap = look.gap;
        frame.dayColor = look.day;
        frame.line = look.line && !lock && (frame.start || frame.end);
        final float clear = !lock && bar.gap > 0 && (frame.start || frame.end)
                ? look.clearance : 0;
        final float side = bar.side - clear;
        final float end = bar.start + bar.side + bar.gap + clear;
        if (lock) {
            final List<Item> carrier = new ArrayList<>();
            carrier.add(text(mCarrier, 14, 500, 0, 0));
            frame.rows.add(new Row(bar.start, bar.top, side, avail, false, carrier));
        } else if (!frame.start || tall) {
            final List<Item> items = clock(weather, tall ? look.left : 0, avail, gap);
            items.addAll(icons(scene, traffic, limit, side - width(items)));
            frame.rows.add(new Row(bar.start, bar.top, side, avail, false, items));
        } else {
            final boolean iconsTop = look.left == DualRowSettings.ICONS_TOP;
            final float inset = look.corners ? bar.stepIn(false, half) : 0;
            frame.rows.add(new Row(bar.start, bar.top, side, half, false, startPad(iconsTop
                    ? icons(scene, traffic, limit, side - inset) : clock(weather, 0, avail, gap),
                    inset)));
            frame.rows.add(new Row(bar.start, lower, side, half, false,
                    iconsTop ? clock(weather, 0, avail, gap) : icons(scene, traffic, limit, side)));
        }
        final List<Item> extras = extras(weather, traffic, frame.end ? look.pill : 0);
        if (!frame.end) {
            extras.addAll(endPad(status(scene), 6));
            extras.addAll(battery());
            frame.rows.add(new Row(end, bar.top, side, avail, true, endPad(extras, 4)));
        } else {
            final float inset = look.corners ? bar.stepIn(true, half) : 0;
            final List<Item> top;
            final List<Item> bottom;
            switch (look.right) {
                case DualRowSettings.ICONS_TOP -> {
                    top = endPad(status(scene), 10);
                    bottom = endPad(append(extras, battery()), 4);
                }
                case DualRowSettings.SPEED_TOP -> {
                    top = extras;
                    bottom = endPad(append(endPad(status(scene), 6), battery()), 4);
                }
                case DualRowSettings.NETWORK_TOP -> {
                    top = endPad(append(endPad(network(scene), 6), battery()), 4);
                    bottom = endPad(append(extras, others(scene)), 10);
                }
                default -> {
                    top = endPad(append(extras, battery()), 4);
                    bottom = endPad(status(scene), 10);
                }
            }
            frame.rows.add(new Row(end, bar.top, side, half, true, endPad(top, inset)));
            frame.rows.add(new Row(end, lower, side, half, true, bottom));
        }
        return frame;
    }

    private List<Item> clock(int weather, int face, float avail, float gap) {
        final List<Item> items = new ArrayList<>();
        if (face == DualRowSettings.BIG_DAY) {
            final float size = Math.max(21, Math.min(36, ((avail + gap) / 2 + 14 * 0.96f) * 1.15f));
            font(size, 450);
            mText.setLetterSpacing(-0.04f);
            final float day = steady(mDayOfMonth);
            font(12.6f, 500);
            mText.setLetterSpacing(-0.01f);
            final float weekday = steady(mWeekday);
            font(14, 500);
            final Item big = new Item(BIG, null, size, 450, 0,
                    day + 5.5f + Math.max(weekday, steady(mTime)), 0, 8);
            big.split = day;
            items.add(big);
        } else if (face == DualRowSettings.STACK) {
            font(14, 500);
            final float time = mText.measureText(mTime);
            font(8.7f, 500);
            items.add(new Item(STACK, null, 14, 500, 0,
                    Math.max(time, mText.measureText(mDate)), 0, 8));
        } else {
            items.add(text(mTime, 14, 500, 0, 2));
        }
        if (weather == DualRowLook.START) {
            items.addAll(forecast());
        }
        return items;
    }

    private List<Item> forecast() {
        final List<Item> items = new ArrayList<>();
        items.add(new Item(ICON, null, 15, 0, CLOUD, 15, 2, 2));
        items.add(text("12°", 13, 500, 0, 4));
        return items;
    }

    private List<Item> icons(int scene, int traffic, int limit, float room) {
        final List<Item> items = new ArrayList<>();
        if (scene == CALL) {
            font(12, 700);
            final Item chip = new Item(CHIP, "0:42", 12, 700, PHONE,
                    30 + mText.measureText("0:42"), 0, 6);
            items.add(chip);
            room -= chip.width + chip.mr;
        }
        final Item speed = traffic == DualRowLook.START ? speed(4, 0, 0) : null;
        if (speed != null) {
            room -= speed.width + speed.ml;
        }
        final int[] notifications = NOTIFICATIONS[scene];
        final int count = notifications.length;
        final int shown = count <= limit && count * NOTIFICATION <= room ? count
                : Math.max(0, Math.min(limit, (int) ((room - MORE) / NOTIFICATION)));
        for (int i = 0; i < shown; i++) {
            items.add(new Item(ICON, null, 16, 0, notifications[i], NOTIFICATION, 0, 0));
        }
        if (shown < count) {
            items.add(new Item(DOT, null, 0, 0, 0, 4, 3, 3));
        }
        if (speed != null) {
            items.add(speed);
        }
        return items;
    }

    private Item speed(float ml, float mr, int pill) {
        font(8.5f, 700);
        return new Item(TRAFFIC, null, 8.5f, 700, pill,
                mText.measureText("MB/s") + (pill > 0 ? 9 : 0), ml, mr);
    }

    private List<Item> extras(int weather, int traffic, int pill) {
        final List<Item> items = new ArrayList<>();
        if (weather == DualRowLook.END) {
            items.addAll(forecast());
        }
        if (traffic == DualRowLook.END) {
            items.add(speed(0, 5, pill));
        }
        return items;
    }

    private List<Item> status(int scene) {
        return append(others(scene), network(scene));
    }

    private List<Item> others(int scene) {
        final List<Item> items = new ArrayList<>();
        for (int icon : STATUS[scene]) {
            items.add(new Item(ICON, null, 15, 0, icon, 18, 0, 0));
        }
        return items;
    }

    private List<Item> network(int scene) {
        final List<Item> items = new ArrayList<>();
        items.add(new Item(ICON, null, 15, 0, WIFI, 18, 0, 0));
        items.add(text("5G", 10, 700, 1, 1));
        items.add(new Item(ICON, null, 15, 0, SIGNAL[scene], 16, 0, 0));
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

    private float steady(String text) {
        char widest = '0';
        float most = -1;
        for (char d = '0'; d <= '9'; d++) {
            final float w = mText.measureText(String.valueOf(d));
            if (w > most) {
                most = w;
                widest = d;
            }
        }
        final char[] chars = text.toCharArray();
        for (int i = 0; i < chars.length; i++) {
            if (chars[i] >= '0' && chars[i] <= '9') {
                chars[i] = widest;
            }
        }
        return mText.measureText(chars, 0, chars.length);
    }

    private static List<Item> append(List<Item> items, List<Item> more) {
        items.addAll(more);
        return items;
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

    void draw(Canvas canvas, Frame frame, float x, float y, float w, float h, float scale,
            float from, float radius, float density) {
        final float d = density;
        final DualRowBar bar = frame.bar;
        mFrame = frame;
        canvas.save();
        mRect.set(x * d, y * d, (x + w) * d, (y + h) * d);
        mPath.reset();
        mPath.addRoundRect(mRect, radius * d, radius * d, Path.Direction.CW);
        canvas.clipPath(mPath);
        canvas.drawColor(mWindow);
        canvas.translate(mRect.left - from * scale * d, mRect.top);
        canvas.scale(scale * d, scale * d);
        mRect.set(0, 0, bar.width, h / scale);
        mPath.reset();
        mPath.addRoundRect(mRect, bar.corners, Path.Direction.CW);
        mWall.setShader(frame.wall);
        canvas.drawPath(mPath, mWall);
        if (bar.cutout != null) {
            mFill.setColor(0xFF000000);
            canvas.drawPath(bar.cutout, mFill);
        }
        for (Row row : frame.rows) {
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
        if (frame.line) {
            mRect.set(4, bar.height - 2, bar.width - 4, bar.height - 0.4f);
            mFill.setColor(0x48FFFFFF);
            canvas.drawRoundRect(mRect, 0.8f, 0.8f, mFill);
            mRect.right = mRect.left + (bar.width - 8) * mLevel / 100f;
            mFill.setColor(mCharging ? mAccent : mLevel <= 15 ? 0xFFFF003F : WHITE);
            canvas.drawRoundRect(mRect, 0.8f, 0.8f, mFill);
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
                final float right = x + item.width - (item.icon > 0 ? 4.5f : 0);
                if (item.icon > 0) {
                    final boolean accent = item.icon == 2;
                    mRect.set(x, cy - 8.5f, x + item.width, cy + 8.5f);
                    mFill.setColor(accent ? ColorUtils.setAlphaComponent(mAccent, 82)
                            : 0x30FFFFFF);
                    canvas.drawRoundRect(mRect, 5.5f, 5.5f, mFill);
                    mEdge.setColor(accent ? ColorUtils.setAlphaComponent(mAccent, 153)
                            : 0x2EFFFFFF);
                    canvas.drawRoundRect(mRect, 5.5f, 5.5f, mEdge);
                }
                font(item.size, item.weight);
                mText.setColor(WHITE);
                mText.setTextAlign(Paint.Align.RIGHT);
                canvas.drawText("1.2", right, baseline(cy - 4.5f), mText);
                canvas.drawText("MB/s", right, baseline(cy + 4.5f), mText);
                mText.setTextAlign(Paint.Align.LEFT);
            }
            case STACK -> {
                final float block = 23 + mFrame.gap;
                font(14, 500);
                mText.setColor(WHITE);
                canvas.drawText(mTime, x, baseline(cy - block / 2 + 6.5f), mText);
                font(8.7f, 500);
                canvas.drawText(mDate, x, baseline(cy + block / 2 - 5), mText);
            }
            case BIG -> {
                final DualRowBar bar = mFrame.bar;
                final float avail = bar.height - bar.top;
                final float slack = Math.max(0, avail - 2 * bar.icon);
                final float gap = Math.max(-slack, Math.min(slack, mFrame.gap));
                final float row = (avail - gap) / 2;
                final float top = cy - avail / 2;
                final float stack = x + item.split + 5.5f + (item.width - item.split - 5.5f) / 2;
                mText.setTextAlign(Paint.Align.CENTER);
                font(item.size, item.weight);
                mText.setLetterSpacing(-0.04f);
                mText.setColor(mFrame.dayColor == 0 ? mAccent
                        : mFrame.dayColor == 1 ? 0xBEFFFFFF : WHITE);
                canvas.drawText(mDayOfMonth, x + item.split / 2, baseline(cy), mText);
                font(12.6f, 500);
                mText.setLetterSpacing(-0.01f);
                mText.setColor(0xF5FFFFFF);
                canvas.drawText(mWeekday, stack, baseline(top + row / 2), mText);
                font(14, 500);
                mText.setColor(WHITE);
                canvas.drawText(mTime, stack, baseline(top + row + gap + row / 2), mText);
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
        mText.setLetterSpacing(0);
        mText.setTypeface(Typeface.create(Typeface.DEFAULT, weight, false));
    }

    private float baseline(float cy) {
        return cy - (mText.ascent() + mText.descent()) / 2;
    }

    static final class Frame {
        final DualRowBar bar;
        final Shader wall;
        final List<Row> rows = new ArrayList<>();
        boolean start;
        boolean end;
        boolean line;
        float gap;
        int dayColor;

        Frame(DualRowBar bar, Shader wall) {
            this.bar = bar;
            this.wall = wall;
        }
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
        float split;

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
