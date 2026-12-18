/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Typeface;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.ArrayMap;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;

import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.systemui.rr.island.render.IslandPreviewView;

import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * The Remixes: a tap plays one on the stage, and Apply keeps it. What's picked elsewhere on the
 * page meanwhile goes on top of it.
 */
public class IslandRemixesPreference extends IslandDeckPreference {
    private static final Set<String> KEYS = IslandRemix.ALL[0].values.keySet();

    /** What Apply still has to write; the Look tile keeps its own two. */
    private final Map<String, Integer> mWaiting = new ArrayMap<>();
    private IslandLookPreference mLook;
    private TextView mApply;

    public IslandRemixesPreference(Context context, AttributeSet attrs) {
        super(context, attrs, 4, 62);
        setLayoutResource(R.layout.remixer_island_remixes);
    }

    void setLook(IslandLookPreference look) {
        mLook = look;
    }

    /** A setting as the stage plays it. */
    int value(String key, int def) {
        if (key.equals(IslandSettings.LOOK)) {
            return mLook.getLook();
        }
        if (key.equals(IslandSettings.RIM)) {
            return mLook.getRim();
        }
        final Integer waiting = mWaiting.get(key);
        return waiting != null ? waiting : saved(key, def);
    }

    private int saved(String key, int def) {
        return Settings.System.getIntForUser(getContext().getContentResolver(), key, def,
                UserHandle.USER_CURRENT);
    }

    /** Something else was picked for a setting. */
    void drop(String key) {
        mWaiting.remove(key);
        if (key.equals(IslandSettings.BARS)) {
            mWaiting.remove(IslandSettings.CALM_BARS);
        }
    }

    /** Another one at random. */
    void remix(Random random) {
        final int chosen = chosen();
        int next;
        do {
            next = random.nextInt(IslandRemix.ALL.length);
        } while (next == chosen);
        pick(next);
    }

    @Override
    int chosen() {
        for (int i = 0; i < IslandRemix.ALL.length; i++) {
            if (IslandRemix.ALL[i].values.entrySet().stream().allMatch(
                    entry -> value(entry.getKey(), 0) == entry.getValue())) {
                return i;
            }
        }
        return -1;
    }

    @Override
    void pick(int entry) {
        final IslandRemix remix = IslandRemix.ALL[entry];
        mWaiting.putAll(remix.values);
        mStage.play();
        mLook.pick(remix.get(IslandSettings.LOOK), remix.get(IslandSettings.RIM));
    }

    private void apply() {
        final ContentResolver resolver = getContext().getContentResolver();
        for (String key : KEYS) {
            Settings.System.putIntForUser(resolver, key, value(key, 0), UserHandle.USER_CURRENT);
        }
        mWaiting.clear();
        mLook.refresh();
        sync();
    }

    @Override
    void sync() {
        super.sync();
        if (mApply != null) {
            final boolean chosen = chosen() >= 0;
            final boolean kept = KEYS.stream().allMatch(key -> value(key, 0) == saved(key, 0));
            mApply.setEnabled(isEnabled() && !kept && (chosen || !mWaiting.isEmpty()));
            mApply.setText(chosen && kept ? R.string.island_applied : R.string.island_apply);
        }
    }

    @Override
    View tile(Context context, IslandUi ui, IslandPreviewView stage, int entry) {
        return new IslandRemixView(context, ui, stage, IslandRemix.ALL[entry]);
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        final IslandUi ui = new IslandUi(getContext());
        mApply = (TextView) holder.findViewById(R.id.island_apply);
        mApply.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false));
        mApply.setTextColor(IslandUi.enabled(ui.onAccent, ui.text & 0x61FFFFFF));
        ui.setPillBackground(mApply, IslandUi.enabled(ui.accent, ui.text & 0x1FFFFFFF), null, 48,
                ui.ripple);
        mApply.setAlpha(isEnabled() ? 1f : 0.5f);
        mApply.setOnClickListener(v -> apply());
        super.onBindViewHolder(holder);
    }
}
