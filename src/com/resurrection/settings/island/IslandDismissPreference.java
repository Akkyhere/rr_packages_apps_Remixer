/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import com.android.systemui.rr.island.render.IslandDismiss;
import com.android.systemui.rr.island.render.IslandPreviewView;
import com.android.systemui.rr.island.render.IslandRenderer;

/** The six ways a card leaves. A pick sends off the stage's open card too. */
public class IslandDismissPreference extends IslandDeckPreference {
    private final IslandDismissView[] mTiles = new IslandDismissView[IslandDismiss.BOUNCE + 1];
    private IslandRenderer mRenderer;

    public IslandDismissPreference(Context context, AttributeSet attrs) {
        super(context, attrs, 3, 78);
    }

    @Override
    View tile(Context context, IslandUi ui, IslandPreviewView stage, int entry) {
        if (mRenderer == null) {
            mRenderer = new IslandRenderer(context);
        }
        mTiles[entry] = new IslandDismissView(context, ui, stage, mRenderer, entry);
        return mTiles[entry];
    }

    @Override
    void pick(int entry) {
        super.pick(entry);
        mTiles[entry].send();
        mStage.setDismissStyle(entry);
        mStage.replayDismiss();
    }
}
