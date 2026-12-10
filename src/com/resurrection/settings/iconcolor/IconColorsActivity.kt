/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.iconcolor

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.android.settings.R
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.color.MaterialColors
import com.google.android.material.materialswitch.MaterialSwitch
import com.resurrection.settings.ColorPadView
import com.resurrection.settings.HueBarView

/** The status bar icons in the accent or a custom color. Every change applies as it is made. */
class IconColorsActivity : CollapsingToolbarBaseActivity() {

    private class Row(val view: View, val toggle: MaterialSwitch, val bit: Int)

    private lateinit var strips: List<IconStripView>
    private lateinit var custom: View
    private lateinit var hue: HueBarView
    private lateinit var parts: ChipGroup
    private val swatches = ArrayList<View>()
    private val rows = ArrayList<Row>()
    private var onSurface = 0
    private var density = 1f

    private var mode = IconColors.DEFAULT
    private var off = 0
    private var accent = 0
    /** The custom color: the picked one, else the accent until one is. */
    private var color = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.remixer_icon_colors)
        findViewById<View>(R.id.icon_colors_scroll).isNestedScrollingEnabled = false
        setTitle(R.string.icon_colors_title)
        density = resources.displayMetrics.density
        mode = IconColors.mode(this)
        off = IconColors.off(this)
        accent = IconColors.accent(this)
        color = IconColors.custom(this) ?: accent

        val stage = findViewById<View>(R.id.icon_colors_stage)
        onSurface =
            MaterialColors.getColor(stage, com.google.android.material.R.attr.colorOnSurface)
        stage.background =
            round(
                MaterialColors.getColor(
                    stage,
                    com.google.android.material.R.attr.colorSurfaceContainerHigh,
                ),
                26f,
            )
        strips =
            listOf(
                    R.id.icon_colors_wallpaper to IconStripView.WALLPAPER,
                    R.id.icon_colors_app to IconStripView.APP,
                    R.id.icon_colors_lock to IconStripView.LOCK,
                )
                .map { (id, scene) ->
                    findViewById<IconStripView>(id).also {
                        it.scene = scene
                        it.accent = accent
                    }
                }

        val modes = findViewById<ChipGroup>(R.id.icon_colors_modes)
        val inflater = LayoutInflater.from(modes.context)
        MODES.forEachIndexed { value, label ->
            val chip = inflater.inflate(R.layout.remixer_font_chip, modes, false) as Chip
            chip.setText(label)
            chip.id = View.generateViewId()
            chip.tag = value
            modes.addView(chip)
            if (value == mode) modes.check(chip.id)
        }
        modes.setOnCheckedStateChangeListener { group, ids ->
            if (ids.isNotEmpty()) {
                mode = group.findViewById<View>(ids[0]).tag as Int
                IconColors.put(this, IconColors.MODE, mode)
                update()
            }
        }

        custom = findViewById(R.id.icon_colors_custom)
        deck(findViewById(R.id.icon_colors_deck))
        hue = findViewById(R.id.icon_colors_hue)
        hue.setColorFunction { fromHue(it) }
        hue.setOnChangeListener {
            color = fromHue(it)
            update()
        }
        hue.setOnReleaseListener { pick(fromHue(it)) }

        parts = findViewById(R.id.icon_colors_parts)
        PARTS.forEachIndexed { i, label ->
            val bit = PART_BITS[i]
            val chip = inflater.inflate(R.layout.remixer_font_chip, parts, false) as Chip
            chip.setText(label)
            chip.isChecked = off and bit == 0
            chip.setOnCheckedChangeListener { _, checked -> turn(bit, checked) }
            parts.addView(chip)
        }

        val holder = findViewById<LinearLayout>(R.id.icon_colors_rows)
        ROW_BITS.forEachIndexed { i, bit ->
            val view = inflater.inflate(R.layout.remixer_clock_switch_row, holder, false)
            view.findViewById<TextView>(R.id.clock_row_title).setText(ROW_TITLES[i])
            view.findViewById<TextView>(R.id.clock_row_summary).setText(ROW_SUMMARIES[i])
            val toggle = view.findViewById<MaterialSwitch>(R.id.clock_row_switch)
            toggle.isChecked = off and bit == 0
            toggle.setOnCheckedChangeListener { _, checked -> turn(bit, checked) }
            view.setOnClickListener { toggle.toggle() }
            view.accessibilityDelegate =
                object : View.AccessibilityDelegate() {
                    override fun onInitializeAccessibilityNodeInfo(
                        host: View,
                        info: AccessibilityNodeInfo,
                    ) {
                        super.onInitializeAccessibilityNodeInfo(host, info)
                        info.className = Switch::class.java.name
                        info.isCheckable = true
                        info.isChecked = toggle.isChecked
                    }
                }
            holder.addView(view)
            rows.add(Row(view, toggle, bit))
        }
        update()
    }

    private fun deck(grid: GridLayout) {
        val size = Math.round(36 * density)
        val gap = Math.round(5 * density)
        val columns = grid.columnCount
        DECK.forEachIndexed { i, value ->
            val dot = View(this)
            dot.tag = value
            dot.contentDescription = String.format("#%06X", value and 0xFFFFFF)
            dot.setOnClickListener { pick(value) }
            grid.addView(dot, cell(i, columns, size, gap))
            swatches.add(dot)
        }
        val any = ImageView(this)
        any.setImageResource(R.drawable.remixer_ic_add)
        any.imageTintList = ColorStateList.valueOf(Color.WHITE)
        any.scaleType = ImageView.ScaleType.CENTER
        any.background =
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.SWEEP_GRADIENT
                colors = SWEEP
            }
        any.contentDescription = getString(R.string.icon_colors_pick)
        any.setOnClickListener { showPicker() }
        grid.addView(any, cell(DECK.size, columns, size, gap))
    }

    private fun cell(i: Int, columns: Int, size: Int, gap: Int) =
        GridLayout.LayoutParams(
                GridLayout.spec(i / columns),
                GridLayout.spec(i % columns, 1f),
            )
            .apply {
                width = size
                height = size
                setMargins(gap, gap, gap, gap)
                setGravity(Gravity.CENTER)
            }

    private fun turn(bit: Int, on: Boolean) {
        val next = if (on) off and bit.inv() else off or bit
        if (next == off) return
        off = next
        IconColors.put(this, IconColors.OFF, off)
        update()
    }

    private fun pick(value: Int) {
        color = value or OPAQUE
        IconColors.put(this, IconColors.COLOR, color)
        update()
    }

    private fun update() {
        val state = IconColors.State(mode, off, if (mode == IconColors.CUSTOM) color else accent)
        strips.forEach { it.state = state }
        custom.visibility = if (mode == IconColors.CUSTOM) View.VISIBLE else View.GONE
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hue.setValue(hsv[0])
        for (dot in swatches) {
            val value = dot.tag as Int
            val selected = value == color
            dot.background =
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(value)
                    when {
                        selected -> setStroke(Math.round(3 * density), onSurface)
                        Color.luminance(value) > .85f ->
                            setStroke(Math.round(density), 0x33000000)
                    }
                }
            dot.isSelected = selected
        }
        val on = mode != IconColors.DEFAULT
        for (i in 0 until parts.childCount) parts.getChildAt(i).isEnabled = on
        for (row in rows) {
            val enabled =
                on && (row.bit != IconColors.WARNINGS || off and IconColors.BATTERY == 0)
            row.view.isEnabled = enabled
            row.toggle.isEnabled = enabled
            row.view.alpha = if (enabled) 1f else .38f
        }
    }

    /** Any color, on a sheet like the custom accent's. */
    private fun showPicker() {
        val material =
            ContextThemeWrapper(
                this,
                com.google.android.material.R.style.Theme_Material3_DynamicColors_DayNight,
            )
        val dialog =
            BottomSheetDialog(
                material,
                com.google.android.material.R.style.ThemeOverlay_Material3_BottomSheetDialog,
            )
        val view = LayoutInflater.from(dialog.context).inflate(R.layout.remixer_accent_picker, null)
        dialog.setContentView(view)
        dialog.behavior.skipCollapsed = true
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        view.findViewById<TextView>(R.id.picker_summary).setText(R.string.icon_colors_pick_summary)
        view.findViewById<View>(R.id.picker_preview).visibility = View.GONE
        view.findViewById<View>(R.id.picker_hex_box).background =
            round(
                MaterialColors.getColor(
                    view,
                    com.google.android.material.R.attr.colorSurfaceContainerHighest,
                ),
                16f,
            )

        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        val swatch = view.findViewById<View>(R.id.picker_swatch)
        val hex = view.findViewById<EditText>(R.id.picker_hex)
        val pad = view.findViewById<ColorPadView>(R.id.picker_pad)
        val bar = view.findViewById<HueBarView>(R.id.picker_hue)
        val apply = view.findViewById<MaterialButton>(R.id.picker_apply)
        val recent = view.findViewById<LinearLayout>(R.id.picker_recent)
        var writing = false
        fun hexOf() = String.format("#%06X", Color.HSVToColor(hsv) and 0xFFFFFF)
        fun show(writeHex: Boolean) {
            val value = Color.HSVToColor(hsv)
            pad.setColor(hsv[0], hsv[1], hsv[2])
            bar.setValue(hsv[0])
            swatch.background =
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(value)
                    setStroke(Math.round(density), ColorUtils.setAlphaComponent(onSurface, 0x33))
                }
            if (writeHex) {
                writing = true
                hex.setText(hexOf())
                hex.setSelection(hex.length())
                writing = false
            }
            val on =
                if (ColorUtils.calculateContrast(Color.WHITE, value) >=
                        ColorUtils.calculateContrast(Color.BLACK, value)) {
                    Color.WHITE
                } else {
                    Color.BLACK
                }
            apply.backgroundTintList = ColorStateList.valueOf(value)
            apply.setTextColor(on)
            for (i in 0 until recent.childCount) {
                val dot = recent.getChildAt(i)
                dot.background =
                    GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(dot.tag as Int)
                        if (dot.tag as Int == value or OPAQUE) {
                            setStroke(Math.round(3 * density), onSurface)
                        }
                    }
            }
        }
        pad.setOnChangeListener { saturation, value ->
            hsv[1] = saturation
            hsv[2] = value
            show(true)
        }
        bar.setOnChangeListener {
            hsv[0] = it
            show(true)
        }
        hex.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence, a: Int, b: Int, c: Int) {}

                override fun onTextChanged(s: CharSequence, a: Int, b: Int, c: Int) {}

                override fun afterTextChanged(s: Editable) {
                    if (writing) return
                    val text = s.toString().removePrefix("#")
                    if (text.matches(Regex("[0-9a-fA-F]{6}"))) {
                        Color.colorToHSV(Color.parseColor("#$text"), hsv)
                        show(false)
                    }
                }
            }
        )
        view.findViewById<View>(R.id.picker_cancel).setOnClickListener { dialog.dismiss() }
        apply.setOnClickListener {
            dialog.dismiss()
            val value = Color.HSVToColor(hsv) or OPAQUE
            remember(value)
            pick(value)
        }

        val recents = recents()
        if (recents.isEmpty()) {
            view.findViewById<View>(R.id.picker_recent_title).visibility = View.GONE
            recent.visibility = View.GONE
        }
        for (value in recents) {
            val dot = View(view.context)
            dot.layoutParams =
                LinearLayout.LayoutParams(Math.round(40 * density), Math.round(40 * density))
                    .apply { marginEnd = Math.round(10 * density) }
            dot.tag = value
            dot.contentDescription =
                getString(R.string.accent_custom_use, String.format("#%06X", value and 0xFFFFFF))
            dot.setOnClickListener {
                Color.colorToHSV(value, hsv)
                show(true)
            }
            recent.addView(dot)
        }
        show(true)
        dialog.show()
    }

    private fun recents(): List<Int> =
        getSharedPreferences(PREFS, MODE_PRIVATE)
            .getString(KEY_RECENT, "")!!
            .split(",")
            .mapNotNull { it.toIntOrNull() }

    private fun remember(value: Int) {
        val list = (listOf(value) + recents().filter { it != value }).take(MAX_RECENT)
        getSharedPreferences(PREFS, MODE_PRIVATE)
            .edit()
            .putString(KEY_RECENT, list.joinToString(","))
            .apply()
    }

    private fun round(fill: Int, radiusDp: Float) =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radiusDp * density
        }

    companion object {
        private const val OPAQUE = 0xFF000000.toInt()
        private const val PREFS = "remixer_icon_colors"
        private const val KEY_RECENT = "recent"
        private const val MAX_RECENT = 6

        private val MODES =
            intArrayOf(
                R.string.icon_colors_default,
                R.string.icon_colors_accent,
                R.string.icon_colors_custom,
            )
        private val PARTS =
            intArrayOf(
                R.string.icon_colors_clock,
                R.string.icon_colors_notifications,
                R.string.icon_colors_signal,
                R.string.icon_colors_wifi,
                R.string.icon_colors_battery,
                R.string.icon_colors_other,
                R.string.icon_colors_traffic,
            )
        private val PART_BITS =
            intArrayOf(
                IconColors.CLOCK,
                IconColors.NOTIFICATIONS,
                IconColors.SIGNAL,
                IconColors.WIFI,
                IconColors.BATTERY,
                IconColors.OTHER,
                IconColors.TRAFFIC,
            )
        private val ROW_BITS =
            intArrayOf(IconColors.LOCK_SCREEN, IconColors.SHADE_HEADER, IconColors.WARNINGS)
        private val ROW_TITLES =
            intArrayOf(
                R.string.icon_colors_lock,
                R.string.icon_colors_shade,
                R.string.icon_colors_warnings,
            )
        private val ROW_SUMMARIES =
            intArrayOf(
                R.string.icon_colors_lock_summary,
                R.string.icon_colors_shade_summary,
                R.string.icon_colors_warnings_summary,
            )
        private val DECK =
            intArrayOf(
                0xFFFF3B30.toInt(),
                0xFFFF6A00.toInt(),
                0xFFFFC400.toInt(),
                0xFF2FD46B.toInt(),
                0xFF22C3E6.toInt(),
                0xFF3D7BFF.toInt(),
                0xFF8A5CFF.toInt(),
                0xFFFF4FA3.toInt(),
                0xFFFFFFFF.toInt(),
                0xFFB9F2FF.toInt(),
                0xFFC6FF3D.toInt(),
                0xFFFFB300.toInt(),
                0xFF7CF0C0.toInt(),
            )
        private val SWEEP =
            intArrayOf(
                0xFFFF3333.toInt(),
                0xFFFFCC33.toInt(),
                0xFF33DD66.toInt(),
                0xFF33CCFF.toInt(),
                0xFF3366FF.toInt(),
                0xFFCC33FF.toInt(),
                0xFFFF3333.toInt(),
            )

        private fun fromHue(hue: Float) = Color.HSVToColor(floatArrayOf(hue, .8f, 1f))
    }
}
