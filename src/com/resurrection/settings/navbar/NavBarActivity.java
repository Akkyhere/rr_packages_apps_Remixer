/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.resurrection.settings.navbar;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.om.IOverlayManager;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.icu.text.NumberFormat;
import android.os.Bundle;
import android.os.RemoteException;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.ColorUtils;

import com.android.settings.R;
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;

import com.resurrection.settings.charging.ChargingUi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.IntConsumer;

import lineageos.providers.LineageSettings;

public class NavBarActivity extends CollapsingToolbarBaseActivity {
    private static final String LAYOUT = "navbar_layout_mode";
    private static final String HEIGHT = "rr_navbar_height";
    private static final String TINT = "rr_navbar_tint";
    private static final String ARROWS = LineageSettings.System.NAVIGATION_BAR_MENU_ARROW_KEYS;
    private static final String LAUNCHER = "persist.sys.default_launcher";
    private static final int PIXEL_LAUNCHER = 1;
    private static final int GESTURAL = 2;
    private static final int COLUMNS = 3;
    private static final int INK = 0xFF2B0710;
    private static final int[] HEIGHT_DP = {40, 48, 56};
    private static final int[] GRIDS = {R.id.navbar_style_rr, R.id.navbar_style_crdroid,
            R.id.navbar_style_more};
    private static final int[] GRID_TITLES = {R.id.navbar_style_rr_title,
            R.id.navbar_style_crdroid_title, R.id.navbar_style_more_title};
    private static final int[] TITLES = {R.id.navbar_style_icons_title,
            R.id.navbar_style_buttons_title, R.id.navbar_style_actions_title};
    private static final int[] LAYOUT_LABELS = {R.string.navbar_style_layout_normal,
            R.string.navbar_style_layout_compact, R.string.navbar_style_layout_left,
            R.string.navbar_style_layout_right};
    private static final int[] HEIGHT_LABELS = {R.string.navbar_style_height_slim,
            R.string.navbar_style_height_normal, R.string.navbar_style_height_tall};
    private static final int[] TINT_LABELS = {R.string.navbar_style_tint_off,
            R.string.navbar_style_tint_home, R.string.navbar_style_tint_all};
    private static final int[] TINT_VALUES = {R.string.navbar_style_tint_off_value,
            R.string.navbar_style_tint_home_value, R.string.navbar_style_tint_all_value};

    private static final class State {
        String style;
        boolean swap;
        boolean arrows;
        int layout;
        int height;
        int tint;

        State copy() {
            State state = new State();
            state.style = style;
            state.swap = swap;
            state.arrows = arrows;
            state.layout = layout;
            state.height = height;
            state.tint = tint;
            return state;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof State)) {
                return false;
            }
            State s = (State) o;
            return Objects.equals(style, s.style) && swap == s.swap && arrows == s.arrows
                    && layout == s.layout && height == s.height && tint == s.tint;
        }

        @Override
        public int hashCode() {
            return Objects.hash(style, swap, arrows, layout, height, tint);
        }
    }

    private static final class Tile {
        final View view;
        final TextView tag;
        final NavBarStyles.Style style;

        Tile(View view, NavBarStyles.Style style) {
            this.view = view;
            this.style = style;
            tag = view.findViewById(R.id.navbar_style_tile_tag);
        }
    }

    private final Map<String, Resources> mResources = new HashMap<>();
    private final List<Tile> mTiles = new ArrayList<>();
    private final NumberFormat mNumbers = NumberFormat.getIntegerInstance();
    private IOverlayManager mOverlayManager;
    private List<NavBarStyles.Style> mStyles;
    private ChargingUi mUi;
    private NavBarStageView mStage;
    private TextView mSwapChip;
    private TextView mArrowsChip;
    private TextView mName;
    private TextView mSource;
    private TextView mLayoutValue;
    private TextView mHeightValue;
    private TextView mTintValue;
    private TextView[] mLayoutOptions;
    private TextView[] mHeightOptions;
    private TextView[] mTintOptions;
    private MaterialButton mApply;
    private String[] mLayouts;
    private int mSurface;
    private int mMuted;
    private int mOutline;
    private int mRipple;
    private State mState;
    private State mApplied;

    public static String currentName(Context context) {
        return NavBarStyles.currentName(context);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.remixer_navbar_style);
        findViewById(R.id.navbar_style_scroll).setNestedScrollingEnabled(false);
        setTitle(R.string.navbar_style_title);
        mUi = new ChargingUi(this);
        mOverlayManager = NavBarStyles.overlayManager();
        mStyles = NavBarStyles.load(this, mOverlayManager);
        mLayouts = getResources().getStringArray(R.array.remixer_navbar_layout_entries);
        mApplied = read();
        mState = mApplied.copy();

        View stage = findViewById(R.id.navbar_style_stage);
        stage.setBackground(mUi.stage());
        stage.setClipToOutline(true);
        mSurface = MaterialColors.getColor(stage,
                com.google.android.material.R.attr.colorSurfaceContainerHigh);
        mMuted = MaterialColors.getColor(stage,
                com.google.android.material.R.attr.colorOnSurfaceVariant);
        mOutline = MaterialColors.getColor(stage, com.google.android.material.R.attr.colorOutline);
        mRipple = MaterialColors.getColor(stage, androidx.appcompat.R.attr.colorControlHighlight);
        for (int id : TITLES) {
            ((TextView) findViewById(id)).setTextColor(mUi.accent);
        }
        mStage = findViewById(R.id.navbar_style_demo);
        mStage.setHighlight(mUi.accent);
        Resources stock = resources(null);
        mStage.setArrows(NavBarStyles.icon(stock, null, NavBarStyles.ARROW_START),
                NavBarStyles.icon(stock, null, NavBarStyles.ARROW_END));

        LinearLayout chips = findViewById(R.id.navbar_style_chips);
        mSwapChip = mUi.chip(this, getText(R.string.remixer_navbar_swap), true);
        mSwapChip.setOnClickListener(v -> {
            mState.swap = !mState.swap;
            update();
        });
        chips.addView(mSwapChip);
        mArrowsChip = mUi.chip(this, getText(R.string.navbar_style_arrows), true);
        mArrowsChip.setOnClickListener(v -> {
            mState.arrows = !mState.arrows;
            update();
        });
        chips.addView(mArrowsChip);

        mName = findViewById(R.id.navbar_style_name);
        mSource = findViewById(R.id.navbar_style_source);
        deckButton(R.id.navbar_style_prev, -1);
        deckButton(R.id.navbar_style_next, 1);
        for (int group = 0; group < GRIDS.length; group++) {
            deck(group);
        }

        mLayoutValue = findViewById(R.id.navbar_style_layout_value);
        mHeightValue = findViewById(R.id.navbar_style_height_value);
        mTintValue = findViewById(R.id.navbar_style_tint_value);
        mLayoutOptions = segment(R.id.navbar_style_layout_group, LAYOUT_LABELS,
                i -> mState.layout = i);
        mHeightOptions = segment(R.id.navbar_style_height_group, HEIGHT_LABELS,
                i -> mState.height = i);
        mTintOptions = segment(R.id.navbar_style_tint_group, TINT_LABELS, i -> mState.tint = i);

        View actions = findViewById(R.id.navbar_style_actions);
        actions.setBackground(new RippleDrawable(ColorStateList.valueOf(mRipple),
                mUi.shape(mSurface, 0, 22, 0), null));
        ImageView actionsIcon = findViewById(R.id.navbar_style_actions_icon);
        actionsIcon.setImageTintList(ColorStateList.valueOf(mUi.accent));
        actionsIcon.setBackground(mUi.shape(MaterialColors.getColor(actions,
                com.google.android.material.R.attr.colorSurfaceContainerHighest), 0, 20, 0));
        actions.setOnClickListener(v -> startActivity(
                new Intent("org.lineageos.lineageparts.parts.button_settings").setClassName(
                        "org.lineageos.lineageparts", "org.lineageos.lineageparts.PartsActivity")));

        List<CharSequence> notes = new ArrayList<>();
        if (getResources().getInteger(com.android.internal.R.integer.config_navBarInteractionMode)
                == GESTURAL) {
            notes.add(getText(R.string.navbar_style_gesture_note));
        }
        if (SystemProperties.getInt(LAUNCHER, 0) == PIXEL_LAUNCHER) {
            notes.add(getText(R.string.navbar_style_pixel_note));
        }
        TextView note = findViewById(R.id.navbar_style_note);
        note.setText(TextUtils.join("\n", notes));
        note.setVisibility(notes.isEmpty() ? View.GONE : View.VISIBLE);

        mApply = findViewById(R.id.navbar_style_apply);
        mApply.setOnClickListener(v -> apply());
        update();
    }

    private int dp(float value) {
        return Math.round(value * mUi.density);
    }

    private void deckButton(int id, int direction) {
        ImageButton button = findViewById(id);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(mRipple),
                mUi.shape(mSurface, 0, 22, 0), null));
        button.setImageTintList(ColorStateList.valueOf(MaterialColors.getColor(button,
                com.google.android.material.R.attr.colorOnSurface)));
        button.setOnClickListener(v -> step(direction));
    }

    private void deck(int group) {
        GridLayout grid = findViewById(GRIDS[group]);
        LayoutInflater inflater = LayoutInflater.from(grid.getContext());
        int count = 0;
        for (NavBarStyles.Style style : mStyles) {
            if (style.group != group) {
                continue;
            }
            View view = inflater.inflate(R.layout.remixer_navbar_style_tile, grid, false);
            view.setLayoutParams(cell(count++));
            NavBarStripView strip = view.findViewById(R.id.navbar_style_tile_strip);
            strip.setIcons(icons(style.pkg), NavBarStageView.MONO);
            ((TextView) view.findViewById(R.id.navbar_style_tile_name)).setText(style.name);
            view.setContentDescription(getString(R.string.navbar_style_tile_description,
                    mNumbers.format(style.number), style.name));
            view.setOnClickListener(v -> {
                mState.style = style.pkg;
                update();
            });
            grid.addView(view);
            mTiles.add(new Tile(view, style));
        }
        for (int i = count; i > 0 && i < COLUMNS; i++) {
            Space space = new Space(this);
            space.setLayoutParams(cell(i));
            grid.addView(space);
        }
        int visibility = count == 0 ? View.GONE : View.VISIBLE;
        grid.setVisibility(visibility);
        findViewById(GRID_TITLES[group]).setVisibility(visibility);
    }

    private GridLayout.LayoutParams cell(int index) {
        int gap = dp(4);
        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(index / COLUMNS), GridLayout.spec(index % COLUMNS, 1f));
        params.width = 0;
        params.setMargins(gap, gap, gap, gap);
        return params;
    }

    private TextView[] segment(int id, int[] labels, IntConsumer pick) {
        LinearLayout row = findViewById(id);
        int gap = dp(4);
        row.setPadding(gap, gap, gap, gap);
        row.setBackground(mUi.shape(mSurface, 0, 18, 0));
        Typeface face = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        TextView[] options = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            TextView option = new TextView(row.getContext());
            option.setText(labels[i]);
            option.setGravity(Gravity.CENTER);
            option.setSingleLine(true);
            option.setEllipsize(TextUtils.TruncateAt.END);
            option.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            option.setTypeface(face);
            option.setPadding(gap, 0, gap, 0);
            option.setClickable(true);
            option.setFocusable(true);
            int index = i;
            option.setOnClickListener(v -> {
                pick.accept(index);
                update();
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(40), 1f);
            if (i > 0) {
                params.setMarginStart(gap);
            }
            row.addView(option, params);
            options[i] = option;
        }
        return options;
    }

    private void select(TextView[] options, int value) {
        for (int i = 0; i < options.length; i++) {
            boolean on = i == value;
            options[i].setSelected(on);
            options[i].setTextColor(on ? INK : mMuted);
            options[i].setBackground(new RippleDrawable(ColorStateList.valueOf(mRipple),
                    on ? mUi.shape(mUi.accent, 0, 14, 0) : null,
                    mUi.shape(0xFF000000, 0, 14, 0)));
        }
    }

    private Resources resources(String pkg) {
        String key = pkg == null ? "" : pkg;
        if (!mResources.containsKey(key)) {
            mResources.put(key, NavBarStyles.resources(this, pkg));
        }
        return mResources.get(key);
    }

    private Drawable[] icons(String pkg) {
        Resources res = resources(pkg);
        Drawable[] icons = new Drawable[NavBarStyles.ICONS.length];
        for (int i = 0; i < icons.length; i++) {
            icons[i] = NavBarStyles.icon(res, pkg, NavBarStyles.ICONS[i]);
        }
        return icons;
    }

    private int indexOf(String pkg) {
        for (int i = 0; i < mStyles.size(); i++) {
            if (Objects.equals(mStyles.get(i).pkg, pkg)) {
                return i;
            }
        }
        return -1;
    }

    private void step(int direction) {
        int size = mStyles.size();
        int index = Math.max(0, indexOf(mState.style));
        mState.style = mStyles.get((index + direction + size) % size).pkg;
        update();
    }

    private CharSequence numbered(int number, CharSequence text, int color, boolean dot) {
        SpannableStringBuilder builder = new SpannableStringBuilder(mNumbers.format(number));
        int end = builder.length();
        builder.setSpan(new ForegroundColorSpan(color), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        builder.setSpan(new StyleSpan(Typeface.BOLD), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return builder.append(dot ? " · " : " ").append(text);
    }

    private void update() {
        NavBarStyles.Style current = mStyles.get(Math.max(0, indexOf(mState.style)));
        mStage.setIcons(icons(current.pkg));
        mStage.set(mState.swap, mState.arrows, mState.layout, mState.height, mState.tint);
        mUi.setStageChip(mSwapChip, mState.swap);
        mUi.setStageChip(mArrowsChip, mState.arrows);
        mName.setText(numbered(current.number, current.name, mUi.accent, false));
        mSource.setText(current.source);
        int glow = ColorUtils.setAlphaComponent(mUi.glow, 0x52);
        for (Tile tile : mTiles) {
            boolean on = Objects.equals(tile.style.pkg, mState.style);
            tile.view.setBackground(new RippleDrawable(ColorStateList.valueOf(mRipple),
                    on ? mUi.shape(glow, mUi.accent, 18, 2) : mUi.shape(mSurface, 0, 18, 0),
                    null));
            tile.view.setSelected(on);
            tile.tag.setText(numbered(tile.style.number, tile.style.shortLabel,
                    on ? mUi.accent : mOutline, true));
        }
        select(mLayoutOptions, mState.layout);
        select(mHeightOptions, mState.height);
        select(mTintOptions, mState.tint);
        mLayoutValue.setText(mLayouts[mState.layout]);
        mHeightValue.setText(getString(R.string.navbar_style_height_value,
                mNumbers.format(HEIGHT_DP[mState.height])));
        mTintValue.setText(TINT_VALUES[mState.tint]);
        boolean pending = !mState.equals(mApplied);
        mApply.setEnabled(pending);
        mApply.setText(pending ? R.string.charging_apply : R.string.charging_applied);
        mApply.setBackgroundTintList(ColorStateList.valueOf(pending ? mUi.accent : mSurface));
        mApply.setTextColor(pending ? INK : mMuted);
    }

    private static int clamp(int value, int max) {
        return Math.max(0, Math.min(max, value));
    }

    private State read() {
        ContentResolver cr = getContentResolver();
        int user = UserHandle.USER_CURRENT;
        State state = new State();
        state.style = NavBarStyles.applied(mOverlayManager);
        state.swap = Settings.Secure.getIntForUser(cr, Settings.Secure.NAVIGATIONBAR_KEY_ORDER, 0,
                user) != 0;
        state.arrows = LineageSettings.System.getIntForUser(cr, ARROWS, 0, user) != 0;
        state.layout = clamp(Settings.Secure.getIntForUser(cr, LAYOUT, 0, user),
                LAYOUT_LABELS.length - 1);
        state.height = clamp(Settings.System.getIntForUser(cr, HEIGHT, 1, user),
                HEIGHT_LABELS.length - 1);
        state.tint = clamp(Settings.System.getIntForUser(cr, TINT, 0, user),
                TINT_LABELS.length - 1);
        return state;
    }

    private void apply() {
        if (!Objects.equals(mState.style, mApplied.style)) {
            try {
                NavBarStyles.apply(mOverlayManager, mState.style);
            } catch (RemoteException | IllegalStateException | SecurityException e) {
                Toast.makeText(this, R.string.navbar_style_failed, Toast.LENGTH_SHORT).show();
                return;
            }
        }
        ContentResolver cr = getContentResolver();
        int user = UserHandle.USER_CURRENT;
        if (mState.swap != mApplied.swap) {
            Settings.Secure.putIntForUser(cr, Settings.Secure.NAVIGATIONBAR_KEY_ORDER,
                    mState.swap ? 1 : 0, user);
        }
        if (mState.layout != mApplied.layout) {
            Settings.Secure.putIntForUser(cr, LAYOUT, mState.layout, user);
        }
        if (mState.height != mApplied.height) {
            Settings.System.putIntForUser(cr, HEIGHT, mState.height, user);
        }
        if (mState.tint != mApplied.tint) {
            Settings.System.putIntForUser(cr, TINT, mState.tint, user);
        }
        if (mState.arrows != mApplied.arrows) {
            LineageSettings.System.putIntForUser(cr, ARROWS, mState.arrows ? 1 : 0, user);
        }
        mApplied = mState.copy();
        update();
    }
}
