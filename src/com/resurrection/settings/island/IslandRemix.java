/*
 * SPDX-FileCopyrightText: eddro22
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import static com.android.systemui.rr.island.render.IslandRenderer.LOOK_GLASS;
import static com.android.systemui.rr.island.render.IslandRenderer.LOOK_HALO;
import static com.android.systemui.rr.island.render.IslandRenderer.LOOK_NEON;
import static com.android.systemui.rr.island.render.IslandRenderer.RIM_ACCENT;
import static com.android.systemui.rr.island.render.IslandRenderer.RIM_ACTIVITY;
import static com.android.systemui.rr.island.render.IslandRenderer.RIM_GREY;
import static com.android.systemui.rr.island.render.IslandRenderer.RIM_OFF;
import static com.android.systemui.rr.island.render.IslandRenderer.RIM_PRISM;
import static com.android.systemui.rr.island.render.IslandRenderer.SURFACE_AMOLED;
import static com.android.systemui.rr.island.render.IslandRenderer.SURFACE_GLASS;
import static com.android.systemui.rr.island.render.IslandRenderer.SURFACE_MONET;

import android.util.ArrayMap;

import com.android.systemui.rr.island.render.IslandDismiss;
import com.android.systemui.rr.island.render.IslandSpectrum;
import com.android.systemui.rr.island.render.SpectrumPalette;

import java.util.Map;

/** The island's look, music and motion under one name: a value for each setting it fills in. */
final class IslandRemix {
    private static final int RR = 0;
    private static final int BOUNCY = 1;
    private static final int SMOOTH = 2;
    private static final int SNAPPY = 3;

    /** In the order of R.array.island_remix_entries. */
    static final IslandRemix[] ALL = {
            new IslandRemix(LOOK_HALO, SURFACE_GLASS, RIM_ACCENT, IslandDismiss.THROW, RR)
                    .live(IslandSpectrum.BARS, SpectrumPalette.CRIMSON),
            new IslandRemix(LOOK_GLASS, SURFACE_GLASS, RIM_OFF, IslandDismiss.CAMERA, SMOOTH)
                    .live(IslandSpectrum.AURORA, SpectrumPalette.AURORA),
            new IslandRemix(LOOK_HALO, SURFACE_GLASS, RIM_PRISM, IslandDismiss.VORTEX, BOUNCY)
                    .live(IslandSpectrum.ORBIT, SpectrumPalette.PRISM),
            new IslandRemix(LOOK_NEON, SURFACE_AMOLED, RIM_ACCENT, IslandDismiss.FLIP, SNAPPY)
                    .live(IslandSpectrum.HELIX, SpectrumPalette.CYBER),
            new IslandRemix(LOOK_HALO, SURFACE_AMOLED, RIM_ACTIVITY, IslandDismiss.VAPOR, RR)
                    .live(IslandSpectrum.PULSE, SpectrumPalette.SOLAR),
            new IslandRemix(LOOK_HALO, SURFACE_MONET, RIM_GREY, IslandDismiss.BOUNCE, SNAPPY)
                    .live(IslandSpectrum.MATRIX, SpectrumPalette.ACCENT),
            new IslandRemix(LOOK_HALO, SURFACE_GLASS, RIM_ACTIVITY, IslandDismiss.CAMERA, SMOOTH)
                    .live(IslandSpectrum.PEAKS, SpectrumPalette.ALBUM).tinted(),
            new IslandRemix(LOOK_HALO, SURFACE_AMOLED, RIM_OFF, IslandDismiss.THROW, RR),
    };

    final Map<String, Integer> values = new ArrayMap<>();

    private IslandRemix(int look, int surface, int rim, int exit, int feel) {
        values.put(IslandSettings.LOOK, look);
        values.put(IslandSettings.SURFACE, surface);
        values.put(IslandSettings.RIM, rim);
        values.put(IslandSettings.DISMISS_STYLE, exit);
        values.put(IslandSettings.FEEL, feel);
        values.put(IslandSettings.ALBUM_TINT, 0);
        values.put(IslandSettings.CALM_BARS, 0);
        values.put(IslandSettings.BARS, 0);
        values.put(IslandSettings.CARD_SPECTRUM, 0);
        values.put(IslandSettings.SPECTRUM_STYLE, IslandSpectrum.BARS);
        values.put(IslandSettings.SPECTRUM_COLOR, SpectrumPalette.ALBUM);
    }

    /** The bars follow the music, and so does a spectrum on its card. */
    private IslandRemix live(int style, int color) {
        values.put(IslandSettings.BARS, 1);
        values.put(IslandSettings.CARD_SPECTRUM, 1);
        values.put(IslandSettings.SPECTRUM_STYLE, style);
        values.put(IslandSettings.SPECTRUM_COLOR, color);
        return this;
    }

    private IslandRemix tinted() {
        values.put(IslandSettings.ALBUM_TINT, 1);
        return this;
    }

    int get(String key) {
        return values.get(key);
    }
}
