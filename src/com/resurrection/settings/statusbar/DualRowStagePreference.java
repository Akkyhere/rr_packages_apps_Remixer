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
    private TextView mCaption;
    private TextView mState;
    private TextView[] mViews = new TextView[0];
    private TextView[] mScenes = new TextView[0];
    private IslandUi mUi;
    private DualRowBar mPortrait;
    private DualRowBar mLandscape;
    private DualRowLook mLook;
    private int mView = DualRowStageView.HOME;
    private int mScene = DualRowPainter.BUSY;

    public DualRowStagePreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.remixer_dual_row_stage);
        setSelectable(false);
        setPersistent(false);
    }

    void update(DualRowBar portrait, DualRowBar landscape, DualRowLook look) {
        mPortrait = portrait;
        mLandscape = landscape;
        mLook = look;
        if (mStage != null) {
            mStage.update(portrait, landscape, look);
            caption();
        }
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        holder.setDividerAllowedAbove(false);
        holder.setDividerAllowedBelow(false);
        final Context context = getContext();
        mUi = new IslandUi(context);
        holder.findViewById(R.id.dual_row_card).setBackground(mUi.stage());
        mCaption = (TextView) holder.findViewById(R.id.dual_row_caption);
        mCaption.setTextColor(mUi.hsl(0.2f, 0.8f));
        mState = (TextView) holder.findViewById(R.id.dual_row_state);
        mStage = (DualRowStageView) holder.findViewById(R.id.dual_row_stage);
        mStage.setOnState(this::state);
        mStage.setView(mView);
        mStage.setScene(mScene);
        if (mPortrait != null) {
            mStage.update(mPortrait, mLandscape, mLook);
        }
        mViews = chips((LinearLayout) holder.findViewById(R.id.dual_row_views),
                R.array.dual_row_views, mView, true);
        mScenes = chips((LinearLayout) holder.findViewById(R.id.dual_row_scenes),
                R.array.dual_row_scenes, mScene, false);
        caption();
        state();
    }

    private TextView[] chips(LinearLayout row, int names, int chosen, boolean views) {
        final Context context = getContext();
        row.removeAllViews();
        final String[] labels = context.getResources().getStringArray(names);
        final TextView[] chips = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            final TextView chip = views ? mUi.stageChip(context, labels[i])
                    : mUi.choiceChip(context, labels[i]);
            chip.setSelected(i == chosen);
            chip.setOnClickListener(v -> pick(views, index));
            final LinearLayout.LayoutParams lp = views
                    ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginStart(i == 0 ? 0 : Math.round((views ? 6 : 8) * mUi.density));
            row.addView(chip, lp);
            chips[i] = chip;
        }
        return chips;
    }

    private void pick(boolean views, int index) {
        final TextView[] chips = views ? mViews : mScenes;
        for (int i = 0; i < chips.length; i++) {
            chips[i].setSelected(i == index);
        }
        if (views) {
            mView = index;
            mStage.setView(index);
        } else {
            mScene = index;
            mStage.setScene(index);
        }
    }

    private void caption() {
        if (mPortrait != null) {
            mCaption.setText(getContext().getString(R.string.dual_row_caption,
                    DualRowSettings.dp(mPortrait.height)));
        }
    }

    private void state() {
        if (mState == null) {
            return;
        }
        mState.setText(mStage.state());
        mState.setTextColor(mStage.active() ? mUi.accent : mUi.hsl(0.2f, 0.8f));
    }
}
