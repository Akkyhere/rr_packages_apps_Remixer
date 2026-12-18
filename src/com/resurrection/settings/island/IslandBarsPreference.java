/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.util.AttributeSet;

/** The pill's bars: still, looping, or following the music. Still is a setting of its own. */
public class IslandBarsPreference extends IslandSegmentsPreference {
    private static final int CALM = 0;
    private static final int ANIMATED = 1;
    private static final int LIVE = 2;

    public IslandBarsPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    int read(String key, int def) {
        if (super.read(IslandSettings.CALM_BARS, 0) != 0) {
            return CALM;
        }
        return super.read(key, 0) != 0 ? LIVE : ANIMATED;
    }

    @Override
    void write(String key, int value) {
        super.write(IslandSettings.CALM_BARS, value == CALM ? 1 : 0);
        if (value != CALM) {
            super.write(key, value == LIVE ? 1 : 0);
        }
    }
}
