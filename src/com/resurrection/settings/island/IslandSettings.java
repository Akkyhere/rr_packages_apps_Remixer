/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.animation.ValueAnimator;
import android.content.ContentResolver;
import android.content.Context;
import android.content.res.ColorStateList;
import android.database.ContentObserver;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.DisplayCutout;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.TwoStatePreference;

import com.android.internal.logging.nano.MetricsProto.MetricsEvent;
import com.android.internal.util.catalyxx.GlassSettings;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.systemui.rr.island.render.IslandLens;
import com.android.systemui.rr.island.render.IslandPreviewView;
import com.android.systemui.rr.island.render.IslandRenderer;
import com.android.systemui.rr.island.render.IslandSpectrum;
import com.android.systemui.rr.island.render.SpectrumPalette;
import com.resurrection.settings.preferences.SystemSettingSeekBarPreference;

import java.util.Arrays;
import java.util.Random;
import java.util.Set;

/** RR Island's page: the real island on a stage, and the options System UI and Launcher3 read. */
public class IslandSettings extends SettingsPreferenceFragment {
    static final String LOOK = "rr_island_look";
    static final String RIM = "rr_island_rim";
    private static final String ENABLED = "rr_island";
    private static final String DUO = "rr_island_duo";
    private static final String STACK_SWIPE = "rr_island_stack_swipe";
    private static final String KEEP_EXPANDED = "rr_island_keep_expanded";
    private static final String PRESS_STRETCH = "rr_island_press_stretch";
    private static final String CARD_TIMEOUT = "rr_island_card_timeout";
    static final String CALM_BARS = "rr_island_calm_bars";
    static final String BARS = "rr_island_bars";
    static final String SPECTRUM_STYLE = "rr_island_spectrum_style";
    static final String SPECTRUM_COLOR = "rr_island_spectrum_color";
    static final String CARD_SPECTRUM = "rr_island_card_spectrum";
    private static final String CARD_APP = "rr_island_card_app";
    private static final String QUEUE = "rr_island_queue";
    static final String FEEL = "rr_island_feel";
    static final String DISMISS_STYLE = "rr_island_dismiss_style";
    static final String ALBUM_TINT = "rr_island_album_tint";
    private static final String PHOTO_FIRST = "rr_island_photo_first";
    private static final String PILL = "rr_island_pill";
    private static final String THICKNESS = "rr_island_thickness";
    private static final String LENS = "rr_island_lens";
    private static final String OFFSET_Y = "rr_island_offset_y";
    static final String SURFACE = "rr_island_surface";
    private static final String RIM_STRENGTH = "rr_island_rim_strength";
    private static final String SWEEP_GLOW = "rr_island_sweep_glow";
    private static final String SWEEP_COLOR = "rr_island_sweep_color";
    private static final String SWEEP_STYLE = "rr_island_sweep_style";
    private static final String RING = "rr_island_battery_ring";
    private static final String RING_STYLE = "rr_island_battery_ring_style";
    private static final String RING_WIDTH = "rr_island_battery_ring_width";
    private static final String RING_GAP = "rr_island_battery_ring_gap";
    private static final String TEXT_FOLLOW_QS = "rr_island_text_follow_qs";
    private static final String TEXT_PRIMARY = "rr_island_text_primary";
    private static final String TEXT_SECONDARY = "rr_island_text_secondary";
    private static final String TEXT_TIMER = "rr_island_text_timer";
    private static final String TEXT_CHARGING = "rr_island_text_charging";
    private static final String QS_TEXT_PRIMARY = "rr_qs_text_primary";
    private static final String QS_TEXT_SECONDARY = "rr_qs_text_secondary";
    private static final String[] RING_OPTIONS = {RING_STYLE, RING_WIDTH, RING_GAP};
    private static final String[] STAGE_KEYS = {
            ENABLED, LOOK, RIM, DUO, STACK_SWIPE, KEEP_EXPANDED, PRESS_STRETCH,
            GlassSettings.BEND, GlassSettings.RAINBOW, GlassSettings.RIM_WIDTH,
            CALM_BARS, PHOTO_FIRST, PILL, THICKNESS, LENS, OFFSET_Y,
            SURFACE, RIM_STRENGTH, SWEEP_GLOW, SWEEP_COLOR, SWEEP_STYLE,
            RING, RING_STYLE, RING_WIDTH, RING_GAP,
            BARS, SPECTRUM_STYLE, SPECTRUM_COLOR, FEEL, ALBUM_TINT,
            CARD_SPECTRUM, CARD_APP, QUEUE, DISMISS_STYLE,
            TEXT_FOLLOW_QS, TEXT_PRIMARY, TEXT_SECONDARY, TEXT_TIMER, TEXT_CHARGING,
            QS_TEXT_PRIMARY, QS_TEXT_SECONDARY};
    private static final Set<String> MUSIC_KEYS =
            Set.of(CALM_BARS, BARS, SPECTRUM_STYLE, SPECTRUM_COLOR, CARD_SPECTRUM, QUEUE);
    /** The sample menu's first id, for all of them; each sample follows in order. */
    private static final int MENU_ALL = 1;
    private static final int STAGE_RIPPLE = 0x33FFFFFF;
    private static final int DARK_PILL = 0x73000000;
    private static final int STAGE_MS = 340;
    /** The shortest window with room for the stage's card and some options under it. */
    private static final int CARD_ROOM_DP = 520;

    private final Random mRandom = new Random();
    private final ContentObserver mObserver = new ContentObserver(
            new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange, Uri uri) {
            mLook.refresh();
            syncRows();
            updateStage();
            if (MUSIC_KEYS.contains(uri.getLastPathSegment())) {
                mPreview.play();
            }
        }
    };
    private final IslandPreviewView.OnCardChangeListener mCardListener =
            new IslandPreviewView.OnCardChangeListener() {
        @Override
        public void onCardChanged(boolean open, int height) {
            mCard.setText(open ? R.string.island_card_close : R.string.island_card_open);
            resizeStage(open ? height : mStageHeight);
        }

        @Override
        public void onSongChanged() {
            mRemixes.refresh();
            mSpectrum.refresh();
            mColors.sync();
            mDismiss.refresh();
        }
    };
    private IslandRemixesPreference mRemixes;
    private IslandLookPreference mLook;
    private IslandRingStylePreference mRingStyle;
    private IslandBarsPreference mBars;
    private IslandSpectrumPreference mSpectrum;
    private IslandColorsPreference mColors;
    private IslandFeelPreference mFeel;
    private IslandDismissPreference mDismiss;
    private View mStage;
    private int mStageHeight;
    private ValueAnimator mResize;
    private IslandPreviewView mPreview;
    private TextView mCard;
    private TextView mSample;
    private String[] mSampleNames;
    private String[] mSampleLabels;
    private int mFixed = IslandPreviewView.SAMPLE_LOOP;

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);
        addPreferencesFromResource(R.xml.remixer_island);
        mLook = findPreference("island_look");
        mLook.setOnPicked(this::updateStage);
        mRemixes = findPreference("island_remixes");
        mRemixes.setLook(mLook);
        mRingStyle = findPreference(RING_STYLE);
        mBars = findPreference(BARS);
        mSpectrum = findPreference(SPECTRUM_STYLE);
        mColors = findPreference(SPECTRUM_COLOR);
        mFeel = findPreference(FEEL);
        mDismiss = findPreference(DISMISS_STYLE);
        for (Preference row : new Preference[] {mBars, mSpectrum, mColors, mFeel, mDismiss,
                findPreference(SURFACE), findPreference(ALBUM_TINT),
                findPreference(CARD_SPECTRUM)}) {
            row.setOnPreferenceChangeListener((preference, value) -> {
                // Switches and lists only save once this returns.
                getListView().post(() -> {
                    mRemixes.drop(preference.getKey());
                    updateStage();
                });
                return true;
            });
        }
        final SystemSettingSeekBarPreference offset = findPreference(OFFSET_Y);
        final int[] range = IslandLens.offsetRange(getContext());
        offset.setVisible(range[0] < range[1]);
        offset.setMin(range[0]);
        offset.setMax(range[1]);
        offset.setValue(Math.max(range[0], Math.min(range[1], offset.getValue())));
        final DisplayCutout cutout = getContext().getDisplay().getCutout();
        findPreference("island_battery_ring_category").setVisible(
                cutout != null && !cutout.getBoundingRects().isEmpty());
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // The stage stays on screen while the options scroll under it.
        final View header = setPinnedHeaderView(R.layout.remixer_island_stage);
        // Settings themes turn clipChildren off, which lets rows draw over the stage.
        final ViewGroup list = view.findViewById(android.R.id.list_container);
        if (list != null) {
            list.setClipChildren(true);
        }
        final Context context = getContext();
        final IslandUi ui = new IslandUi(context);
        mStage = header.findViewById(R.id.island_stage);
        mStage.setBackground(ui.stage());
        mStage.setClipToOutline(true);
        mStageHeight = mStage.getLayoutParams().height;

        mPreview = header.findViewById(R.id.island_preview);
        mPreview.setAccent(context.getColor(android.R.color.system_accent1_400));
        mSampleNames = getResources().getStringArray(R.array.island_samples);
        mPreview.setOnSampleChangeListener(this::showSample);
        mRemixes.setStage(mPreview);
        mSpectrum.setStage(mPreview);
        mColors.setStage(mPreview);
        mFeel.setStage(mPreview);
        mDismiss.setStage(mPreview);

        final TextView remix = header.findViewById(R.id.island_remix);
        remix.setTextColor(ui.onAccent);
        setUpPill(ui, remix, ui.accent);
        remix.setOnClickListener(v -> mRemixes.remix(mRandom));
        mSample = header.findViewById(R.id.island_sample);
        setUpPill(ui, mSample, DARK_PILL);
        mSample.setOnClickListener(this::pickSample);
        mCard = header.findViewById(R.id.island_card);
        setUpPill(ui, mCard, DARK_PILL);
        setUpCard();
        fitPills(ui, remix);
        showSample(mPreview.getSample());
        updateStage();
    }

    private void setUpCard() {
        if (getResources().getConfiguration().screenHeightDp < CARD_ROOM_DP) {
            mCard.setVisibility(View.GONE);
            return;
        }
        mCard.setOnClickListener(v -> {
            if (mPreview.isCardOpen()) {
                mPreview.closeCard();
            } else {
                mPreview.openCard();
            }
        });
        final String[] kinds = getResources().getStringArray(R.array.island_shows_entries);
        mPreview.setOnCardChangeListener(mCardListener);
        mPreview.setCardWords(kinds[0], kinds[1],
                getString(com.android.internal.R.string.now_string_shortest),
                getString(R.string.island_card_new), getString(R.string.island_queue),
                getString(R.string.island_card_reply));
    }

    @Override
    public void onDestroyView() {
        mPreview.setOnCardChangeListener(null);
        if (mResize != null) {
            mResize.cancel();
        }
        super.onDestroyView();
    }

    private static void setUpPill(IslandUi ui, TextView pill, int color) {
        pill.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false));
        ui.setPillBackground(pill, ColorStateList.valueOf(color), null, 40, STAGE_RIPPLE);
    }

    /**
     * Holds each pill at its longest label's width, so none of them moves. Where a language is
     * too long for the row, the sample goes without "Preview", and then Remix it is an icon.
     */
    private void fitPills(IslandUi ui, TextView remix) {
        mSampleLabels = new String[mSampleNames.length];
        Arrays.setAll(mSampleLabels, i -> getString(R.string.island_preview, mSampleNames[i]));
        final float room = (getResources().getConfiguration().screenWidthDp - 48) * ui.density;
        int others = hold(remix, remix.getText().toString());
        if (mCard.getVisibility() != View.GONE) {
            others += hold(mCard, getString(R.string.island_card_open),
                    getString(R.string.island_card_close));
        }
        if (others + hold(mSample, mSampleLabels) <= room) {
            return;
        }
        mSampleLabels = mSampleNames;
        if (others + hold(mSample, mSampleLabels) <= room) {
            return;
        }
        final Drawable shuffle = getContext().getDrawable(R.drawable.remixer_ic_shuffle).mutate();
        final int icon = Math.round(16 * ui.density);
        shuffle.setBounds(0, 0, icon, icon);
        shuffle.setTint(ui.onAccent);
        remix.setCompoundDrawablesRelative(shuffle, null, null, null);
        remix.setContentDescription(remix.getText());
        remix.setText(null);
        remix.setMinWidth(0);
    }

    private static int hold(TextView pill, String... labels) {
        float widest = 0;
        for (String label : labels) {
            widest = Math.max(widest, pill.getPaint().measureText(label));
        }
        final int width = (int) Math.ceil(widest) + pill.getPaddingStart() + pill.getPaddingEnd();
        pill.setMinWidth(width);
        return width;
    }

    private void resizeStage(int height) {
        if (mResize != null) {
            mResize.cancel();
        }
        final ViewGroup.LayoutParams lp = mStage.getLayoutParams();
        mResize = ValueAnimator.ofInt(lp.height, height);
        mResize.setDuration(STAGE_MS);
        mResize.setInterpolator(new PathInterpolator(0.3f, 0f, 0.15f, 1f));
        mResize.addUpdateListener(animator -> {
            lp.height = (int) animator.getAnimatedValue();
            mStage.requestLayout();
        });
        mResize.start();
    }

    @Override
    public void onStart() {
        super.onStart();
        final ContentResolver resolver = getContentResolver();
        for (String key : STAGE_KEYS) {
            resolver.registerContentObserver(Settings.System.getUriFor(key), false, mObserver);
        }
        mLook.refresh();
        updateStage();
    }

    @Override
    public void onStop() {
        getContentResolver().unregisterContentObserver(mObserver);
        super.onStop();
    }

    /** The rows a Remix fills in show what's set. */
    private void syncRows() {
        mBars.sync();
        mSpectrum.sync();
        mColors.sync();
        mFeel.sync();
        mDismiss.sync();
        final ContentResolver resolver = getContentResolver();
        this.<ListPreference>findPreference(SURFACE).setValue(
                String.valueOf(Settings.System.getInt(resolver, SURFACE, 0)));
        for (String key : new String[] {ALBUM_TINT, CARD_SPECTRUM}) {
            this.<TwoStatePreference>findPreference(key).setChecked(
                    Settings.System.getInt(resolver, key, 0) != 0);
        }
    }

    /** Plays what's picked, and the switches that change what the island does. */
    private void updateStage() {
        final int ring = get(RING, IslandRenderer.BATTERY_OFF);
        final int width = get(RING_WIDTH, IslandRenderer.BATTERY_WIDTH_DEFAULT);
        final int gap = get(RING_GAP, IslandRenderer.BATTERY_GAP_DEFAULT);
        for (String key : RING_OPTIONS) {
            final Preference option = findPreference(key);
            if (option != null) {
                option.setEnabled(ring != IslandRenderer.BATTERY_OFF);
            }
        }
        mRingStyle.setRing(ring, width, gap);
        final boolean islandOn = get(ENABLED, 1) != 0;
        final boolean keepExpanded = get(KEEP_EXPANDED, 0) != 0;
        final Preference timeout = findPreference(CARD_TIMEOUT);
        if (timeout != null) {
            timeout.setEnabled(islandOn && !keepExpanded);
        }
        final int surface = get(SURFACE, IslandRenderer.SURFACE_GLASS);
        findPreference(ALBUM_TINT).setEnabled(surface != IslandRenderer.SURFACE_AMOLED);
        if (mPreview == null) {
            return;
        }
        mPreview.setLook(mLook.getLook());
        mPreview.setRim(mLook.getRim());
        mPreview.setSurface(surface);
        mPreview.setAlbumTint(get(ALBUM_TINT, 0) != 0);
        final boolean followQs = get(TEXT_FOLLOW_QS, 0) != 0;
        mPreview.setTextColors(get(followQs ? QS_TEXT_PRIMARY : TEXT_PRIMARY, 0),
                get(followQs ? QS_TEXT_SECONDARY : TEXT_SECONDARY, 0),
                get(TEXT_TIMER, 0), get(TEXT_CHARGING, 0));
        mPreview.setRimStrength(get(RIM_STRENGTH, 100));
        mPreview.setSweepGlow(get(SWEEP_GLOW, 1) != 0);
        mPreview.setSweepColor(get(SWEEP_COLOR, 0));
        mPreview.setSweepStyle(get(SWEEP_STYLE, 1));
        mPreview.setDuo(get(DUO, 1) != 0);
        mPreview.setStackSwipe(get(STACK_SWIPE, 0) != 0);
        mPreview.setKeepExpanded(keepExpanded);
        mPreview.setPressStretch(get(PRESS_STRETCH, 1) != 0);
        mPreview.setGlassOptics(get(GlassSettings.BEND, GlassSettings.DEFAULT_BEND),
                get(GlassSettings.RAINBOW, GlassSettings.DEFAULT_RAINBOW),
                get(GlassSettings.RIM_WIDTH, GlassSettings.DEFAULT_RIM_WIDTH));
        mPreview.setCalmBars(get(CALM_BARS, 0) != 0);
        mPreview.setLiveBars(get(BARS, 0) != 0);
        final int color = get(SPECTRUM_COLOR, SpectrumPalette.ALBUM);
        mPreview.setSpectrum(get(SPECTRUM_STYLE, IslandSpectrum.BARS), color);
        mSpectrum.setColor(color);
        mPreview.setCardParts(get(CARD_SPECTRUM, 0) != 0, get(CARD_APP, 1) != 0,
                get(QUEUE, 1) != 0);
        mPreview.setFeel(get(FEEL, 0));
        mPreview.setDismissStyle(get(DISMISS_STYLE, 0));
        mPreview.setPhotoFirst(get(PHOTO_FIRST, 1) != 0);
        mPreview.setSize(get(PILL, 100), get(LENS, 100));
        mPreview.setThickness(get(THICKNESS, 100));
        mPreview.setOffset(get(OFFSET_Y, 0));
        mPreview.setBatteryRing(ring, get(RING_STYLE, IslandRenderer.BATTERY_LEVEL), width, gap);
        mPreview.setAlpha(islandOn ? 1f : 0.4f);
        mRemixes.sync();
    }

    private int get(String key, int def) {
        return mRemixes.value(key, def);
    }

    private void showSample(int sample) {
        if (sample >= 0 && sample < mSampleLabels.length) {
            mSample.setText(mSampleLabels[sample]);
        }
    }

    private void pickSample(View anchor) {
        final PopupMenu popup = new PopupMenu(getContext(), anchor);
        final Menu menu = popup.getMenu();
        menu.add(0, MENU_ALL, 0, R.string.island_preview_all);
        final int count = Math.min(mSampleNames.length, mPreview.getSampleCount());
        for (int i = 0; i < count; i++) {
            menu.add(0, menuId(i), i + 1, mSampleNames[i]);
        }
        menu.setGroupCheckable(0, true, true);
        menu.findItem(menuId(mFixed)).setChecked(true);
        popup.setOnMenuItemClickListener(item -> {
            mFixed = item.getItemId() == MENU_ALL ? IslandPreviewView.SAMPLE_LOOP
                    : item.getItemId() - MENU_ALL - 1;
            mPreview.setSample(mFixed);
            showSample(mPreview.getSample());
            return true;
        });
        popup.show();
    }

    private static int menuId(int sample) {
        return sample == IslandPreviewView.SAMPLE_LOOP ? MENU_ALL : MENU_ALL + 1 + sample;
    }

    @Override
    public int getMetricsCategory() {
        return MetricsEvent.VIEW_UNKNOWN;
    }
}
