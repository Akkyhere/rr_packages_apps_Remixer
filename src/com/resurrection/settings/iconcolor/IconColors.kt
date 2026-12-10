/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.iconcolor

import android.content.Context
import android.graphics.Color
import android.os.UserHandle
import android.provider.Settings
import com.android.internal.graphics.cam.Cam
import com.android.internal.graphics.cam.CamUtils
import com.android.settings.R

/**
 * The status bar icon color settings, as SystemUI's StatusBarIconColor reads them. [pair] is a
 * copy of its own, so the preview draws what the bar will.
 */
object IconColors {
    const val MODE = "status_bar_icon_color_mode"
    const val COLOR = "status_bar_icon_color"
    const val OFF = "status_bar_icon_color_off"

    const val DEFAULT = 0
    const val ACCENT = 1
    const val CUSTOM = 2

    const val CLOCK = 1
    const val NOTIFICATIONS = 1 shl 1
    const val SIGNAL = 1 shl 2
    const val WIFI = 1 shl 3
    const val BATTERY = 1 shl 4
    const val OTHER = 1 shl 5
    const val TRAFFIC = 1 shl 6
    const val LOCK_SCREEN = 1 shl 7
    const val SHADE_HEADER = 1 shl 8
    const val WARNINGS = 1 shl 9

    private const val OPAQUE = 0xFF000000.toInt()

    /** What the bar shows: [color] in [mode], minus the [off] bits. */
    class State(val mode: Int, val off: Int, val color: Int) {
        private val pair = pair(color)

        fun colors(what: Int) = mode != DEFAULT && what and off == 0

        fun color(what: Int, dark: Boolean): Int =
            when {
                !colors(what) -> if (dark) Color.WHITE else Color.BLACK
                dark -> pair[0]
                else -> pair[1]
            }
    }

    fun accent(context: Context) =
        context.getColor(android.R.color.system_palette_key_color_primary_dark)

    fun mode(context: Context): Int {
        val mode = get(context, MODE)?.toIntOrNull()
        return if (mode == ACCENT || mode == CUSTOM) mode else DEFAULT
    }

    fun off(context: Context) = get(context, OFF)?.toIntOrNull() ?: 0

    /** The picked custom color, or null before one was. */
    fun custom(context: Context) = get(context, COLOR)?.toIntOrNull()?.or(OPAQUE)

    fun state(context: Context): State {
        val mode = mode(context)
        val color = if (mode == CUSTOM) custom(context) ?: accent(context) else accent(context)
        return State(mode, off(context), color)
    }

    fun put(context: Context, key: String, value: Int) {
        Settings.System.putIntForUser(context.contentResolver, key, value, UserHandle.USER_CURRENT)
    }

    @JvmStatic
    fun summary(context: Context): String =
        context.getString(
            when (mode(context)) {
                ACCENT -> R.string.icon_colors_accent
                CUSTOM -> R.string.icon_colors_custom
                else -> R.string.icon_colors_default
            }
        )

    private fun get(context: Context, key: String): String? =
        Settings.System.getStringForUser(context.contentResolver, key, UserHandle.USER_CURRENT)

    /** [argb] for dark bars, raised to 3:1 against tone 25, and for light ones, 4.5:1 to 95. */
    fun pair(argb: Int): IntArray {
        val cam = Cam.fromInt(argb)
        val tone = CamUtils.lstarFromInt(argb).toDouble()
        var dark = tone
        while (dark < 100 && ratio(dark, 25.0) < 3.0) dark += 0.5
        var light = tone
        while (light > 0 && ratio(light, 95.0) < 4.5) light -= 0.5
        fun at(t: Double) =
            if (t == tone) argb or OPAQUE else Cam.getInt(cam.hue, cam.chroma, t.toFloat())
        return intArrayOf(at(dark), at(light))
    }

    private fun ratio(a: Double, b: Double): Double {
        val ya = CamUtils.yFromLstar(a)
        val yb = CamUtils.yFromLstar(b)
        return (maxOf(ya, yb) + 5) / (minOf(ya, yb) + 5)
    }
}
