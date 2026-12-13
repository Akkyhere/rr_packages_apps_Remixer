/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.chargereport;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;

/** Battery cycle count and estimated capacity health header card, with "--" fallback. */
public class BatteryHealthPreference extends Preference {
    private static final String FALLBACK = "--";
    private static final String[] CYCLE_PATHS = {
            "/sys/class/power_supply/battery/cycle_count",
            "/sys/class/power_supply/bms/cycle_count",
    };
    private static final String[] CHARGE_FULL_PATHS = {
            "/sys/class/power_supply/battery/charge_full",
            "/sys/class/power_supply/bms/charge_full",
    };
    private static final String[] CHARGE_DESIGN_PATHS = {
            "/sys/class/power_supply/battery/charge_full_design",
            "/sys/class/power_supply/bms/charge_full_design",
    };

    private String mHealthText = FALLBACK;
    private String mCyclesText = FALLBACK;
    private String mDetailText;

    public BatteryHealthPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.remixer_battery_health_header);
        setSelectable(false);
        setPersistent(false);
    }

    /** Updates the displayed values after a background probe. */
    public void setMetrics(String healthText, String cyclesText, String detailText) {
        mHealthText = TextUtils.isEmpty(healthText) ? FALLBACK : healthText;
        mCyclesText = TextUtils.isEmpty(cyclesText) ? FALLBACK : cyclesText;
        mDetailText = detailText;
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

        final View card = holder.findViewById(R.id.battery_health_card);
        if (card != null) {
            final GradientDrawable bg = new GradientDrawable();
            bg.setColor(surface);
            bg.setCornerRadius(22f * density);
            bg.setStroke(Math.max(1, Math.round(density)), outline);
            card.setBackground(bg);
        }

        final Typeface bold = Typeface.create(Typeface.DEFAULT, 600, false);
        final TextView heading = (TextView) holder.findViewById(R.id.battery_health_heading);
        if (heading != null) {
            heading.setTypeface(bold);
            heading.setTextColor(muted);
        }
        final TextView healthValue = (TextView) holder.findViewById(
                R.id.battery_health_percent_value);
        if (healthValue != null) {
            healthValue.setTypeface(bold);
            healthValue.setTextColor(onSurface);
            healthValue.setText(mHealthText);
        }
        final TextView healthLabel = (TextView) holder.findViewById(
                R.id.battery_health_percent_label);
        if (healthLabel != null) {
            healthLabel.setTextColor(muted);
        }
        final TextView cyclesValue = (TextView) holder.findViewById(
                R.id.battery_health_cycles_value);
        if (cyclesValue != null) {
            cyclesValue.setTypeface(bold);
            cyclesValue.setTextColor(onSurface);
            cyclesValue.setText(mCyclesText);
        }
        final TextView cyclesLabel = (TextView) holder.findViewById(
                R.id.battery_health_cycles_label);
        if (cyclesLabel != null) {
            cyclesLabel.setTextColor(muted);
        }
        final TextView detail = (TextView) holder.findViewById(R.id.battery_health_detail);
        if (detail != null) {
            detail.setTextColor(muted);
            if (!TextUtils.isEmpty(mDetailText)) {
                detail.setText(mDetailText);
                detail.setVisibility(View.VISIBLE);
            } else {
                detail.setVisibility(View.GONE);
            }
        }
    }

    /** Snapshot of battery cycle & capacity sysfs reads, safe to run off the main thread. */
    static final class Snapshot {
        final String health;
        final String cycles;
        final String detail;

        Snapshot(String health, String cycles, String detail) {
            this.health = health;
            this.cycles = cycles;
            this.detail = detail;
        }
    }

    /** Reads kernel sysfs nodes safely, falling back to sticky battery extras or "--". */
    static Snapshot readSnapshot(Context context) {
        long cycleCount = readFirstLong(CYCLE_PATHS);
        if (cycleCount < 0) {
            try {
                final Intent battery = context.registerReceiver(null,
                        new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (battery != null) {
                    final int extra = battery.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1);
                    if (extra >= 0) {
                        cycleCount = extra;
                    }
                }
            } catch (RuntimeException ignored) {
            }
        }
        final long fullRaw = readFirstLong(CHARGE_FULL_PATHS);
        final long designRaw = readFirstLong(CHARGE_DESIGN_PATHS);

        final String cyclesText = cycleCount >= 0 ? String.valueOf(cycleCount) : FALLBACK;
        String healthText = FALLBACK;
        String detailText = null;
        if (fullRaw > 0 && designRaw > 0) {
            final long fullMah = toMilliAmpHours(fullRaw);
            final long designMah = toMilliAmpHours(designRaw);
            if (fullMah > 0 && designMah > 0) {
                final int pct = Math.max(1, Math.min(100,
                        Math.round(fullMah * 100f / designMah)));
                healthText = context.getString(R.string.charge_report_health_percent, pct);
                detailText = context.getString(R.string.charge_report_health_capacity_detail,
                        fullMah, designMah);
            }
        }
        return new Snapshot(healthText, cyclesText, detailText);
    }

    private static long toMilliAmpHours(long raw) {
        // Kernels report charge_full in uAh (e.g. 4850000) or occasionally mAh (e.g. 4850).
        return raw > 100_000L ? Math.round(raw / 1000.0) : raw;
    }

    private static long readFirstLong(String[] paths) {
        for (String path : paths) {
            final File file = new File(path);
            if (!file.canRead()) {
                continue;
            }
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                final String line = reader.readLine();
                if (line != null) {
                    return Long.parseLong(line.trim());
                }
            } catch (IOException | NumberFormatException | SecurityException ignored) {
            }
        }
        return -1L;
    }
}
