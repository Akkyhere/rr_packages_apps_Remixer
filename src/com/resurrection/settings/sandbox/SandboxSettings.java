/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.sandbox;

import android.app.AlertDialog;
import android.app.AxSandboxManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.TypedValue;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.ColorUtils;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.resurrection.settings.RemixerChipRow;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sandbox Apps page. Package and icon work stays off the main thread.
 * The settings observer is removed when the page is left.
 */
public class SandboxSettings extends SettingsPreferenceFragment {
    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final ExecutorService mLoader = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "rr-sandbox-icons");
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        return thread;
    });
    private final List<Bitmap> mOwnedIcons = new ArrayList<>();
    private final List<AppRow> mRows = new ArrayList<>();
    private final ContentObserver mObserver = new ContentObserver(mMain) {
        @Override
        public void onChange(boolean selfChange) {
            if (!mWriting) refreshFlags();
        }
    };

    private AxSandboxManager mManager;
    private int mUserId;
    private boolean mWatching;
    private boolean mWriting;
    private String mQuery = "";
    private boolean mOnlySandboxed;
    private Flags mFlags = new Flags();
    private TextView mStatus;
    private RemixerChipRow mChips;
    private TextView mFilterAll;
    private TextView mFilterOn;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(getPrefContext());
        setPreferenceScreen(screen);
        screen.addPreference(new HeaderPreference(getPrefContext()));
        mUserId = UserHandle.myUserId();
        mManager = getPrefContext().getSystemService(AxSandboxManager.class);
        if (mManager != null) loadApps(getPrefContext());
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mManager == null || mWatching) return;
        Uri uri = Settings.Secure.getUriFor(AxSandboxManager.SETTING_SANDBOX_CONFIG);
        getContentResolver().registerContentObserver(uri, false, mObserver, mUserId);
        mWatching = true;
    }

    @Override
    public void onPause() {
        if (mWatching) {
            getContentResolver().unregisterContentObserver(mObserver);
            mWatching = false;
        }
        super.onPause();
    }

    @Override
    public void onDestroy() {
        mLoader.shutdownNow();
        mRows.clear();
        for (Bitmap bitmap : mOwnedIcons) {
            if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
        }
        mOwnedIcons.clear();
        super.onDestroy();
    }

    @Override
    public int getMetricsCategory() {
        return 46;
    }

    private final class HeaderPreference extends Preference {
        HeaderPreference(Context context) {
            super(context);
            setLayoutResource(R.layout.remixer_sandbox_header);
            setSelectable(false);
            setKey("sandbox_header");
        }

        @Override
        public void onBindViewHolder(PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            mStatus = (TextView) holder.findViewById(R.id.sandbox_status);
            mChips = (RemixerChipRow) holder.findViewById(R.id.sandbox_chips);
            mFilterAll = (TextView) holder.findViewById(R.id.sandbox_filter_all);
            mFilterOn = (TextView) holder.findViewById(R.id.sandbox_filter_on);
            if (mManager == null && mStatus != null) {
                mStatus.setText(R.string.sandbox_unavailable);
            }
            bindHeader(mFlags);
            paintFilters();
            EditText search = (EditText) holder.findViewById(R.id.sandbox_search);
            search.setBackground(chipDrawable(getContext(), false));
            if (search.getTag() == null) {
                search.setTag(Boolean.TRUE);
                search.setText(mQuery);
                mFilterAll.setOnClickListener(v -> setFilter(false));
                mFilterOn.setOnClickListener(v -> setFilter(true));
                search.addTextChangedListener(new TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                    }

                    @Override
                    public void onTextChanged(CharSequence s, int start, int before, int count) {
                        mQuery = s == null ? "" : s.toString().trim().toLowerCase(Locale.ROOT);
                        applyFilter();
                    }

                    @Override
                    public void afterTextChanged(Editable s) {
                    }
                });
            }
        }
    }

    private void loadApps(Context context) {
        final int density = context.getResources().getDisplayMetrics().densityDpi;
        final int iconPx = dp(context, 40);
        final LauncherApps launcherApps = context.getSystemService(LauncherApps.class);
        mLoader.execute(() -> {
            List<LauncherActivityInfo> activities = launcherApps.getActivityList(
                    null, UserHandle.of(mUserId));
            List<AppModel> models = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            if (activities != null) {
                for (LauncherActivityInfo info : activities) {
                    if (info == null || !seen.add(info.getComponentName().getPackageName())) {
                        continue;
                    }
                    AppModel model = new AppModel();
                    model.packageName = info.getComponentName().getPackageName();
                    model.component = info.getComponentName();
                    CharSequence label = info.getLabel();
                    model.label = label == null ? model.packageName : label.toString();
                    Drawable icon = info.getIcon(density);
                    if (icon != null) {
                        model.icon = copyIcon(context, icon, iconPx);
                    }
                    models.add(model);
                }
            }
            models.sort(Comparator.comparing(model -> model.label.toLowerCase(Locale.ROOT)));
            Flags flags = readFlags();
            mMain.post(() -> {
                mFlags = flags;
                publish(context, models, flags);
            });
        });
    }

    private void publish(Context context, List<AppModel> models, Flags flags) {
        if (!isAdded()) {
            for (AppModel model : models) {
                if (model.icon != null && !model.icon.isRecycled()) model.icon.recycle();
            }
            return;
        }
        mRows.clear();
        for (AppModel model : models) {
            if (model.icon != null) mOwnedIcons.add(model.icon);
            AppRow row = new AppRow(context, model);
            row.apply(flags);
            mRows.add(row);
        }
        applyFilter();
        bindHeader(flags);
    }

    private void refreshFlags() {
        mLoader.execute(() -> {
            Flags flags = readFlags();
            mMain.post(() -> {
                if (!isAdded()) return;
                mFlags = flags;
                for (AppRow row : mRows) row.apply(flags);
                bindHeader(flags);
            });
        });
    }

    private Flags readFlags() {
        Flags flags = new Flags();
        if (mManager == null) return flags;
        try {
            flags.sandboxed.addAll(mManager.getSandboxedPackages(mUserId));
            flags.locked.addAll(mManager.getLockedPackages(mUserId));
            for (String pkg : flags.sandboxed) {
                if (mManager.isSandboxDataIsolationEnabled(pkg, mUserId)) flags.isolated.add(pkg);
                if (mManager.isNotificationQuiet(pkg, mUserId)) flags.quiet.add(pkg);
            }
        } catch (RuntimeException ignored) {
        }
        return flags;
    }

    private void bindHeader(Flags flags) {
        if (mStatus == null || mChips == null) return;
        int apps = flags.sandboxed.size();
        mStatus.setText(apps == 0 ? getString(R.string.sandbox_status_idle)
                : getString(R.string.sandbox_status_active));
        mChips.removeAllViews();
        heroChip(getString(R.string.sandbox_stat_apps, apps));
        heroChip(getString(R.string.sandbox_stat_storage, flags.isolated.size()));
        heroChip(getString(R.string.sandbox_stat_quiet, flags.quiet.size()));
    }

    private void heroChip(String text) {
        TextView chip = new TextView(mChips.getContext());
        chip.setText(text);
        chip.setTextColor(0xFFFFFFFF);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setSingleLine(true);
        chip.setMinHeight(dp(mChips.getContext(), 32));
        chip.setPaddingRelative(dp(mChips.getContext(), 12), 0, dp(mChips.getContext(), 12), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x1FFFFFFF);
        bg.setCornerRadius(dp(mChips.getContext(), 16));
        chip.setBackground(bg);
        mChips.addView(chip);
    }

    private void setFilter(boolean sandboxedOnly) {
        mOnlySandboxed = sandboxedOnly;
        paintFilters();
        applyFilter();
    }

    private void paintFilters() {
        if (mFilterAll == null || mFilterOn == null) return;
        mFilterAll.setBackground(chipDrawable(mFilterAll.getContext(), !mOnlySandboxed));
        mFilterOn.setBackground(chipDrawable(mFilterOn.getContext(), mOnlySandboxed));
    }

    private static GradientDrawable chipDrawable(Context context, boolean selected) {
        int fill = context.getColor(
                com.android.internal.R.color.materialColorSurfaceContainerHigh);
        if (selected) {
            int accent = context.getColor(android.R.color.system_accent1_500);
            fill = ColorUtils.setAlphaComponent(accent, 0x33);
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(context, 16));
        return bg;
    }

    private void applyFilter() {
        PreferenceScreen screen = getPreferenceScreen();
        if (screen == null) return;
        for (int i = screen.getPreferenceCount() - 1; i >= 0; i--) {
            if (screen.getPreference(i) instanceof AppRow) {
                screen.removePreference(screen.getPreference(i));
            }
        }
        for (AppRow row : mRows) {
            if (mOnlySandboxed && !row.mSandboxed) continue;
            if (mQuery.isEmpty() || row.mModel.label.toLowerCase(Locale.ROOT).contains(mQuery)
                    || row.mModel.packageName.toLowerCase(Locale.ROOT).contains(mQuery)) {
                screen.addPreference(row);
            }
        }
    }

    private void write(Runnable action) {
        mWriting = true;
        try {
            action.run();
        } catch (RuntimeException e) {
            Toast.makeText(getPrefContext(), R.string.sandbox_unavailable, Toast.LENGTH_SHORT).show();
        } finally {
            mWriting = false;
        }
        refreshFlags();
    }

    private Bitmap copyIcon(Context context, Drawable drawable, int size) {
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, size, size);
        drawable.draw(canvas);
        return bitmap;
    }

    private static TextView label(Context context, String text, int sp, int color) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setPadding(0, 4, 0, 4);
        return view;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private final class AppRow extends Preference {
        private final AppModel mModel;
        private boolean mSandboxed;
        private String mBadge;

        AppRow(Context context, AppModel model) {
            super(context);
            mModel = model;
            setTitle(model.label);
            setKey("sandbox_" + model.packageName);
            setWidgetLayoutResource(R.layout.remixer_sandbox_switch);
            if (model.icon != null) {
                setIcon(new BitmapDrawable(context.getResources(), model.icon));
            }
            setOnPreferenceClickListener(preference -> {
                showDetails();
                return true;
            });
        }

        void apply(Flags flags) {
            mSandboxed = flags.sandboxed.contains(mModel.packageName);
            boolean share = mSandboxed && !flags.isolated.contains(mModel.packageName);
            boolean quiet = flags.quiet.contains(mModel.packageName);
            boolean locked = flags.locked.contains(mModel.packageName);
            if (!mSandboxed) {
                mBadge = null;
                setSummary(R.string.sandbox_row_summary_off);
            } else {
                StringBuilder summary = new StringBuilder(getContext().getString(
                        R.string.sandbox_row_summary_on));
                if (locked) {
                    mBadge = getContext().getString(R.string.sandbox_badge_lock);
                } else if (quiet) {
                    mBadge = getContext().getString(R.string.sandbox_badge_quiet);
                } else if (share) {
                    mBadge = getContext().getString(R.string.sandbox_badge_share);
                } else {
                    mBadge = getContext().getString(R.string.sandbox_badge_on);
                }
                if (share) summary.append(" · ").append(getContext().getString(
                        R.string.sandbox_detail_share));
                if (!quiet) summary.append(" · ").append(getContext().getString(
                        R.string.sandbox_detail_notifications));
                if (locked) summary.append(" · ").append(getContext().getString(
                        R.string.sandbox_detail_lock));
                setSummary(summary.toString());
            }
            notifyChanged();
        }

        @Override
        public void onBindViewHolder(PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            TextView badge = (TextView) holder.findViewById(R.id.sandbox_badge);
            if (badge != null) {
                badge.setText(mBadge);
                badge.setVisibility(mBadge == null ? View.GONE : View.VISIBLE);
            }
            Switch toggle = (Switch) holder.findViewById(R.id.sandbox_switch);
            if (toggle == null) return;
            toggle.setOnCheckedChangeListener(null);
            toggle.setChecked(mSandboxed);
            toggle.setOnCheckedChangeListener((CompoundButton button, boolean checked) -> {
                if (checked == mSandboxed) return;
                setSandboxed(checked);
            });
        }

        private void setSandboxed(boolean enabled) {
            write(() -> {
                if (enabled) {
                    mManager.addSandboxedPackage(mModel.packageName, mUserId);
                    mManager.setSandboxDataIsolationEnabled(mModel.packageName, true, mUserId);
                } else {
                    mManager.removeSandboxedPackage(mModel.packageName, mUserId);
                    mManager.setSandboxDataIsolationEnabled(mModel.packageName, false, mUserId);
                    mManager.setNotificationQuiet(mModel.packageName, false, mUserId);
                    mManager.removeLockedApp(mModel.packageName, mUserId);
                }
            });
        }

        private void showDetails() {
            Context context = getContext();
            Flags flags = mFlags;
            boolean sandboxed = flags.sandboxed.contains(mModel.packageName);
            LinearLayout layout = new LinearLayout(context);
            layout.setOrientation(LinearLayout.VERTICAL);
            int pad = dp(context, 20);
            layout.setPadding(pad, dp(context, 8), pad, 0);
            Switch share = row(context, layout, R.string.sandbox_detail_share,
                    R.string.sandbox_detail_share_summary,
                    sandboxed && !flags.isolated.contains(mModel.packageName));
            Switch notifications = row(context, layout, R.string.sandbox_detail_notifications,
                    R.string.sandbox_detail_notifications_summary,
                    sandboxed && !flags.quiet.contains(mModel.packageName));
            Switch lock = row(context, layout, R.string.sandbox_detail_lock,
                    R.string.sandbox_detail_lock_summary,
                    flags.locked.contains(mModel.packageName));
            share.setEnabled(sandboxed);
            notifications.setEnabled(sandboxed);
            new AlertDialog.Builder(context)
                    .setTitle(mModel.label)
                    .setView(layout)
                    .setPositiveButton(android.R.string.ok, (dialog, which) -> saveDetails(
                            share.isChecked(), notifications.isChecked(), lock.isChecked()))
                    .setNeutralButton(R.string.sandbox_launch, (dialog, which) -> {
                        saveDetails(share.isChecked(), notifications.isChecked(), lock.isChecked());
                        launch();
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        }

        private void saveDetails(boolean share, boolean notifications, boolean lock) {
            write(() -> {
                if (!mManager.isPackageSandboxed(mModel.packageName, mUserId)) return;
                mManager.setSandboxDataIsolationEnabled(mModel.packageName, !share, mUserId);
                mManager.setNotificationQuiet(mModel.packageName, !notifications, mUserId);
                if (lock) {
                    mManager.addLockedApp(mModel.packageName, mUserId);
                } else {
                    mManager.removeLockedApp(mModel.packageName, mUserId);
                }
            });
        }

        private void launch() {
            if (mModel.component == null) {
                Toast.makeText(getContext(), R.string.sandbox_no_launch, Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(mModel.component)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                getContext().startActivity(intent);
            } catch (RuntimeException e) {
                Toast.makeText(getContext(), R.string.sandbox_no_launch, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private static Switch row(Context context, LinearLayout parent, int title, int summary,
            boolean checked) {
        LinearLayout line = new LinearLayout(context);
        line.setOrientation(LinearLayout.VERTICAL);
        line.setPadding(0, dp(context, 10), 0, dp(context, 10));
        TextView titleView = label(context, context.getString(title), 16,
                context.getColor(com.android.internal.R.color.materialColorOnSurface));
        TextView summaryView = label(context, context.getString(summary), 13,
                context.getColor(com.android.internal.R.color.materialColorOnSurfaceVariant));
        Switch toggle = new Switch(context);
        toggle.setChecked(checked);
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(titleView, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        header.addView(toggle);
        line.addView(header);
        line.addView(summaryView);
        parent.addView(line);
        return toggle;
    }

    private static final class AppModel {
        String packageName;
        String label;
        android.content.ComponentName component;
        Bitmap icon;
    }

    private static final class Flags {
        final Set<String> sandboxed = new HashSet<>();
        final Set<String> isolated = new HashSet<>();
        final Set<String> quiet = new HashSet<>();
        final Set<String> locked = new HashSet<>();
    }
}
