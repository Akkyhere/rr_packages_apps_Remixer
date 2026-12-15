/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

/** Colours and pills the Island page shares, from the accent's hue like Remixer's other stages. */
public final class IslandUi {
    /** Read as a radio button, checked while selected. */
    static final View.AccessibilityDelegate RADIO = checkable(RadioButton.class);
    /** Read as a check box, checked while selected. */
    static final View.AccessibilityDelegate CHECKABLE = checkable(CheckBox.class);

    public final float density;
    /** Filled pills, the chosen look's ring and chosen chips. */
    public final int accent;
    /** Text and icons on {@link #accent}. */
    public final int onAccent;
    public final int text;
    public final int muted;
    public final int outline;
    public final int track;
    /** Pressed, over the page's own surfaces. */
    public final int ripple;
    private final float mHue;
    private final float mSat;

    public IslandUi(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        final float[] hsl = new float[3];
        ColorUtils.colorToHSL(context.getColor(android.R.color.system_accent1_500), hsl);
        mHue = hsl[0];
        mSat = hsl[1] < 0.12f ? 0 : 1;
        accent = hsl(1f, 0.5f);
        onAccent = hsl(0.7f, 0.1f);
        text = context.getColor(com.android.internal.R.color.materialColorOnSurface);
        muted = context.getColor(com.android.internal.R.color.materialColorOnSurfaceVariant);
        outline = context.getColor(com.android.internal.R.color.materialColorOutlineVariant);
        track = context.getColor(com.android.internal.R.color.materialColorSurfaceContainerLowest);
        ripple = text & 0x1FFFFFFF;
    }

    /** The accent's hue at this saturation and lightness; grey for a grey accent. */
    public int hsl(float saturation, float lightness) {
        return ColorUtils.HSLToColor(new float[] {mHue, saturation * mSat, lightness});
    }

    /** The stage: dark at the top for the status bar, lit by the accent from below. */
    public GradientDrawable stage() {
        final GradientDrawable bg = new GradientDrawable();
        bg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        bg.setGradientCenter(0.5f, 1.25f);
        bg.setGradientRadius(200 * density);
        bg.setColors(new int[] {hsl(0.75f, 0.38f), hsl(0.7f, 0.14f), hsl(0.4f, 0.06f)},
                new float[] {0f, 0.45f, 0.85f});
        bg.setCornerRadius(26 * density);
        bg.setStroke(Math.round(density), hsl(0.12f, 0.21f));
        return bg;
    }

    static ColorStateList selected(int on, int off) {
        return new ColorStateList(new int[][] {{android.R.attr.state_selected}, {}},
                new int[] {on, off});
    }

    static ColorStateList enabled(int on, int off) {
        return new ColorStateList(new int[][] {{android.R.attr.state_enabled}, {}},
                new int[] {on, off});
    }

    /**
     * A pill whose fill, outline and text follow its state. The background is set once: a
     * ripple swapped out while pressed keeps the window redrawing for seconds.
     */
    TextView pill(Context context, CharSequence label, ColorStateList fill, ColorStateList stroke,
            ColorStateList textColor, float heightDp, int weight) {
        final TextView pill = new TextView(context);
        pill.setText(label);
        pill.setGravity(Gravity.CENTER);
        pill.setSingleLine(true);
        pill.setEllipsize(TextUtils.TruncateAt.END);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        pill.setTypeface(Typeface.create(Typeface.DEFAULT, weight, false));
        pill.setTextColor(textColor);
        final int pad = Math.round(14 * density);
        pill.setPadding(pad, 0, pad, 0);
        pill.setMinHeight(Math.round(heightDp * density));
        setPillBackground(pill, fill, stroke, heightDp, ripple);
        return pill;
    }

    void setPillBackground(View pill, ColorStateList fill, ColorStateList stroke, float heightDp,
            int rippleColor) {
        final GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(heightDp / 2f * density);
        shape.setColor(fill);
        if (stroke != null) {
            shape.setStroke(Math.round(1.5f * density), stroke);
        }
        pill.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, null));
    }

    /** A one-of-a-few chip: accent with dark text when chosen, an outline otherwise. */
    public TextView choiceChip(Context context, CharSequence label) {
        final TextView chip = pill(context, label, selected(accent, Color.TRANSPARENT),
                selected(accent, outline), selected(onAccent, text), 38, 600);
        chip.setAccessibilityDelegate(RADIO);
        return chip;
    }

    public TextView stageChip(Context context, CharSequence label) {
        final TextView chip = pill(context, label, selected(accent, Color.TRANSPARENT),
                selected(accent, hsl(0.12f, 0.3f)), selected(onAccent, hsl(0.2f, 0.8f)), 38, 600);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        chip.setPadding(0, 0, 0, 0);
        chip.setAccessibilityDelegate(RADIO);
        return chip;
    }

    /** A deck's tile and name; the whole column is the button. */
    public View deckColumn(Context context, View tile, CharSequence name, int index) {
        final LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(index == 0 ? 0 : Math.round(4 * density));
        column.setLayoutParams(lp);
        final GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(18 * density);
        column.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), null, mask));
        column.addView(tile, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.round(62 * density)));
        final TextView label = new TextView(context);
        label.setText(name);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        label.setTypeface(Typeface.create(Typeface.DEFAULT, 600, false));
        label.setTextColor(text);
        label.setSingleLine(true);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        final LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = Math.round(4 * density);
        labelLp.bottomMargin = Math.round(4 * density);
        column.addView(label, labelLp);
        column.setContentDescription(name);
        column.setAccessibilityDelegate(RADIO);
        return column;
    }

    private static View.AccessibilityDelegate checkable(Class<?> role) {
        return new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(role.getName());
                info.setCheckable(true);
                info.setChecked(host.isSelected() ? AccessibilityNodeInfo.CHECKED_STATE_TRUE
                        : AccessibilityNodeInfo.CHECKED_STATE_FALSE);
            }
        };
    }
}
