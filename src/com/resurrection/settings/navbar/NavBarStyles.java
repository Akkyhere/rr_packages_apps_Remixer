/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.resurrection.settings.navbar;

import android.content.Context;
import android.content.om.IOverlayManager;
import android.content.om.OverlayInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.UserHandle;

import com.android.settings.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

final class NavBarStyles {
    static final int GROUP_RR = 0;
    static final int GROUP_CRDROID = 1;
    static final int GROUP_MORE = 2;
    static final String[] ICONS = {"ic_sysbar_back", "ic_sysbar_home", "ic_sysbar_recent"};
    static final String ARROW_START = "ic_sysbar_rr_arrow_start";
    static final String ARROW_END = "ic_sysbar_rr_arrow_end";

    private static final String CATEGORY = "android.theme.customization.navbar";
    private static final String LAUNCHER = "com.android.launcher3";
    private static final String PIXEL_LAUNCHER = "com.google.android.apps.nexuslauncher";
    private static final String PIXEL = ".pixel";
    private static final String CR = "com.android.system.navbar.";
    private static final String RR = "com.resurrection.theme.navbar.";
    private static final String APACHE = "Apache 2.0";

    private static final String[] PACKAGES = {null, RR + "remix", RR + "rrlogo",
            CR + "android", CR + "asus", CR + "dora", CR + "moto", CR + "nexus", CR + "old",
            CR + "oneplus", CR + "oneui", CR + "sammy", CR + "tecno",
            CR + "aurora", CR + "gradicon", CR + "plumpy", CR + "moto.modern",
            CR + "pixelhola", CR + "xperia"};
    private static final String[] NAMES = {"RR", "Remix", "RR logo",
            "Android", "Asus", "Dora", "Moto", "Nexus", "Old",
            "OnePlus", "One UI", "Sammy", "Tecno Camon",
            "Aurora", "Gradicon", "Plumpy", "Moto Modern",
            "Pixel Hola", "Xperia"};
    private static final int[] KINDS = {0, 1, 2, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3, 4, 4, 4, 5, 6, 6};
    private static final int OTHER = 7;
    private static final int[] SOURCES = {R.string.navbar_style_src_rr,
            R.string.navbar_style_src_remix, R.string.navbar_style_src_rrlogo,
            R.string.navbar_style_src_crdroid, R.string.navbar_style_src_iconify,
            R.string.navbar_style_src_chara, R.string.navbar_style_src_cypher,
            R.string.navbar_style_src_other};
    private static final String[] LICENSES = {APACHE, APACHE, APACHE, APACHE, "GPL-3.0",
            APACHE, APACHE, null};
    private static final String[] SHORTS = {null, null, null, "crDroid", "Iconify", "CharaROM",
            "CypherOS", null};

    static final class Style {
        final String pkg;
        final String name;
        final String shortLabel;
        final String source;
        final int group;
        int number;

        Style(Context context, String pkg, String name, int kind) {
            this.pkg = pkg;
            this.name = name;
            group = kind < 3 ? GROUP_RR : kind == 3 ? GROUP_CRDROID : GROUP_MORE;
            String label = SHORTS[kind];
            if (label == null) {
                label = context.getString(kind == 0 ? R.string.navbar_style_short_default
                        : kind == OTHER ? R.string.navbar_style_short_other
                        : R.string.navbar_style_short_rr);
            }
            shortLabel = label;
            String from = context.getString(SOURCES[kind]);
            source = LICENSES[kind] == null ? from
                    : context.getString(R.string.navbar_style_source, from, LICENSES[kind]);
        }
    }

    private NavBarStyles() {
    }

    static IOverlayManager overlayManager() {
        return IOverlayManager.Stub.asInterface(ServiceManager.getService(Context.OVERLAY_SERVICE));
    }

    static List<Style> load(Context context, IOverlayManager om) {
        List<String> installed = new ArrayList<>();
        for (OverlayInfo info : overlays(om, LAUNCHER)) {
            installed.add(info.packageName);
        }
        List<Style> list = new ArrayList<>();
        for (int i = 0; i < PACKAGES.length; i++) {
            if (PACKAGES[i] == null || installed.remove(PACKAGES[i])) {
                list.add(new Style(context, PACKAGES[i], NAMES[i], KINDS[i]));
            }
        }
        PackageManager pm = context.getPackageManager();
        List<Style> extra = new ArrayList<>();
        for (String pkg : installed) {
            extra.add(new Style(context, pkg, label(pm, pkg), OTHER));
        }
        extra.sort(Comparator.comparing((Style s) -> s.name, String.CASE_INSENSITIVE_ORDER));
        list.addAll(extra);
        for (int i = 0; i < list.size(); i++) {
            list.get(i).number = i + 1;
        }
        return list;
    }

    static String applied(IOverlayManager om) {
        for (OverlayInfo info : overlays(om, LAUNCHER)) {
            if (info.isEnabled()) {
                return info.packageName;
            }
        }
        return null;
    }

    static String currentName(Context context) {
        String pkg = applied(overlayManager());
        int index = Arrays.asList(PACKAGES).indexOf(pkg);
        return index >= 0 ? NAMES[index] : label(context.getPackageManager(), pkg);
    }

    static void apply(IOverlayManager om, String pkg) throws RemoteException {
        if (om == null) {
            throw new RemoteException("overlay service missing");
        }
        enable(om, LAUNCHER, pkg);
        enable(om, PIXEL_LAUNCHER, pkg == null ? null : pkg + PIXEL);
    }

    private static void enable(IOverlayManager om, String target, String pkg)
            throws RemoteException {
        int user = UserHandle.myUserId();
        List<OverlayInfo> list = overlays(om, target);
        for (OverlayInfo info : list) {
            if (info.packageName.equals(pkg)) {
                om.setEnabledExclusiveInCategory(pkg, user);
                return;
            }
        }
        for (OverlayInfo info : list) {
            if (info.isEnabled()) {
                om.setEnabled(info.packageName, false, user);
            }
        }
    }

    private static List<OverlayInfo> overlays(IOverlayManager om, String target) {
        List<OverlayInfo> list = new ArrayList<>();
        if (om == null) {
            return list;
        }
        try {
            for (OverlayInfo info : om.getOverlayInfosForTarget(target, UserHandle.myUserId())) {
                if (CATEGORY.equals(info.category)) {
                    list.add(info);
                }
            }
        } catch (RemoteException ignored) {
        }
        return list;
    }

    private static String label(PackageManager pm, String pkg) {
        try {
            return pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    static Resources resources(Context context, String pkg) {
        PackageManager pm = context.getPackageManager();
        try {
            if (pkg != null) {
                return pm.getResourcesForApplication(pkg);
            }
            ApplicationInfo info = new ApplicationInfo(pm.getApplicationInfo(LAUNCHER, 0));
            info.overlayPaths = null;
            info.resourceDirs = null;
            return pm.getResourcesForApplication(info);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    static Drawable icon(Resources res, String pkg, String name) {
        if (res == null) {
            return null;
        }
        int id = res.getIdentifier(name, "drawable", pkg == null ? LAUNCHER : pkg);
        try {
            return id == 0 ? null : res.getDrawable(id, null).mutate();
        } catch (Resources.NotFoundException e) {
            return null;
        }
    }
}
