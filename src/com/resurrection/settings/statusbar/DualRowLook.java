/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.statusbar;

import android.content.ContentResolver;
import android.provider.Settings;

import lineageos.providers.LineageSettings;

final class DualRowLook {
    static final int NONE = 0;
    static final int START = 1;
    static final int END = 2;

    boolean on;
    int sides;
    int left;
    int right;
    int icons;
    boolean corners = true;
    boolean lockscreen = true;
    boolean landscape;
    int clearance;
    int gap;
    int pill;
    boolean line;
    int day;
    int weather = NONE;
    int traffic = NONE;

    static DualRowLook read(ContentResolver resolver, int notifications) {
        final DualRowLook look = new DualRowLook();
        look.on = get(resolver, DualRowSettings.ON, 0) != 0;
        look.sides = get(resolver, DualRowSettings.SIDES, 0);
        look.left = get(resolver, DualRowSettings.LEFT_TOP, 0);
        look.right = get(resolver, DualRowSettings.RIGHT_TOP, 0);
        look.icons = get(resolver, DualRowSettings.NOTIF_ICONS, notifications);
        look.corners = get(resolver, DualRowSettings.CORNERS, 1) != 0;
        look.lockscreen = get(resolver, DualRowSettings.LOCKSCREEN, 1) != 0;
        look.landscape = get(resolver, DualRowSettings.LANDSCAPE, 0) != 0;
        look.clearance = Math.max(0, get(resolver, DualRowSettings.CLEARANCE, 0));
        look.gap = get(resolver, DualRowSettings.GAP, 0);
        look.pill = get(resolver, DualRowSettings.TRAFFIC_PILL, 0);
        look.line = get(resolver, DualRowSettings.BATTERY_LINE, 0) != 0;
        look.day = get(resolver, DualRowSettings.DAY_COLOR, 0);
        look.weather = get(resolver, "status_bar_weather", 0) == 0 ? NONE
                : get(resolver, "status_bar_weather_position", 0) == 0 ? START : END;
        final int traffic = LineageSettings.Secure.getInt(resolver, "network_traffic_position", 1);
        look.traffic = LineageSettings.Secure.getInt(resolver, "network_traffic_mode", 0) == 0
                ? NONE : traffic == 0 ? START : traffic == 2 ? END : NONE;
        return look;
    }

    private static int get(ContentResolver resolver, String key, int def) {
        return Settings.System.getInt(resolver, key, def);
    }

    DualRowLook copy() {
        final DualRowLook look = new DualRowLook();
        look.on = on;
        look.sides = sides;
        look.left = left;
        look.right = right;
        look.icons = icons;
        look.corners = corners;
        look.lockscreen = lockscreen;
        look.landscape = landscape;
        look.clearance = clearance;
        look.gap = gap;
        look.pill = pill;
        look.line = line;
        look.day = day;
        look.weather = weather;
        look.traffic = traffic;
        return look;
    }

    DualRowLook tile() {
        final DualRowLook look = copy();
        look.on = true;
        look.sides = 0;
        look.weather = NONE;
        look.traffic = END;
        return look;
    }

    int get(String key) {
        return switch (key) {
            case DualRowSettings.SIDES -> sides;
            case DualRowSettings.LEFT_TOP -> left;
            case DualRowSettings.RIGHT_TOP -> right;
            case DualRowSettings.TRAFFIC_PILL -> pill;
            default -> 0;
        };
    }

    DualRowLook set(String key, int value) {
        switch (key) {
            case DualRowSettings.SIDES -> sides = value;
            case DualRowSettings.LEFT_TOP -> left = value;
            case DualRowSettings.RIGHT_TOP -> right = value;
            case DualRowSettings.TRAFFIC_PILL -> pill = value;
            default -> { }
        }
        return this;
    }

    boolean left() {
        return on && sides != DualRowSettings.RIGHT_ONLY;
    }

    boolean right() {
        return on && sides != DualRowSettings.LEFT_ONLY;
    }

    boolean lockRows() {
        return right() && lockscreen && right != DualRowSettings.SPEED_TOP;
    }
}
