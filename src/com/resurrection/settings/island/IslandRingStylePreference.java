/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.TypedArray;
import android.os.BatteryManager;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.systemui.rr.island.render.IslandRenderer;

public class IslandRingStylePreference extends Preference {
    private final CharSequence[] mStyles;
    private View[] mColumns = new View[0];
    private IslandRingStyleView[] mTiles = new IslandRingStyleView[0];
    private int mShow = IslandRenderer.BATTERY_OFF;
    private int mWidth = IslandRenderer.BATTERY_WIDTH_DEFAULT;
    private int mGap = IslandRenderer.BATTERY_GAP_DEFAULT;
    private int mLevel = 75;
    private boolean mPlugged;

    public IslandRingStylePreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.remixer_island_ring_style);
        setSelectable(false);
        setPersistent(false);
        final TypedArray a = context.obtainStyledAttributes(attrs,
                new int[] {android.R.attr.entries});
        mStyles = a.getTextArray(0);
        a.recycle();
    }

    void setRing(int show, int width, int gap) {
        width = Math.max(IslandRenderer.BATTERY_WIDTH_MIN,
                Math.min(IslandRenderer.BATTERY_WIDTH_MAX, width));
        gap = Math.max(IslandRenderer.BATTERY_GAP_MIN,
                Math.min(IslandRenderer.BATTERY_GAP_MAX, gap));
        if (show == mShow && width == mWidth && gap == mGap) {
            return;
        }
        mShow = show;
        mWidth = width;
        mGap = gap;
        readBattery();
        for (IslandRingStyleView tile : mTiles) {
            push(tile);
        }
    }

    private void readBattery() {
        final Intent battery = getContext().registerReceiver(null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery == null) {
            return;
        }
        final int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        final int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (level >= 0 && scale > 0) {
            mLevel = level * 100 / scale;
        }
        mPlugged = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    }

    private void push(IslandRingStyleView tile) {
        tile.setRing(mLevel, mPlugged || mShow == IslandRenderer.BATTERY_CHARGING, mWidth, mGap);
    }

    private void pick(int style) {
        Settings.System.putIntForUser(getContext().getContentResolver(), getKey(), style,
                UserHandle.USER_CURRENT);
        for (int i = 0; i < mColumns.length; i++) {
            mColumns[i].setSelected(i == style);
        }
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final Context context = getContext();
        final IslandUi ui = new IslandUi(context);
        final boolean enabled = isEnabled();
        final int accent = context.getColor(android.R.color.system_accent1_400);
        final int chosen = Settings.System.getIntForUser(context.getContentResolver(), getKey(),
                IslandRenderer.BATTERY_LEVEL, UserHandle.USER_CURRENT);
        readBattery();
        final ViewGroup row = (ViewGroup) holder.findViewById(R.id.island_ring_styles);
        row.removeAllViews();
        mColumns = new View[mStyles.length];
        mTiles = new IslandRingStyleView[mStyles.length];
        for (int i = 0; i < mStyles.length; i++) {
            final int style = i;
            mTiles[i] = new IslandRingStyleView(context, ui, style, accent);
            push(mTiles[i]);
            mColumns[i] = ui.deckColumn(context, mTiles[i], mStyles[i], i);
            mColumns[i].setSelected(i == chosen);
            mColumns[i].setEnabled(enabled);
            mColumns[i].setAlpha(enabled ? 1f : 0.5f);
            mColumns[i].setOnClickListener(v -> pick(style));
            row.addView(mColumns[i]);
        }
    }
}
