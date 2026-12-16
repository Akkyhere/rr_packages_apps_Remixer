/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.backarrow

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.PathShape
import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import com.android.settings.R
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import com.android.systemui.rr.backarrow.BackArrowActions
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
import lineageos.providers.LineageSettings
import org.lineageos.internal.util.DeviceKeysConstants.Action

class BackArrowActivity : CollapsingToolbarBaseActivity() {

    private data class State(
        val style: BackArrowStyle,
        val tint: BackArrowTint,
        val size: Int,
        val haptic: Boolean,
        val action: Action,
        val icon: Boolean,
    )

    private class Card(val view: View, val style: BackArrowStyle, val demo: BackArrowDemoView)

    private class ActionCard(val view: View, val action: Action, val icon: ImageView)

    private lateinit var ui: ChargingUi
    private lateinit var stage: BackArrowDemoView
    private lateinit var name: TextView
    private lateinit var tag: TextView
    private lateinit var apply: MaterialButton
    private val cards = ArrayList<Card>()
    private val actionCards = ArrayList<ActionCard>()
    private lateinit var actionValue: TextView
    private lateinit var iconSwitch: MaterialSwitch
    private var surface = 0

    private var style = BackArrowStyle.STOCK
    private var tint = BackArrowTint.AUTO
    private var size = BackArrowSettings.DEFAULT_SIZE
    private var haptic = true
    private var action = Action.VOLUME_PANEL
    private var showIcon = true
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

        findViewById<View>(R.id.back_arrow_long).visibility =
            if (gestures(this)) View.VISIBLE else View.GONE
        actionValue = findViewById(R.id.back_arrow_long_value)
        actions()
        val iconRow = findViewById<View>(R.id.back_arrow_long_icon_row)
        iconSwitch = findViewById(R.id.back_arrow_long_icon)
        iconRow.background = ui.shape(surface, 0, 20f, 0f)
        iconRow.setOnClickListener {
            showIcon = !showIcon
            update()
        }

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

    private fun actions() {
        val groups = findViewById<LinearLayout>(R.id.back_arrow_long_groups)
        val inflater = LayoutInflater.from(groups.context)
        val gap = Math.round(4 * ui.density)
        val glyph = Math.round(18 * ui.density)
        val muted =
            MaterialColors.getColor(groups, com.google.android.material.R.attr.colorOnSurfaceVariant)
        for ((title, entries) in ACTIONS) {
            val header = TextView(groups.context)
            header.setText(title)
            header.setTextColor(muted)
            header.textSize = 13f
            val headerParams =
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
            headerParams.topMargin = Math.round(12 * ui.density)
            groups.addView(header, headerParams)
            val grid = GridLayout(groups.context)
            grid.columnCount = 2
            groups.addView(
                grid,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
            entries.forEachIndexed { i, (entry, name) ->
                val card = inflater.inflate(R.layout.remixer_back_arrow_action, grid, false)
                card.layoutParams = cell(i, gap)
                val icon = card.findViewById<ImageView>(R.id.back_arrow_action_icon)
                val shape = ShapeDrawable(PathShape(BackArrowActions.icon(entry.ordinal) ?: none, 24f, 24f))
                shape.intrinsicWidth = glyph
                shape.intrinsicHeight = glyph
                icon.setImageDrawable(shape)
                card.findViewById<TextView>(R.id.back_arrow_action_name).setText(name)
                card.contentDescription = getString(name)
                card.setOnClickListener {
                    action = entry
                    update()
                }
                grid.addView(card)
                actionCards.add(ActionCard(card, entry, icon))
            }
            if (entries.size == 1) {
                val space = Space(grid.context)
                space.layoutParams = cell(1, gap)
                grid.addView(space)
            }
        }
    }

    private fun cell(index: Int, gap: Int): GridLayout.LayoutParams {
        val params =
            GridLayout.LayoutParams(GridLayout.spec(index / 2), GridLayout.spec(index % 2, 1f))
        params.width = 0
        params.setMargins(gap, gap, gap, gap)
        return params
    }

    private fun label(entry: Action): Int =
        ACTIONS.flatMap { it.second }.firstOrNull { it.first == entry }?.second
            ?: R.string.back_arrow_action_nothing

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
        actionValue.setText(label(action))
        val onSurface =
            MaterialColors.getColor(actionValue, com.google.android.material.R.attr.colorOnSurface)
        val chip =
            MaterialColors.getColor(
                actionValue,
                com.google.android.material.R.attr.colorSurfaceContainerHighest,
            )
        for (card in actionCards) {
            val picked = card.action == action
            card.view.background =
                if (picked) ui.shape(on, ui.accent, 18f, 2f) else ui.shape(surface, 0, 18f, 0f)
            card.view.isSelected = picked
            card.icon.background = ui.shape(if (picked) ui.accent else chip, 0, 16f, 0f)
            card.icon.imageTintList = ColorStateList.valueOf(if (picked) INK else onSurface)
        }
        iconSwitch.isChecked = showIcon
        stage.longSwipe = action != Action.NOTHING
        stage.badge = if (showIcon) BackArrowActions.icon(action.ordinal) else null
        val pending = state() != applied
        apply.isEnabled = pending
        apply.setText(if (pending) R.string.charging_apply else R.string.charging_applied)
    }

    private fun state() = State(style, tint, size, haptic, action, showIcon)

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
        action =
            Action.fromIntSafe(
                LineageSettings.System.getIntForUser(
                    contentResolver,
                    LineageSettings.System.KEY_EDGE_LONG_SWIPE_ACTION,
                    Action.VOLUME_PANEL.ordinal,
                    UserHandle.USER_CURRENT,
                )
            )
        showIcon =
            Settings.System.getIntForUser(
                contentResolver,
                BackArrowSettings.LONG_SWIPE_ICON,
                1,
                UserHandle.USER_CURRENT,
            ) != 0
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
        if (state.action != applied.action) {
            LineageSettings.System.putIntForUser(
                contentResolver,
                LineageSettings.System.KEY_EDGE_LONG_SWIPE_ACTION,
                state.action.ordinal,
                user,
            )
        }
        if (state.icon != applied.icon) {
            Settings.System.putIntForUser(
                contentResolver,
                BackArrowSettings.LONG_SWIPE_ICON,
                if (state.icon) 1 else 0,
                user,
            )
        }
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
        private const val INK = 0xFF2B0710.toInt()
        private const val NONE =
            "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zM4 12c0-4.42 " +
                "3.58-8 8-8 1.85 0 3.55.63 4.9 1.69L5.69 16.9A7.9 7.9 0 0 1 4 12zm8 8c-1.85 " +
                "0-3.55-.63-4.9-1.69L18.31 7.1A7.9 7.9 0 0 1 20 12c0 4.42-3.58 8-8 8z"

        private val none by lazy { PathParser.createPathFromPathData(NONE) }

        private val ACTIONS =
            listOf(
                R.string.back_arrow_long_panels to
                    listOf(
                        Action.VOLUME_PANEL to R.string.back_arrow_action_volume,
                        Action.NOTIFICATIONS to R.string.back_arrow_action_notifications,
                        Action.QS_PANEL to R.string.back_arrow_action_qs,
                        Action.CLEAR_ALL_NOTIFICATIONS to R.string.back_arrow_action_clear,
                        Action.APP_SWITCH to R.string.back_arrow_action_recents,
                    ),
                R.string.back_arrow_long_tools to
                    listOf(
                        Action.SCREENSHOT to R.string.back_arrow_action_screenshot,
                        Action.PARTIAL_SCREENSHOT to R.string.back_arrow_action_partial,
                        Action.TORCH to R.string.back_arrow_action_torch,
                        Action.PLAY_PAUSE_MUSIC to R.string.back_arrow_action_play,
                        Action.CYCLE_RINGER_MODE to R.string.back_arrow_action_ringer,
                        Action.SLEEP to R.string.back_arrow_action_sleep,
                    ),
                R.string.back_arrow_long_apps to
                    listOf(
                        Action.SEARCH to R.string.back_arrow_action_assistant,
                        Action.VOICE_SEARCH to R.string.back_arrow_action_voice,
                        Action.IN_APP_SEARCH to R.string.back_arrow_action_search,
                        Action.LAUNCH_CAMERA to R.string.back_arrow_action_camera,
                        Action.LAST_APP to R.string.back_arrow_action_last_app,
                        Action.SPLIT_SCREEN to R.string.back_arrow_action_split,
                        Action.KILL_APP to R.string.back_arrow_action_kill,
                        Action.MENU to R.string.back_arrow_action_menu,
                    ),
                R.string.back_arrow_long_off to
                    listOf(Action.NOTHING to R.string.back_arrow_action_nothing),
            )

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
