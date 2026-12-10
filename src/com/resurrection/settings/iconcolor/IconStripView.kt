/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.iconcolor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser

/** One status bar over a wallpaper, a white app or the lock screen, in [state]'s colors. */
class IconStripView
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    var scene = WALLPAPER
        set(value) {
            field = value
            shade()
            invalidate()
        }

    var state: IconColors.State? = null
        set(value) {
            field = value
            invalidate()
        }

    /** Tints the wallpaper, grey for a grey accent. */
    var accent = 0xFFE02437.toInt()
        set(value) {
            field = value
            shade()
            invalidate()
        }

    private val density = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
    private val text =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            fontFeatureSettings = "tnum"
        }
    private val bold =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
    private val back = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bounds = RectF()
    private val box = RectF()
    private val matrix = Matrix()
    private val scaled = Path()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        bounds.set(0f, 0f, w.toFloat(), h.toFloat())
        shade()
    }

    private fun shade() {
        val w = bounds.width()
        val h = bounds.height()
        if (w == 0f) return
        back.shader =
            when (scene) {
                WALLPAPER ->
                    RadialGradient(
                            0f,
                            0f,
                            1f,
                            intArrayOf(hsl(.79f, .27f), hsl(.57f, .065f)),
                            floatArrayOf(0f, .7f),
                            Shader.TileMode.CLAMP,
                        )
                        .apply {
                            setLocalMatrix(
                                Matrix().apply {
                                    setScale(1.4f * w, 2.6f * h)
                                    postTranslate(w / 2, 1.4f * h)
                                }
                            )
                        }
                LOCK ->
                    LinearGradient(
                        0f,
                        0f,
                        w,
                        0f,
                        intArrayOf(0xFFF6E7DA.toInt(), 0xFFE9D9EF.toInt(), 0xFFCFE3F5.toInt()),
                        floatArrayOf(0f, .55f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                else -> null
            }
        back.color = Color.WHITE
    }

    private fun hsl(saturation: Float, lightness: Float): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(accent, hsl)
        return ColorUtils.HSLToColor(
            floatArrayOf(hsl[0], if (hsl[1] < .12f) 0f else saturation, lightness)
        )
    }

    override fun onDraw(canvas: Canvas) {
        val state = state ?: return
        val radius = 14 * density
        canvas.drawRoundRect(bounds, radius, radius, back)
        val dark = scene == WALLPAPER
        val place = if (scene == LOCK) IconColors.LOCK_SCREEN else 0
        fun color(what: Int) = state.color(what or place, dark)
        val cy = bounds.height() / 2
        val gap = 5 * density

        // Left: the clock and three notifications, or the carrier on the lock screen.
        var x = 14 * density
        text.color = color(IconColors.CLOCK)
        if (scene == LOCK) {
            text.textSize = sp(13.5f)
            canvas.drawText(CARRIER, x, baseline(text, cy), text)
        } else {
            text.textSize = sp(14f)
            canvas.drawText(CLOCK, x, baseline(text, cy), text)
            x += text.measureText(CLOCK) + gap
            val notifications = color(IconColors.NOTIFICATIONS)
            for (path in arrayOf(CHAT, MAIL, CHECK)) {
                icon(canvas, path, x, cy, 15f, notifications)
                x += 15 * density + gap
            }
        }

        // Right, drawn from the edge in: battery, signal, 5G, Wi-Fi, alarm, Bluetooth, traffic.
        x = bounds.width() - 12 * density
        x -= 27 * density
        battery(canvas, x, cy, color(IconColors.BATTERY), dark)
        val signal = color(IconColors.SIGNAL)
        x -= gap + 17 * density
        bars(canvas, x, cy, signal)
        bold.textSize = sp(11f)
        bold.color = signal
        x -= gap - 2 * density
        canvas.drawText(RAT, x, baseline(bold, cy), bold)
        x -= bold.measureText(RAT) + gap + 17 * density
        wifi(canvas, x, cy, color(IconColors.WIFI))
        val other = color(IconColors.OTHER)
        x -= gap + 15 * density
        stroke.strokeWidth = 2.2f * 15 / 24 * density
        icon(canvas, BLUETOOTH, x, cy, 15f, other, stroke)
        x -= gap + 15 * density
        icon(canvas, ALARM, x, cy, 15f, other)
        bold.textSize = sp(8.5f)
        bold.color = color(IconColors.TRAFFIC)
        val line = 1.05f * bold.textSize
        x -= gap + 3 * density
        canvas.drawText(TRAFFIC_RATE, x, baseline(bold, cy - line / 2), bold)
        canvas.drawText(TRAFFIC_UNIT, x, baseline(bold, cy + line / 2), bold)
    }

    private fun baseline(paint: Paint, center: Float): Float {
        val metrics = paint.fontMetrics
        return center - (metrics.ascent + metrics.descent) / 2
    }

    private fun sp(value: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

    /** [path], in a 24 unit box, at [size] dp from [left], centered on [cy]. */
    private fun icon(
        canvas: Canvas,
        path: Path,
        left: Float,
        cy: Float,
        size: Float,
        color: Int,
        paint: Paint = fill,
    ) {
        val scale = size * density / 24
        matrix.setScale(scale, scale)
        matrix.postTranslate(left, cy - size * density / 2)
        path.transform(matrix, scaled)
        paint.color = color
        canvas.drawPath(scaled, paint)
    }

    private fun wifi(canvas: Canvas, left: Float, cy: Float, color: Int) {
        icon(canvas, WIFI_FAN, left, cy, 17f, ColorUtils.setAlphaComponent(color, 77))
        icon(canvas, WIFI_LEVEL, left, cy, 17f, color)
    }

    private fun bars(canvas: Canvas, left: Float, cy: Float, color: Int) {
        val unit = 17 * density / 24
        val top = cy - 17 * density / 2
        for (i in BAR_X.indices) {
            box.set(
                left + BAR_X[i] * unit,
                top + BAR_Y[i] * unit,
                left + (BAR_X[i] + 4) * unit,
                top + 21 * unit,
            )
            fill.color = if (i == BAR_X.size - 1) ColorUtils.setAlphaComponent(color, 77) else color
            canvas.drawRoundRect(box, 1.6f * unit, 1.6f * unit, fill)
        }
    }

    private fun battery(canvas: Canvas, left: Float, cy: Float, color: Int, dark: Boolean) {
        val unit = density
        val top = cy - 7 * unit
        box.set(left + .5f * unit, top + .5f * unit, left + 23.5f * unit, top + 13.5f * unit)
        fill.color = ColorUtils.setAlphaComponent(color, 82)
        canvas.drawRoundRect(box, 4 * unit, 4 * unit, fill)
        matrix.setScale(unit, unit)
        matrix.postTranslate(left, top)
        BATTERY_LEVEL.transform(matrix, scaled)
        fill.color = color
        canvas.drawPath(scaled, fill)
        box.set(left + 24.5f * unit, top + 4 * unit, left + 26.5f * unit, top + 10 * unit)
        fill.color = ColorUtils.setAlphaComponent(color, 128)
        canvas.drawRoundRect(box, unit, unit, fill)
        bold.textSize = 9.5f * unit
        bold.color = if (dark) 0xC7000000.toInt() else 0xEBFFFFFF.toInt()
        bold.textAlign = Paint.Align.CENTER
        canvas.drawText(LEVEL, left + 12 * unit, top + 10.6f * unit, bold)
        bold.textAlign = Paint.Align.RIGHT
    }

    companion object {
        const val WALLPAPER = 0
        const val APP = 1
        const val LOCK = 2

        private const val CLOCK = "12:45"
        private const val CARRIER = "RR Mobile"
        private const val RAT = "5G"
        private const val LEVEL = "76"
        private const val TRAFFIC_RATE = "2.4"
        private const val TRAFFIC_UNIT = "MB/s"
        private val BAR_X = floatArrayOf(2f, 7.5f, 13f, 18.5f)
        private val BAR_Y = floatArrayOf(15f, 11f, 7f, 3f)

        private fun path(data: String, evenOdd: Boolean = false) =
            PathParser.createPathFromPathData(data).apply {
                if (evenOdd) fillType = Path.FillType.EVEN_ODD
            }

        private val CHAT =
            path("M5 4h14a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3h-8l-5 4v-4H5a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3z")
        private val MAIL =
            path(
                "M5.5 4h13A2.5 2.5 0 0 1 21 6.5v11a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 " +
                    "17.5v-11A2.5 2.5 0 0 1 5.5 4zm-.3 3.4v1.8l6.8 4.4 6.8-4.4V7.4L12 11.8z",
                evenOdd = true,
            )
        private val CHECK =
            path(
                "M12 2a10 10 0 1 1 0 20 10 10 0 0 1 0-20zm-1.2 13.6 6.3-6.3-1.4-1.4-4.9 " +
                    "4.9-2.3-2.3-1.4 1.4z",
                evenOdd = true,
            )
        private val ALARM =
            path(
                "M12 5a8 8 0 1 1 0 16 8 8 0 0 1 0-16zm-.9 3.5v5.2l4 2.4.9-1.5-3.1-1.8V8.5zM3.3 " +
                    "6.3l3.8-3.2 1.3 1.5-3.8 3.2zm17.4 0-3.8-3.2-1.3 1.5 3.8 3.2z",
                evenOdd = true,
            )
        private val BLUETOOTH = path("M7 7l10 10-5 4V3l5 4L7 17")
        private val WIFI_FAN = path("M12 21 0 9a17 17 0 0 1 24 0z")
        private val WIFI_LEVEL = path("M12 21 2.6 11.6a13.3 13.3 0 0 1 18.8 0z")
        private val BATTERY_LEVEL = path("M4.5.5h13v13h-13a4 4 0 0 1-4-4v-5a4 4 0 0 1 4-4z")
    }
}
