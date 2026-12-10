/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.backarrow

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.GridLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.android.settings.R
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import com.android.systemui.rr.backarrow.BackArrowSettings
import com.android.systemui.rr.backarrow.BackArrowStyle
import com.android.systemui.rr.backarrow.BackArrowTint
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.color.MaterialColors
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.resurrection.settings.charging.ChargingUi

class BackArrowActivity : CollapsingToolbarBaseActivity() {

    private data class State(
        val style: BackArrowStyle,
        val tint: BackArrowTint,
        val size: Int,
        val haptic: Boolean,
    )

    private class Card(val view: View, val style: BackArrowStyle, val demo: BackArrowDemoView)

    private lateinit var ui: ChargingUi
    private lateinit var stage: BackArrowDemoView
    private lateinit var name: TextView
    private lateinit var tag: TextView
    private lateinit var apply: MaterialButton
    private val cards = ArrayList<Card>()
    private var surface = 0

    private var style = BackArrowStyle.STOCK
    private var tint = BackArrowTint.AUTO
    private var size = BackArrowSettings.DEFAULT_SIZE
    private var haptic = true
    private lateinit var applied: State

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.remixer_back_arrow)
        findViewById<View>(R.id.back_arrow_scroll).isNestedScrollingEnabled = false
        setTitle(R.string.back_arrow_title)
        ui = ChargingUi(this)
        read()

        val stageFrame = findViewById<View>(R.id.back_arrow_stage)
        stageFrame.background = ui.stage()
        stageFrame.clipToOutline = true
        stage = findViewById(R.id.back_arrow_demo)
        stage.screen = true
        stage.emptyLabel = getString(R.string.back_arrow_none_stage)
        stage.script(3, .2f, 2.6f, 1.9f)
        name = findViewById(R.id.back_arrow_name)
        tag = findViewById(R.id.back_arrow_tag)
        surface =
            MaterialColors.getColor(
                stageFrame,
                com.google.android.material.R.attr.colorSurfaceContainerHigh,
            )

        deck()
        chips(R.id.back_arrow_sides, listOf(true, false), SIDES, false) { stage.left = it }
        findViewById<Chip>(R.id.back_arrow_slow).setOnCheckedChangeListener { _, checked ->
            stage.slow = checked
        }
        chips(R.id.back_arrow_tints, BackArrowTint.entries, TINTS, tint) {
            tint = it
            update()
        }

        val slider = findViewById<Slider>(R.id.back_arrow_size)
        slider.value = size.toFloat()
        slider.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                size = Math.round(value)
                update()
            }
        }

        val hapticRow = findViewById<View>(R.id.back_arrow_haptic_row)
        val hapticSwitch = findViewById<MaterialSwitch>(R.id.back_arrow_haptic)
        hapticRow.background = ui.shape(surface, 0, 20f, 0f)
        hapticSwitch.isChecked = haptic
        hapticRow.setOnClickListener {
            haptic = !haptic
            hapticSwitch.isChecked = haptic
            update()
        }

        findViewById<View>(R.id.back_arrow_buttons).visibility =
            if (gestures(this)) View.GONE else View.VISIBLE

        apply = findViewById(R.id.back_arrow_apply)
        apply.setOnClickListener {
            write()
            update()
        }
        update()
    }

    private fun deck() {
        val grid = findViewById<GridLayout>(R.id.back_arrow_deck)
        val inflater = LayoutInflater.from(grid.context)
        val gap = Math.round(4 * ui.density)
        val night =
            resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
        BackArrowStyle.entries.forEachIndexed { i, entry ->
            val card = inflater.inflate(R.layout.remixer_back_arrow_card, grid, false)
            val params =
                GridLayout.LayoutParams(
                    GridLayout.spec(i / COLUMNS),
                    GridLayout.spec(i % COLUMNS, 1f),
                )
            params.width = 0
            params.setMargins(gap, gap, gap, gap)
            card.layoutParams = params
            val demo = card.findViewById<BackArrowDemoView>(R.id.back_arrow_card_demo)
            demo.dark = night
            demo.style = entry
            demo.script(0, i * 1.36f % 3.4f, 3.4f, 2.75f)
            card.findViewById<TextView>(R.id.back_arrow_card_name).setText(NAMES[i])
            card.setOnClickListener {
                style = entry
                update()
            }
            grid.addView(card)
            cards.add(Card(card, entry, demo))
        }
    }

    private fun <T> chips(
        id: Int,
        values: List<T>,
        labels: IntArray,
        selected: T,
        onPick: (T) -> Unit,
    ) {
        val group = findViewById<ChipGroup>(id)
        val inflater = LayoutInflater.from(group.context)
        values.forEachIndexed { i, value ->
            val chip = inflater.inflate(R.layout.remixer_font_chip, group, false) as Chip
            chip.setText(labels[i])
            chip.id = View.generateViewId()
            chip.tag = value
            group.addView(chip)
            if (value == selected) group.check(chip.id)
        }
        group.setOnCheckedStateChangeListener { g, ids ->
            if (ids.isNotEmpty()) {
                @Suppress("UNCHECKED_CAST") onPick(g.findViewById<View>(ids[0]).tag as T)
            }
        }
    }

    private fun update() {
        name.setText(NAMES[style.ordinal])
        tag.setText(TAGS[style.ordinal])
        stage.style = style
        stage.tint = tint
        stage.size = size
        val on = ColorUtils.setAlphaComponent(ui.glow, 0x52)
        for (card in cards) {
            card.view.background =
                if (card.style == style) {
                    ui.shape(on, ui.accent, 20f, 2f)
                } else {
                    ui.shape(surface, 0, 20f, 0f)
                }
            card.demo.tint = tint
        }
        val pending = state() != applied
        apply.isEnabled = pending
        apply.setText(if (pending) R.string.charging_apply else R.string.charging_applied)
    }

    private fun state() = State(style, tint, size, haptic)

    private fun read() {
        style = current(this)
        tint = BackArrowTint.of(get(this, BackArrowSettings.TINT))
        val stored =
            Settings.System.getIntForUser(
                contentResolver,
                BackArrowSettings.SIZE,
                BackArrowSettings.DEFAULT_SIZE,
                UserHandle.USER_CURRENT,
            )
        size = BackArrowSettings.size(Math.round(stored / STEP) * STEP.toInt())
        haptic = secure(this, HAPTIC)
        applied = state()
    }

    private fun write() {
        val state = state()
        val user = UserHandle.USER_CURRENT
        put(BackArrowSettings.STYLE, state.style.id)
        put(BackArrowSettings.TINT, state.tint.id)
        Settings.System.putIntForUser(contentResolver, BackArrowSettings.SIZE, state.size, user)
        Settings.Secure.putIntForUser(
            contentResolver,
            ARROW,
            if (state.style == BackArrowStyle.NONE) 0 else 1,
            user,
        )
        Settings.Secure.putIntForUser(contentResolver, HAPTIC, if (state.haptic) 1 else 0, user)
        applied = state
    }

    private fun put(key: String, value: String) {
        Settings.System.putStringForUser(contentResolver, key, value, UserHandle.USER_CURRENT)
    }

    companion object {
        private const val COLUMNS = 4
        private const val STEP = 5f
        private const val ARROW = "back_gesture_arrow"
        private const val HAPTIC = "back_gesture_haptic"
        private const val GESTURAL = 2

        private val NAMES =
            intArrayOf(
                R.string.back_arrow_stock,
                R.string.back_arrow_classic,
                R.string.back_arrow_ring,
                R.string.back_arrow_wave,
                R.string.back_arrow_glass,
                R.string.back_arrow_neon,
                R.string.back_arrow_arrow,
                R.string.back_arrow_wedge,
                R.string.back_arrow_dots,
                R.string.back_arrow_none,
            )
        private val TAGS =
            intArrayOf(
                R.string.back_arrow_stock_tag,
                R.string.back_arrow_classic_tag,
                R.string.back_arrow_ring_tag,
                R.string.back_arrow_wave_tag,
                R.string.back_arrow_glass_tag,
                R.string.back_arrow_neon_tag,
                R.string.back_arrow_arrow_tag,
                R.string.back_arrow_wedge_tag,
                R.string.back_arrow_dots_tag,
                R.string.back_arrow_none_tag,
            )
        private val SIDES = intArrayOf(R.string.back_arrow_left, R.string.back_arrow_right)
        private val TINTS =
            intArrayOf(
                R.string.back_arrow_tint_auto,
                R.string.back_arrow_tint_theme,
                R.string.back_arrow_tint_mono,
                R.string.back_arrow_tint_rr,
            )

        private fun get(context: Context, key: String): String? =
            Settings.System.getStringForUser(context.contentResolver, key, UserHandle.USER_CURRENT)

        private fun secure(context: Context, key: String): Boolean =
            Settings.Secure.getIntForUser(
                context.contentResolver,
                key,
                1,
                UserHandle.USER_CURRENT,
            ) != 0

        private fun current(context: Context): BackArrowStyle {
            if (!secure(context, ARROW)) return BackArrowStyle.NONE
            val style = BackArrowStyle.of(get(context, BackArrowSettings.STYLE))
            return if (style == BackArrowStyle.NONE) BackArrowStyle.STOCK else style
        }

        private fun gestures(context: Context): Boolean =
            context.resources.getInteger(
                com.android.internal.R.integer.config_navBarInteractionMode
            ) == GESTURAL

        @JvmStatic
        fun currentName(context: Context): String =
            context.getString(
                if (gestures(context)) {
                    NAMES[current(context).ordinal]
                } else {
                    R.string.back_arrow_buttons
                }
            )
    }
}
