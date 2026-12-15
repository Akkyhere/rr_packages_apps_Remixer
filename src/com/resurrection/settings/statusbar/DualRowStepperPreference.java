/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.statusbar;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.AttributeSet;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.resurrection.settings.island.IslandUi;

public class DualRowStepperPreference extends Preference {
    private static final String ANDROID = "http://schemas.android.com/apk/res/android";

    private int mMin;
    private int mMax;
    private TextView mValue;
    private View mLess;
    private View mMore;

    public DualRowStepperPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.remixer_dual_row_stepper);
        setSelectable(false);
        setPersistent(false);
        mMin = attrs.getAttributeIntValue(ANDROID, "min", 0);
        mMax = attrs.getAttributeIntValue(ANDROID, "max", 0);
    }

    void setRange(int min, int max) {
        if (min != mMin || max != mMax) {
            mMin = min;
            mMax = max;
            sync();
        }
    }

    int value() {
        return Settings.System.getIntForUser(getContext().getContentResolver(), getKey(), 0,
                UserHandle.USER_CURRENT);
    }

    void sync() {
        if (mValue == null) {
            return;
        }
        final int value = value();
        final boolean enabled = isEnabled();
        mValue.setText(getContext().getString(R.string.dual_row_value,
                (value > 0 ? "+" : value < 0 ? "−" : "") + Math.abs(value)));
        mLess.setEnabled(enabled && value > mMin);
        mMore.setEnabled(enabled && value < mMax);
        mLess.setAlpha(mLess.isEnabled() ? 1f : 0.38f);
        mMore.setAlpha(mMore.isEnabled() ? 1f : 0.38f);
    }

    private void step(int by) {
        Settings.System.putIntForUser(getContext().getContentResolver(), getKey(),
                Math.max(mMin, Math.min(mMax, value() + by)), UserHandle.USER_CURRENT);
        sync();
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final IslandUi ui = new IslandUi(getContext());
        final View track = holder.findViewById(R.id.dual_row_stepper);
        final GradientDrawable shape = new GradientDrawable();
        shape.setColor(ui.track);
        shape.setStroke(Math.round(ui.density), ui.outline);
        shape.setCornerRadius(25 * ui.density);
        track.setBackground(shape);
        track.setAlpha(isEnabled() ? 1f : 0.5f);
        mValue = (TextView) holder.findViewById(R.id.dual_row_value);
        mValue.setTextColor(ui.text);
        mLess = button((ImageView) holder.findViewById(R.id.dual_row_less), ui,
                R.string.dual_row_less, -1);
        mMore = button((ImageView) holder.findViewById(R.id.dual_row_more), ui,
                R.string.dual_row_more, 1);
        sync();
    }

    private View button(ImageView button, IslandUi ui, int label, int by) {
        button.setImageTintList(ColorStateList.valueOf(ui.text));
        final GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(22 * ui.density);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(ui.ripple), null, mask));
        button.setContentDescription(getContext().getString(label, getTitle()));
        button.setOnClickListener(v -> step(by));
        return button;
    }
}
