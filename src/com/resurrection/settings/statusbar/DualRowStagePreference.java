/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.statusbar;

import android.content.Context;
import android.util.AttributeSet;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settingslib.widget.GroupSectionDividerMixin;
import com.android.settingslib.widget.NormalPaddingMixin;
import com.resurrection.settings.island.IslandUi;

public class DualRowStagePreference extends Preference
        implements GroupSectionDividerMixin, NormalPaddingMixin {
    private DualRowStageView mStage;
    private TextView[] mScenes = new TextView[0];
    private DualRowBar mPortrait;
    private DualRowBar mLandscape;
    private int mScene = DualRowStageView.BUSY;

    public DualRowStagePreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.remixer_dual_row_stage);
        setSelectable(false);
        setPersistent(false);
    }

    void update(DualRowBar portrait, DualRowBar landscape) {
        mPortrait = portrait;
        mLandscape = landscape;
        if (mStage != null) {
            mStage.update(portrait, landscape);
        }
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        holder.setDividerAllowedAbove(false);
        holder.setDividerAllowedBelow(false);
        final Context context = getContext();
        final IslandUi ui = new IslandUi(context);
        mStage = (DualRowStageView) holder.findViewById(R.id.dual_row_stage);
        mStage.setBackground(ui.stage());
        mStage.setClipToOutline(true);
        mStage.setScene(mScene);
        if (mPortrait != null) {
            mStage.update(mPortrait, mLandscape);
        }
        final LinearLayout scenes = (LinearLayout) holder.findViewById(R.id.dual_row_scenes);
        scenes.removeAllViews();
        final String[] names = context.getResources().getStringArray(R.array.dual_row_scenes);
        mScenes = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int scene = i;
            final TextView chip = ui.choiceChip(context, names[i]);
            chip.setSelected(i == mScene);
            chip.setOnClickListener(v -> pick(scene));
            final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginStart(i == 0 ? 0 : Math.round(8 * ui.density));
            scenes.addView(chip, lp);
            mScenes[i] = chip;
        }
    }

    private void pick(int scene) {
        mScene = scene;
        for (int i = 0; i < mScenes.length; i++) {
            mScenes[i].setSelected(i == scene);
        }
        mStage.setScene(scene);
    }
}
