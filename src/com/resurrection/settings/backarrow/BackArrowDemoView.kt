/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.backarrow

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import com.android.systemui.rr.backarrow.BackArrowFrame
import com.android.systemui.rr.backarrow.BackArrowPalette
import com.android.systemui.rr.backarrow.BackArrowRenderer
import com.android.systemui.rr.backarrow.BackArrowSettings
import com.android.systemui.rr.backarrow.BackArrowStyle
import com.android.systemui.rr.backarrow.BackArrowTint

class BackArrowDemoView
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    var style = BackArrowStyle.STOCK
        set(value) {
            if (field != value) {
                field = value
                stale = true
                restart()
            }
        }

    var tint = BackArrowTint.AUTO
        set(value) {
            field = value
            stale = true
            invalidate()
        }

    var size = BackArrowSettings.DEFAULT_SIZE
        set(value) {
            field = value
            invalidate()
        }

    var left = false
        set(value) {
            if (field != value) {
                field = value
                restart()
            }
        }

    var dark = true
        set(value) {
            field = value
            stale = true
        }

    var longSwipe = false
        set(value) {
            if (field != value) {
                field = value
                demo.long = value
                restart()
            }
        }

    var badge: Path? = null
        set(value) {
            field = value
            invalidate()
        }

    var slow = false
    var screen = false
    var emptyLabel = ""

    private val renderer = BackArrowRenderer()
    private val frame = BackArrowFrame()
    private val palette = BackArrowPalette()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outline = Path()
    private val dp = resources.displayMetrics.density
    private var demo = BackArrowDemo(0, 0f, 3.4f, 2.75f)
    private var stale = true
    private var resting = false
    private var last = 0L

    fun script(cancelEvery: Int, phase: Float, period: Float, release: Float) {
        demo = BackArrowDemo(cancelEvery, phase, period, release).also { it.long = longSwipe }
    }

    fun restart() {
        demo.restart()
        resting = false
        last = 0L
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val radius = 22 * dp
        outline.rewind()
        outline.addRoundRect(
            w - 210 * dp,
            16 * dp,
            w - 20 * dp,
            h + radius,
            radius,
            radius,
            Path.Direction.CW,
        )
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) {
            last = 0L
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val moving = style != BackArrowStyle.NONE && ValueAnimator.areAnimatorsEnabled() &&
            isShown && windowVisibility == VISIBLE
        val now = drawingTime
        val dt = if (last == 0L) 0f else (now - last).coerceIn(0L, 50L) / 1000f
        last = now
        if (moving) {
            resting = false
            demo.step(if (slow) dt * .3f else dt)
        } else if (!resting) {
            resting = true
            demo.rest()
        }
        if (stale) {
            stale = false
            palette.set(context, style, tint, dark)
        }
        if (screen) drawScreen(canvas) else drawTile(canvas)
        if (moving) postInvalidateOnAnimation()
    }

    private fun drawScreen(canvas: Canvas) {
        val start = width - 210 * dp
        val top = 16 * dp
        val middle = top + (height - top) / 2 + 4 * dp
        canvas.save()
        canvas.clipPath(outline)
        canvas.drawColor(0xFF120C0E.toInt())
        paint.style = Paint.Style.FILL
        for (i in 0 until 4) {
            val y = top + (30 + i * 36) * dp
            paint.color = 0x1AFFFFFF
            canvas.drawCircle(start + 26 * dp, y, 9 * dp, paint)
            canvas.drawRoundRect(
                start + 46 * dp,
                y - 8 * dp,
                start + 110 * dp,
                y - 2 * dp,
                3 * dp,
                3 * dp,
                paint,
            )
            paint.color = 0x0FFFFFFF
            canvas.drawRoundRect(
                start + 46 * dp,
                y + 3 * dp,
                start + 146 * dp,
                y + 8 * dp,
                2.5f * dp,
                2.5f * dp,
                paint,
            )
        }
        if (style == BackArrowStyle.NONE) {
            paint.color = 0x80FFFFFF.toInt()
            paint.textSize = 12 * resources.displayMetrics.scaledDensity
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(emptyLabel, start + 95 * dp, middle + 4 * dp, paint)
        } else {
            arrow(canvas, if (left) start else start + 190 * dp, middle, 1.1f * size / 100f, size)
        }
        canvas.restore()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * dp
        paint.color = 0x29FFFFFF
        canvas.drawPath(outline, paint)
    }

    private fun drawTile(canvas: Canvas) {
        val middle = height / 2f + 3 * dp
        if (style == BackArrowStyle.NONE) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.8f * dp
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = (palette.mono and 0xFFFFFF) or (0x8C shl 24)
            canvas.drawCircle(width / 2f, middle, 10 * dp, paint)
            canvas.drawLine(
                width / 2f - 7 * dp,
                middle + 7 * dp,
                width / 2f + 7 * dp,
                middle - 7 * dp,
                paint,
            )
            return
        }
        arrow(canvas, width - 2 * dp, middle, .6f, BackArrowSettings.DEFAULT_SIZE)
    }

    private fun arrow(canvas: Canvas, x: Float, y: Float, unit: Float, size: Int) {
        if (demo.sim.state == BackArrowSim.State.GONE) return
        val fromLeft = screen && left
        demo.sim.fill(frame)
        frame.room = 105f * 100 / size
        frame.twin = demo.twin
        frame.badge = badge
        frame.mirrored = !fromLeft
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(if (fromLeft) unit * dp else -unit * dp, unit * dp)
        renderer.draw(canvas, style, frame, palette, fromLeft != isLayoutRtl)
        canvas.restore()
    }
}
