/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.display;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;

/** Header card previewing the 24-hour circadian Kelvin warmth curve. */
public class CircadianPreviewPreference extends Preference {
    private boolean mActive;
    private int mKelvinMin = EyeComfortSettings.DEFAULT_KELVIN_MIN;

    public CircadianPreviewPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.remixer_eye_comfort_preview);
        setSelectable(false);
        setPersistent(false);
    }

    public void updateState(boolean active, int kelvinMin) {
        if (mActive == active && mKelvinMin == kelvinMin) {
            return;
        }
        mActive = active;
        mKelvinMin = kelvinMin;
        notifyChanged();
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final Context context = getContext();
        final float density = context.getResources().getDisplayMetrics().density;
        final int surface = context.getColor(
                com.android.internal.R.color.materialColorSurfaceContainerHigh);
        final int outline = context.getColor(
                com.android.internal.R.color.materialColorOutlineVariant);
        final int onSurface = context.getColor(
                com.android.internal.R.color.materialColorOnSurface);
        final int muted = context.getColor(
                com.android.internal.R.color.materialColorOnSurfaceVariant);

        final View card = holder.findViewById(R.id.eye_comfort_preview_card);
        if (card != null) {
            final GradientDrawable bg = new GradientDrawable();
            bg.setColor(surface);
            bg.setCornerRadius(22f * density);
            bg.setStroke(Math.max(1, Math.round(density)), outline);
            card.setBackground(bg);
        }

        final Typeface bold = Typeface.create(Typeface.DEFAULT, 600, false);
        final TextView title = (TextView) holder.findViewById(R.id.eye_comfort_preview_title);
        if (title != null) {
            title.setTypeface(bold);
            title.setTextColor(muted);
        }
        final TextView kelvin = (TextView) holder.findViewById(R.id.eye_comfort_preview_kelvin);
        if (kelvin != null) {
            kelvin.setTypeface(bold);
            kelvin.setTextColor(mActive ? onSurface : muted);
            kelvin.setText(context.getString(R.string.eye_comfort_kelvin_value, mKelvinMin));
        }
        for (int id : new int[] {
                R.id.eye_comfort_label_dawn,
                R.id.eye_comfort_label_noon,
                R.id.eye_comfort_label_night}) {
            final TextView label = (TextView) holder.findViewById(id);
            if (label != null) {
                label.setTextColor(muted);
            }
        }
        final CircadianCurveView curve =
                (CircadianCurveView) holder.findViewById(R.id.eye_comfort_curve_view);
        if (curve != null) {
            curve.setState(mActive, mKelvinMin);
        }
    }
}
