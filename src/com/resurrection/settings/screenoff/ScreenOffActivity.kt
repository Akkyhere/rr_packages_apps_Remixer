/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.screenoff

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.hardware.display.AmbientDisplayConfiguration
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.UserHandle
import android.provider.Settings
import android.view.Choreographer
import android.view.LayoutInflater
import android.view.PixelCopy
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import com.android.internal.rr.ScreenOffShaders
import com.android.settings.R
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import com.android.settingslib.utils.ThreadUtils
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.color.MaterialColors
import com.google.android.material.materialswitch.MaterialSwitch
import com.resurrection.settings.charging.ChargingUi
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class ScreenOffActivity : CollapsingToolbarBaseActivity(), Choreographer.FrameCallback {

    private data class State(
        val style: Int,
        val shuffle: Boolean,
        val speed: Int,
        val aod: Boolean,
    )

    private class Card(val style: Int, val frame: View, val image: ImageView, val name: TextView)

    private lateinit var ui: ChargingUi
    private lateinit var gl: ScreenOffGl
    private lateinit var name: TextView
    private lateinit var summary: TextView
    private lateinit var mini: TextureView
    private lateinit var tryIt: MaterialButton
    private lateinit var rrDeck: GridLayout
    private lateinit var otherDeck: GridLayout
    private lateinit var shuffleSwitch: MaterialSwitch
    private lateinit var aodSwitch: MaterialSwitch
    private lateinit var apply: MaterialButton
    private lateinit var applied: State
    private val handler = Handler(Looper.getMainLooper())
    private val chips = ArrayList<TextView>()
    private val cards = ArrayList<Card>()
    private val back =
        object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                endFull()
            }
        }
    private var surface = 0
    private var onSurface = 0
    private var onSurfaceVariant = 0

    private var style = 0
    private var showing = 0
    private var shuffle = false
    private var speed = 100
    private var aod = true

    private var sceneWidth = 0
    private var sceneHeight = 0
    private var buttonY = DEFAULT_BUTTON_Y
    private var sceneReady = false
    private var resumed = false
    private var posted = false
    private var still = false

    private var phase = HOLD
    private var since = 0L
    private var drawn = -1f
    private var seed = THUMB_SEED

    private var full: TextureView? = null
    private var capturing = false
    private var fullReady = false
    private var fullStyle = 0
    private var fullPhase = HOLD
    private var fullSince = 0L
    private var fullDrawn = -1f
    private var fullSeed = THUMB_SEED
    private var fullX = 1f
    private var fullY = DEFAULT_BUTTON_Y

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.remixer_screen_off)
        findViewById<View>(R.id.screen_off_scroll).isNestedScrollingEnabled = false
        setTitle(R.string.screen_off_title)
        ui = ChargingUi(this)
        gl = ScreenOffGl(this)
        read()

        val stage = findViewById<View>(R.id.screen_off_stage)
        stage.background = ui.stage()
        stage.clipToOutline = true
        surface =
            MaterialColors.getColor(
                stage,
                com.google.android.material.R.attr.colorSurfaceContainerHigh,
            )
        onSurface =
            MaterialColors.getColor(stage, com.google.android.material.R.attr.colorOnSurface)
        onSurfaceVariant =
            MaterialColors.getColor(stage, com.google.android.material.R.attr.colorOnSurfaceVariant)
        name = findViewById(R.id.screen_off_name)
        summary = findViewById(R.id.screen_off_summary)

        phone()
        speeds()
        tryIt = findViewById(R.id.screen_off_try)
        tryIt.strokeColor = ColorStateList.valueOf(ui.accent)
        tryIt.setTextColor(ui.accent)
        tryIt.setOnClickListener { tryFull() }

        rrDeck = findViewById(R.id.screen_off_deck_rr)
        otherDeck = findViewById(R.id.screen_off_deck_other)
        val blank = Bitmap.createBitmap(sceneWidth, sceneHeight, Bitmap.Config.ALPHA_8)
        deck(rrDeck, RR, blank)
        deck(otherDeck, OTHER, blank)
        val tabs = findViewById<MaterialButtonToggleGroup>(R.id.screen_off_tabs)
        val other = style > 0 && style < UpstreamShaders.COUNT
        tabs.check(if (other) R.id.screen_off_tab_other else R.id.screen_off_tab_rr)
        tab(!other)
        tabs.addOnButtonCheckedListener { _, id, checked ->
            if (checked) tab(id == R.id.screen_off_tab_rr)
        }

        val shuffleRow = findViewById<View>(R.id.screen_off_shuffle_row)
        shuffleSwitch = findViewById(R.id.screen_off_shuffle)
        shuffleRow.background = ui.shape(surface, 0, 20f, 0f)
        shuffleRow.setOnClickListener {
            shuffle = !shuffle
            showing = style
            update()
            restart()
        }
        val aodRow = findViewById<View>(R.id.screen_off_aod_row)
        aodSwitch = findViewById(R.id.screen_off_aod)
        aodRow.background = ui.shape(surface, 0, 20f, 0f)
        aodRow.visibility =
            if (AmbientDisplayConfiguration(this).alwaysOnAvailable()) View.VISIBLE else View.GONE
        aodRow.setOnClickListener {
            aod = !aod
            update()
        }

        apply = findViewById(R.id.screen_off_apply)
        apply.setOnClickListener {
            write()
            update()
        }
        onBackPressedDispatcher.addCallback(this, back)
        update()
        scene()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        still = !ValueAnimator.areAnimatorsEnabled()
        update()
        restart()
    }

    override fun onPause() {
        super.onPause()
        resumed = false
        posted = false
        Choreographer.getInstance().removeFrameCallback(this)
        endFull()
    }

    override fun onDestroy() {
        super.onDestroy()
        gl.release()
    }

    override fun doFrame(frameTimeNanos: Long) {
        posted = false
        if (!resumed) return
        val now = frameTimeNanos / 1_000_000L
        val overlay = full
        if (overlay != null) {
            stepFull(overlay, now)
        } else if (sceneReady) {
            stepMini(now)
        }
        if (!still || full != null) schedule()
    }

    private fun phone() {
        val bounds = windowManager.maximumWindowMetrics.bounds
        val shorter = min(bounds.width(), bounds.height())
        val longer = max(bounds.width(), bounds.height())
        val aspect = (longer.toFloat() / max(1, shorter)).coerceIn(1.2f, 2.4f)
        val screen = findViewById<View>(R.id.screen_off_screen)
        screen.layoutParams.height = Math.round(PHONE_DP * ui.density * aspect)
        screen.background = ui.shape(Color.BLACK, 0, 13f, 0f)
        screen.clipToOutline = true
        findViewById<View>(R.id.screen_off_phone).background =
            ui.shape(0xFF0D090A.toInt(), 0x40FFFFFF, 16f, 1f)
        mini = findViewById(R.id.screen_off_mini)
        mini.isOpaque = false
        mini.surfaceTextureListener = Feed(ScreenOffGl.MINI)
        sceneWidth = Math.round(SCENE_DP * ui.density)
        sceneHeight = Math.round(sceneWidth * aspect)

        val sideways = rotation() == Surface.ROTATION_90 || rotation() == Surface.ROTATION_270
        val natural = if (sideways) bounds.width() else bounds.height()
        try {
            val res = packageManager.getResourcesForApplication(SYSTEM_UI)
            val id = res.getIdentifier(BUTTON_DIMEN, "dimen", SYSTEM_UI)
            var panel = 0
            for (mode in display.supportedModes) {
                panel = max(panel, max(mode.physicalWidth, mode.physicalHeight))
            }
            val scale = if (panel <= 0 || longer >= panel) 1f else longer.toFloat() / panel
            val y = if (id != 0) res.getDimension(id) * scale else 0f
            if (y > natural * 0.05f && y < natural * 0.95f) buttonY = y / natural
        } catch (e: Exception) {
            buttonY = DEFAULT_BUTTON_Y
        }
    }

    private fun rotation(): Int = display.rotation

    private fun speeds() {
        val row = findViewById<LinearLayout>(R.id.screen_off_speeds)
        val gap = Math.round(6 * ui.density)
        SPEEDS.forEachIndexed { i, value ->
            val chip = ui.chip(row.context, getString(SPEED_NAMES[i]), true)
            val params = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            if (i < SPEEDS.size - 1) params.marginEnd = gap
            chip.layoutParams = params
            chip.setPadding(0, 0, 0, 0)
            chip.setOnClickListener {
                speed = value
                update()
                restart()
            }
            row.addView(chip)
            chips.add(chip)
        }
    }

    private fun deck(grid: GridLayout, styles: IntArray, blank: Bitmap) {
        val inflater = LayoutInflater.from(grid.context)
        val gap = Math.round(2 * ui.density)
        styles.forEachIndexed { i, id ->
            val view = inflater.inflate(R.layout.remixer_screen_off_card, grid, false)
            val params =
                GridLayout.LayoutParams(
                    GridLayout.spec(i / COLUMNS),
                    GridLayout.spec(i % COLUMNS, 1f),
                )
            params.width = 0
            params.setMargins(gap, gap, gap, gap)
            view.layoutParams = params
            val image = view.findViewById<ImageView>(R.id.screen_off_card_image)
            image.background = ui.shape(surface, 0, 12f, 0f)
            image.clipToOutline = true
            image.setImageBitmap(blank)
            val label = view.findViewById<TextView>(R.id.screen_off_card_name)
            label.setText(NAMES[index(id)])
            view.setOnClickListener {
                style = id
                showing = id
                shuffle = false
                update()
                restart()
            }
            grid.addView(view)
            cards.add(Card(id, view.findViewById(R.id.screen_off_card_frame), image, label))
        }
    }

    private fun tab(rr: Boolean) {
        rrDeck.visibility = if (rr) View.VISIBLE else View.GONE
        otherDeck.visibility = if (rr) View.GONE else View.VISIBLE
    }

    private fun scene() {
        val app = applicationContext
        val width = sceneWidth
        val height = sceneHeight
        val top = ui.glow
        val bottom = ui.deep
        ThreadUtils.postOnBackgroundThread(
            Runnable {
                val scene = ScreenOffScene.build(app, width, height, top, bottom)
                handler.post {
                    if (isDestroyed) {
                        scene.recycle()
                    } else {
                        gl.source(ScreenOffGl.SCENE, scene, true)
                        sceneReady = true
                        phase = WAKE
                        since = SystemClock.uptimeMillis()
                        drawn = -1f
                        stepMini(since)
                        thumbnails()
                        schedule()
                    }
                }
            }
        )
    }

    private fun thumbnails() {
        val first = if (rrDeck.visibility == View.VISIBLE) RR else OTHER
        val second = if (first === RR) OTHER else RR
        val frames =
            (first.asList() + second.asList()).map { id ->
                ScreenOffGl.Frame(
                    ScreenOffGl.SCENE,
                    id,
                    MOMENTS[index(id)],
                    THUMB_SEED,
                    1f,
                    buttonY,
                )
            }
        gl.thumbnails(frames, sceneWidth, sceneHeight) { frame, bitmap ->
            if (!isDestroyed) {
                cards.firstOrNull { it.style == frame.style }?.image?.setImageBitmap(bitmap)
            }
        }
    }

    private fun update() {
        val at = index(showing)
        name.setText(NAMES[at])
        summary.setText(if (still) R.string.qs_motion_paused_animations else SUMMARIES[at])
        chips.forEachIndexed { i, chip -> ui.setStageChip(chip, SPEEDS[i] == speed) }
        for (card in cards) {
            val on = card.style == showing
            card.frame.background =
                if (on) ui.shape(Color.TRANSPARENT, ui.accent, 16f, 2f) else null
            card.name.setTextColor(if (on) onSurface else onSurfaceVariant)
        }
        tryIt.isEnabled = !still
        shuffleSwitch.isChecked = shuffle
        aodSwitch.isChecked = aod
        val pending = state() != applied
        apply.isEnabled = pending
        apply.setText(if (pending) R.string.charging_apply else R.string.charging_applied)
    }

    private fun restart() {
        phase = HOLD
        since = SystemClock.uptimeMillis() - (HOLD_MS - LEAD_MS)
        drawn = -1f
        mini.alpha = 1f
        schedule()
    }

    private fun schedule() {
        if (resumed && !posted) {
            posted = true
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun length(style: Int): Long {
        val base =
            if (ScreenOffShaders.isStyle(style)) ScreenOffShaders.duration(style) else STOCK_MS
        return max(1L, base.toLong() * speed / 100L)
    }

    private fun stepMini(now: Long) {
        if (still) {
            mini.alpha = 1f
            show(MOMENTS[index(showing)], THUMB_SEED)
            return
        }
        val length = length(showing)
        var elapsed = max(0L, now - since)
        val limit =
            when (phase) {
                HOLD -> HOLD_MS
                PLAY -> length
                DARK -> DARK_MS
                else -> WAKE_MS
            }
        if (elapsed >= limit) {
            phase = if (phase == WAKE) HOLD else phase + 1
            since = now
            elapsed = 0L
            if (phase == PLAY) seed = Math.random().toFloat()
            if (phase == WAKE && shuffle) reshuffle()
        }
        mini.alpha = if (phase == WAKE) elapsed.toFloat() / WAKE_MS else 1f
        show(
            when (phase) {
                PLAY -> elapsed.toFloat() / length
                DARK -> 1f
                else -> 0f
            },
            seed,
        )
    }

    private fun show(t: Float, seed: Float) {
        if (t == drawn) return
        drawn = t
        gl.frame(
            ScreenOffGl.MINI,
            ScreenOffGl.Frame(ScreenOffGl.SCENE, showing, t, seed, 1f, buttonY),
        )
    }

    private fun reshuffle() {
        var pick = showing
        while (pick == showing) {
            pick = POOL[(Math.random() * POOL.size).toInt().coerceIn(0, POOL.size - 1)]
        }
        showing = pick
        drawn = -1f
        update()
    }

    private fun tryFull() {
        val decor = window.decorView as ViewGroup
        if (full != null || capturing || decor.width <= 0 || decor.height <= 0) return
        val shot = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        capturing = true
        try {
            PixelCopy.request(
                window,
                shot,
                { result ->
                    capturing = false
                    if (result == PixelCopy.SUCCESS && resumed && full == null) {
                        startFull(decor, shot)
                    } else {
                        shot.recycle()
                    }
                },
                handler,
            )
        } catch (e: IllegalArgumentException) {
            capturing = false
            shot.recycle()
        }
    }

    private fun startFull(decor: ViewGroup, shot: Bitmap) {
        val view = TextureView(this)
        view.isOpaque = false
        view.surfaceTextureListener = Feed(ScreenOffGl.FULL)
        view.setOnClickListener { endFull() }
        gl.source(ScreenOffGl.SHOT, shot, true)
        when (rotation()) {
            Surface.ROTATION_90 -> {
                fullX = buttonY
                fullY = 0f
            }
            Surface.ROTATION_180 -> {
                fullX = 0f
                fullY = 1f - buttonY
            }
            Surface.ROTATION_270 -> {
                fullX = 1f - buttonY
                fullY = 1f
            }
            else -> {
                fullX = 1f
                fullY = buttonY
            }
        }
        fullStyle = showing
        fullSeed = Math.random().toFloat()
        fullPhase = HOLD
        fullReady = false
        fullDrawn = -1f
        full = view
        back.isEnabled = true
        decor.addView(
            view,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        schedule()
    }

    private fun stepFull(view: TextureView, now: Long) {
        if (!fullReady) return
        val length = length(fullStyle)
        var elapsed = max(0L, now - fullSince)
        val limit =
            when (fullPhase) {
                HOLD -> FULL_HOLD_MS
                PLAY -> length
                DARK -> FULL_DARK_MS
                else -> FULL_WAKE_MS
            }
        if (elapsed >= limit) {
            if (fullPhase == WAKE) {
                endFull()
                return
            }
            fullPhase++
            fullSince = now
            elapsed = 0L
        }
        view.alpha = if (fullPhase == WAKE) 1f - elapsed.toFloat() / FULL_WAKE_MS else 1f
        val t =
            when (fullPhase) {
                HOLD -> 0f
                PLAY -> elapsed.toFloat() / length
                else -> 1f
            }
        if (t != fullDrawn) {
            fullDrawn = t
            gl.frame(
                ScreenOffGl.FULL,
                ScreenOffGl.Frame(ScreenOffGl.SHOT, fullStyle, t, fullSeed, fullX, fullY),
            )
        }
    }

    private fun endFull() {
        val view = full ?: return
        full = null
        fullReady = false
        back.isEnabled = false
        (view.parent as? ViewGroup)?.removeView(view)
        restart()
    }

    private fun state() = State(style, shuffle, speed, aod)

    private fun read() {
        style = stored(this)
        showing = style
        shuffle = ScreenOffShaders.shuffles(contentResolver)
        val saved = ScreenOffShaders.speed(contentResolver)
        speed = SPEEDS.minByOrNull { abs(it - saved) } ?: 100
        aod =
            Settings.System.getIntForUser(
                contentResolver,
                ScreenOffShaders.WITH_AOD,
                1,
                UserHandle.USER_CURRENT,
            ) != 0
        applied = state()
    }

    private fun write() {
        val state = state()
        put(Settings.System.SCREEN_OFF_ANIMATION, state.style)
        put(ScreenOffShaders.SHUFFLE, if (state.shuffle) 1 else 0)
        put(ScreenOffShaders.SPEED, state.speed)
        put(ScreenOffShaders.WITH_AOD, if (state.aod) 1 else 0)
        applied = state
    }

    private fun put(key: String, value: Int) {
        Settings.System.putIntForUser(contentResolver, key, value, UserHandle.USER_CURRENT)
    }

    private inner class Feed(private val target: Int) : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
            gl.attach(target, texture)
            if (target == ScreenOffGl.FULL) {
                fullReady = true
                fullSince = SystemClock.uptimeMillis()
                fullDrawn = -1f
            } else {
                drawn = -1f
            }
            schedule()
        }

        override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {
            if (target == ScreenOffGl.FULL) fullDrawn = -1f else drawn = -1f
        }

        override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
            gl.detach(target, texture)
            return false
        }

        override fun onSurfaceTextureUpdated(texture: SurfaceTexture) {}
    }

    companion object {
        private const val SYSTEM_UI = "com.android.systemui"
        private const val BUTTON_DIMEN = "physical_power_button_center_screen_location_y"
        private const val DEFAULT_BUTTON_Y = 0.38f
        private const val PHONE_DP = 92
        private const val SCENE_DP = 96
        private const val COLUMNS = 4
        private const val STOCK_MS = 400
        private const val THUMB_SEED = 0.37f

        private const val HOLD = 0
        private const val PLAY = 1
        private const val DARK = 2
        private const val WAKE = 3
        private const val HOLD_MS = 1100L
        private const val LEAD_MS = 260L
        private const val DARK_MS = 700L
        private const val WAKE_MS = 240L
        private const val FULL_HOLD_MS = 220L
        private const val FULL_DARK_MS = 520L
        private const val FULL_WAKE_MS = 260L

        private val RR = IntArray(ScreenOffShaders.COUNT) { ScreenOffShaders.FIRST + it }
        private val OTHER = IntArray(UpstreamShaders.COUNT) { it }
        private val POOL = RR + OTHER.copyOfRange(1, OTHER.size)
        private val SPEEDS = intArrayOf(80, 100, 130)
        private val SPEED_NAMES =
            intArrayOf(
                R.string.screen_off_speed_quick,
                R.string.screen_off_speed_normal,
                R.string.screen_off_speed_slow,
            )
        private val NAMES =
            intArrayOf(
                R.string.screen_off_ember,
                R.string.screen_off_pulse,
                R.string.screen_off_glitch,
                R.string.screen_off_melt,
                R.string.screen_off_warp,
                R.string.screen_off_tiles,
                R.string.screen_off_equalizer,
                R.string.screen_off_scan,
                R.string.screen_off_blink,
                R.string.screen_off_dust,
                R.string.screen_off_afterglow,
                R.string.screen_off_fade,
                R.string.screen_off_crt,
                R.string.screen_off_scale,
                R.string.screen_off_iris,
                R.string.screen_off_desaturate,
                R.string.screen_off_shutter,
                R.string.screen_off_blackhole,
            )
        private val SUMMARIES =
            intArrayOf(
                R.string.screen_off_ember_summary,
                R.string.screen_off_pulse_summary,
                R.string.screen_off_glitch_summary,
                R.string.screen_off_melt_summary,
                R.string.screen_off_warp_summary,
                R.string.screen_off_tiles_summary,
                R.string.screen_off_equalizer_summary,
                R.string.screen_off_scan_summary,
                R.string.screen_off_blink_summary,
                R.string.screen_off_dust_summary,
                R.string.screen_off_afterglow_summary,
                R.string.screen_off_fade_summary,
                R.string.screen_off_crt_summary,
                R.string.screen_off_scale_summary,
                R.string.screen_off_iris_summary,
                R.string.screen_off_desaturate_summary,
                R.string.screen_off_shutter_summary,
                R.string.screen_off_blackhole_summary,
            )
        private val MOMENTS =
            floatArrayOf(
                0.42f,
                0.33f,
                0.30f,
                0.42f,
                0.36f,
                0.46f,
                0.30f,
                0.40f,
                0.24f,
                0.46f,
                0.30f,
                0.52f,
                0.27f,
                0.36f,
                0.50f,
                0.52f,
                0.45f,
                0.36f,
            )

        private fun index(style: Int): Int =
            if (ScreenOffShaders.isStyle(style)) {
                style - ScreenOffShaders.FIRST
            } else {
                ScreenOffShaders.COUNT + style
            }

        private fun stored(context: Context): Int {
            val style =
                Settings.System.getIntForUser(
                    context.contentResolver,
                    Settings.System.SCREEN_OFF_ANIMATION,
                    0,
                    UserHandle.USER_CURRENT,
                )
            val known = ScreenOffShaders.isStyle(style) || (style >= 0 && style < OTHER.size)
            return if (known) style else 0
        }

        @JvmStatic
        fun currentName(context: Context): String =
            context.getString(
                if (ScreenOffShaders.shuffles(context.contentResolver)) {
                    R.string.screen_off_shuffle
                } else {
                    NAMES[index(stored(context))]
                }
            )
    }
}
