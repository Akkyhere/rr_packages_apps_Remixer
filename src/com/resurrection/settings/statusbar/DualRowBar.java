/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.statusbar;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.Rect;
import android.provider.Settings;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.RoundedCorner;
import android.view.WindowManager;

import com.android.internal.policy.SystemBarUtils;

final class DualRowBar {
    private static final String SYSTEMUI = "com.android.systemui";

    final float width;
    final float height;
    final float top;
    final float start;
    final float side;
    final float gap;
    final float icon;
    final float[] corners;
    final int notifications;
    final boolean fits;
    final Path cutout;

    DualRowBar(Context context, Resources systemUi, int rotation) {
        final Display display = context.getDisplay();
        final Rect bounds = context.getSystemService(WindowManager.class)
                .getMaximumWindowMetrics().getBounds();
        final int current = display.getRotation();
        final int w = (current - rotation) % 2 != 0 ? bounds.height() : bounds.width();
        final float d = context.getResources().getDisplayMetrics().density;
        DisplayCutout cut = display.getCutout();
        if (cut != null && current != rotation) {
            cut = cut.getRotated(bounds.width(), bounds.height(), current, rotation);
        }
        final boolean dot = bool(systemUi, "config_enablePrivacyDot");
        final int dotWidth = dot ? dimen(systemUi, "ongoing_appops_dot_diameter") : 0;
        final int round = dimen(systemUi, "rounded_corner_content_padding");
        int left = round;
        int right = Math.max(dot ? dimen(systemUi, "ongoing_appops_dot_min_padding") : 0, round);
        int gap = 0;
        Path path = null;
        if (cut != null) {
            final Rect onTop = cut.getBoundingRectTop();
            final Rect onLeft = cut.getBoundingRectLeft();
            final Rect onRight = cut.getBoundingRectRight();
            if (!onLeft.isEmpty()) {
                left = Math.max(left, onLeft.right);
            }
            if (!onRight.isEmpty()) {
                right = Math.max(right, w - onRight.left + dotWidth);
            }
            if (!onTop.isEmpty()) {
                if (onTop.left <= 0) {
                    left = Math.max(left, onTop.right);
                } else if (onTop.right >= w) {
                    right = Math.max(right, w - onTop.left + dotWidth);
                } else {
                    gap = onTop.width()
                            - 2 * dimen(systemUi, "display_cutout_margin_consumption");
                }
            }
            final Path shape = cut.getCutoutPath();
            if (shape != null) {
                path = new Path(shape);
                final Matrix toDp = new Matrix();
                toDp.setScale(1 / d, 1 / d);
                path.transform(toDp);
            }
        }
        final int padStart = dimen(systemUi, "status_bar_padding_start")
                + extra(context, "statusbar_extra_padding_start", d);
        final int padEnd = dimen(systemUi, "status_bar_padding_end")
                + extra(context, "statusbar_extra_padding_end", d);
        final int padTop = dimen(systemUi, "status_bar_padding_top")
                + extra(context, "statusbar_extra_padding_top", d);
        final int barHeight = SystemBarUtils.getStatusBarHeightForRotation(context, rotation);
        final int iconSize = context.getResources().getDimensionPixelSize(
                com.android.internal.R.dimen.status_bar_system_icon_size);
        final float cornerLeft = radius(display, RoundedCorner.POSITION_TOP_LEFT, rotation,
                current) / d;
        final float cornerRight = radius(display, RoundedCorner.POSITION_TOP_RIGHT, rotation,
                current) / d;
        width = w / d;
        height = barHeight / d;
        top = padTop / d;
        start = (left + padStart) / d;
        this.gap = gap / d;
        side = (w - left - right - padStart - padEnd - gap) / 2f / d;
        icon = iconSize / d;
        corners = new float[] {cornerLeft, cornerLeft, cornerRight, cornerRight, 0, 0, 0, 0};
        notifications = integer(systemUi, "max_notif_static_icons");
        fits = (barHeight - padTop) / 2 >= iconSize;
        cutout = path;
    }

    float stepIn(boolean end, float rowHeight) {
        final float y = top + (rowHeight - icon) / 2;
        final float r = end ? corners[2] : corners[0];
        final float dy = r - y;
        if (dy <= 0) {
            return 0;
        }
        final float dx = dy >= r ? 0 : (float) Math.sqrt(r * r - dy * dy);
        return Math.max(0, end ? start + 2 * side + gap - (width - r + dx) : r - dx - start);
    }

    static Resources systemUi(Context context) {
        try {
            return context.getPackageManager().getResourcesForApplication(SYSTEMUI);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private static int id(Resources res, String name, String type) {
        return res == null ? 0 : res.getIdentifier(name, type, SYSTEMUI);
    }

    private static int dimen(Resources res, String name) {
        final int id = id(res, name, "dimen");
        return id == 0 ? 0 : res.getDimensionPixelSize(id);
    }

    private static boolean bool(Resources res, String name) {
        final int id = id(res, name, "bool");
        return id == 0 || res.getBoolean(id);
    }

    private static int integer(Resources res, String name) {
        final int id = id(res, name, "integer");
        return id == 0 ? 4 : res.getInteger(id);
    }

    private static int extra(Context context, String key, float density) {
        return Math.round(Settings.System.getInt(context.getContentResolver(), key, 0) * density);
    }

    private static int radius(Display display, int position, int rotation, int current) {
        final RoundedCorner corner =
                display.getRoundedCorner((position + rotation - current + 8) % 4);
        return corner == null ? 0 : corner.getRadius();
    }
}
