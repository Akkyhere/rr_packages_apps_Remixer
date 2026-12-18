/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.island;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.AttributeSet;
import android.view.ContextThemeWrapper;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settingslib.utils.ThreadUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

/** The apps the island leaves out, picked from every app with an icon. */
public class IslandAppsPreference extends Preference {
    private record App(String pkg, String name) {}

    private boolean mAttached;
    private boolean mLoading;
    private AlertDialog mDialog;

    public IslandAppsPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPersistent(false);
        count();
    }

    private void count() {
        final int hidden = IslandShowsPreference.readIds(getContext(), getKey()).size();
        setSummary(hidden == 0 ? getContext().getString(R.string.island_apps_none)
                : getContext().getResources().getQuantityString(R.plurals.island_apps_hidden,
                        hidden, hidden));
    }

    @Override
    public void onAttached() {
        super.onAttached();
        mAttached = true;
    }

    @Override
    public void onDetached() {
        mAttached = false;
        if (mDialog != null) {
            mDialog.dismiss();
        }
        super.onDetached();
    }

    @Override
    protected void onClick() {
        if (mLoading) {
            return;
        }
        mLoading = true;
        final Set<String> hidden = IslandShowsPreference.readIds(getContext(), getKey());
        ThreadUtils.postOnBackgroundThread(() -> {
            final List<App> apps = load(hidden);
            ThreadUtils.postOnMainThread(() -> {
                mLoading = false;
                if (mAttached) {
                    show(apps, hidden);
                }
            });
        });
    }

    /** The hidden ones first. */
    private List<App> load(Set<String> hidden) {
        final PackageManager pm = getContext().getPackageManager();
        final Intent launcher = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER);
        final Map<String, App> apps = new HashMap<>();
        for (ResolveInfo info : pm.queryIntentActivities(launcher, 0)) {
            apps.computeIfAbsent(info.activityInfo.packageName,
                    pkg -> new App(pkg, info.loadLabel(pm).toString()));
        }
        final List<App> sorted = new ArrayList<>(apps.values());
        sorted.sort(Comparator.comparing((App app) -> !hidden.contains(app.pkg))
                .thenComparing(App::name, Collator.getInstance()));
        return sorted;
    }

    private void show(List<App> apps, Set<String> hidden) {
        final CharSequence[] names = new CharSequence[apps.size()];
        final boolean[] checked = new boolean[names.length];
        for (int i = 0; i < names.length; i++) {
            names[i] = apps.get(i).name;
            checked[i] = hidden.contains(apps.get(i).pkg);
        }
        final Context themed = new ContextThemeWrapper(getContext(),
                com.google.android.material.R.style.Theme_Material3_DynamicColors_DayNight);
        final AlertDialog.Builder dialog = new MaterialAlertDialogBuilder(themed,
                R.style.ThemeOverlay_Remixer_AlertDialog)
                .setTitle(getTitle())
                .setMultiChoiceItems(names, checked, (d, which, on) -> checked[which] = on)
                .setPositiveButton(android.R.string.ok, (d, which) -> {
                    final StringJoiner picked = new StringJoiner(",");
                    for (int i = 0; i < checked.length; i++) {
                        if (checked[i]) {
                            picked.add(apps.get(i).pkg);
                        }
                    }
                    write(picked.toString());
                })
                .setNegativeButton(android.R.string.cancel, null);
        if (!hidden.isEmpty()) {
            dialog.setNeutralButton(R.string.action_reset, (d, which) -> write(""));
        }
        mDialog = dialog.show();
    }

    private void write(String picked) {
        Settings.System.putStringForUser(getContext().getContentResolver(), getKey(), picked,
                UserHandle.USER_CURRENT);
        count();
    }
}
