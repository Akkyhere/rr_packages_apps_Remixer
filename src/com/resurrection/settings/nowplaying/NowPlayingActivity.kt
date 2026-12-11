/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.nowplaying

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ImageSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.android.settings.R
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import com.android.systemui.rr.island.render.IslandPreviewView
import com.android.systemui.rr.island.render.NowPlayingIcons
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.materialswitch.MaterialSwitch
import com.resurrection.settings.charging.ChargingUi

class NowPlayingActivity : CollapsingToolbarBaseActivity() {

    private class Card(val view: View, val style: Int)

    private lateinit var ui: ChargingUi
    private lateinit var island: IslandPreviewView
    private lateinit var line: TextView
    private lateinit var islandSwitch: MaterialSwitch
    private lateinit var apply: MaterialButton
    private lateinit var cover: Bitmap
    private val cards = ArrayList<Card>()
    private var surface = 0
    private var style = NowPlayingIcons.PIXEL
    private var follows = false
    private var appliedStyle = NowPlayingIcons.PIXEL
    private var appliedFollows = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.remixer_now_playing)
        findViewById<View>(R.id.now_playing_scroll).isNestedScrollingEnabled = false
        setTitle(R.string.now_playing_title)
        ui = ChargingUi(this)
        style = NowPlayingIcons.style(this)
        follows = NowPlayingIcons.islandFollows(this)
        appliedStyle = style
        appliedFollows = follows
        cover = sampleCover(dp(48f))

        val stage = findViewById<View>(R.id.now_playing_stage)
        stage.background = ui.stage()
        stage.clipToOutline = true
        surface = MaterialColors.getColor(stage,
            com.google.android.material.R.attr.colorSurfaceContainerHigh)
        island = findViewById(R.id.now_playing_island)
        island.setStatusBar(false)
        island.setAccent(getColor(android.R.color.system_accent1_400))
        island.setLook(get(LOOK, 0))
        island.setRim(get(RIM, 0))
        island.setSize(get(PILL, 100), get(LENS, 100))
        line = findViewById(R.id.now_playing_line)

        deck()
        val row = findViewById<View>(R.id.now_playing_island_row)
        islandSwitch = findViewById(R.id.now_playing_island_switch)
        row.background = ui.shape(surface, 0, 20f, 0f)
        row.setOnClickListener {
            follows = !follows
            update()
        }

        apply = findViewById(R.id.now_playing_apply)
        apply.setOnClickListener {
            put(NowPlayingIcons.SETTING, style)
            put(NowPlayingIcons.ISLAND_SETTING, if (follows) 1 else 0)
            appliedStyle = style
            appliedFollows = follows
            update()
        }
        update()
    }

    private fun deck() {
        val deck = findViewById<LinearLayout>(R.id.now_playing_deck)
        val text = MaterialColors.getColor(deck, com.google.android.material.R.attr.colorOnSurface)
        val muted = MaterialColors.getColor(deck,
            com.google.android.material.R.attr.colorOnSurfaceVariant)
        val well = MaterialColors.getColor(deck,
            com.google.android.material.R.attr.colorSurfaceContainerHighest)
        for (entry in NowPlayingIcons.PIXEL..NowPlayingIcons.ART) {
            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.gravity = Gravity.CENTER
            card.isClickable = true
            card.isFocusable = true
            card.contentDescription = getString(NAMES[entry])
            val art = entry == NowPlayingIcons.ART
            val holder = FrameLayout(this)
            if (!art) holder.background = ui.shape(well, 0, 20f, 0f)
            val icon = ImageView(this)
            icon.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            if (art) {
                icon.setImageDrawable(NowPlayingIcons.cover(cover, dp(40f), dp(10f).toFloat()))
            } else {
                icon.setImageDrawable(NowPlayingIcons.glyph(entry, dp(22f)).apply { setTint(text) })
            }
            holder.addView(icon, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
            card.addView(holder, LinearLayout.LayoutParams(dp(40f), dp(40f)))
            card.addView(label(getString(NAMES[entry]), 13f, text, true),
                LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(6f) })
            card.addView(label(getString(TAGS[entry]), 11f, muted, false))
            card.setOnClickListener {
                style = entry
                update()
            }
            val params = LinearLayout.LayoutParams(0, -1, 1f)
            if (entry != NowPlayingIcons.PIXEL) params.marginStart = dp(10f)
            deck.addView(card, params)
            cards.add(Card(card, entry))
        }
    }

    private fun label(value: String, sp: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setTextColor(color)
        isSingleLine = true
        if (bold) typeface = android.graphics.Typeface.create("sans-serif-medium",
            android.graphics.Typeface.NORMAL)
    }

    private fun update() {
        val on = ColorUtils.setAlphaComponent(ui.glow, 0x52)
        for (card in cards) {
            val chosen = card.style == style
            card.view.isSelected = chosen
            card.view.background =
                if (chosen) ui.shape(on, ui.accent, 20f, 2f) else ui.shape(surface, 0, 20f, 0f)
        }
        islandSwitch.isChecked = follows

        val lineIcon = if (style == NowPlayingIcons.ART) {
            NowPlayingIcons.cover(cover, dp(18f), dp(18f) * 0.22f)
        } else {
            NowPlayingIcons.glyph(style, dp(16f)).apply { setTint(Color.WHITE) }
        }
        lineIcon.setBounds(0, 0, lineIcon.intrinsicWidth, lineIcon.intrinsicHeight)
        val sample = SpannableStringBuilder("  ")
        sample.setSpan(ImageSpan(lineIcon, ImageSpan.ALIGN_CENTER), 0, 1,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sample.append("$SONG \u2022 $ARTIST")
        line.text = sample

        val islandCover = if (!follows || style == NowPlayingIcons.ART) cover else null
        val islandIcon: Drawable? =
            if (islandCover == null) NowPlayingIcons.glyph(style, dp(24f)) else null
        island.setFace(NowPlayingIcons.face(KEY, NowPlayingIcons.COLOR, SONG, null, islandCover,
            islandIcon))

        val pending = style != appliedStyle || follows != appliedFollows
        apply.isEnabled = pending
        apply.setText(if (pending) R.string.charging_apply else R.string.charging_applied)
    }

    private fun sampleCover(size: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val u = size / 48f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(TEAL)
        paint.color = ORANGE
        canvas.drawCircle(31 * u, 18 * u, 10 * u, paint)
        paint.color = CREAM
        canvas.drawRect(0f, 32 * u, size.toFloat(), size.toFloat(), paint)
        paint.color = TEAL
        canvas.drawRect(0f, 36 * u, size.toFloat(), 39 * u, paint)
        return bitmap
    }

    private fun dp(value: Float) = Math.round(value * ui.density)

    private fun get(key: String, def: Int) =
        Settings.System.getIntForUser(contentResolver, key, def, UserHandle.USER_CURRENT)

    private fun put(key: String, value: Int) {
        Settings.System.putIntForUser(contentResolver, key, value, UserHandle.USER_CURRENT)
    }

    companion object {
        private const val ASI = "com.google.android.as"
        private const val KEY = "nowplaying"
        private const val SONG = "Midnight City"
        private const val ARTIST = "M83"
        private const val LOOK = "rr_island_look"
        private const val RIM = "rr_island_rim"
        private const val PILL = "rr_island_pill"
        private const val LENS = "rr_island_lens"
        private const val TEAL = 0xFF0E3B43.toInt()
        private const val ORANGE = 0xFFF5A524.toInt()
        private const val CREAM = 0xFFE9D8B4.toInt()

        private val NAMES = intArrayOf(
            R.string.remixer_now_playing_pixel,
            R.string.remixer_now_playing_classic,
            R.string.remixer_now_playing_art,
        )
        private val TAGS = intArrayOf(
            R.string.remixer_now_playing_pixel_tag,
            R.string.remixer_now_playing_classic_tag,
            R.string.remixer_now_playing_art_tag,
        )

        @JvmStatic
        fun isAvailable(context: Context): Boolean = try {
            context.packageManager.getApplicationInfo(ASI, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }

        @JvmStatic
        fun currentName(context: Context): String =
            context.getString(NAMES[NowPlayingIcons.style(context)])
    }
}
