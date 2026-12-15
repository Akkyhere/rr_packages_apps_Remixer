package com.resurrection.settings;

import android.content.Context;
import android.content.res.XmlResourceParser;
import android.os.Bundle;
import android.provider.SearchIndexableResource;
import android.util.Log;

import com.android.internal.rr.BypassChargeController;
import com.android.settings.R;
import com.android.settings.core.PreferenceXmlParserUtils;
import com.android.settings.core.PreferenceXmlParserUtils.MetadataFlag;
import com.android.settings.display.CustomizableLockScreenUtils;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;
import com.android.settingslib.search.SearchIndexableRaw;
import com.resurrection.settings.aod.AodSettings;
import com.resurrection.settings.backup.BackupSettings;
import com.resurrection.settings.chargereport.ChargeReportSettings;
import com.resurrection.settings.depth.DepthSettings;
import com.resurrection.settings.display.EyeComfortSettings;
import com.resurrection.settings.edgelight.EdgeLightSettings;
import com.resurrection.settings.gaming.GamingSettings;
import com.resurrection.settings.gestures.PieSettings;
import com.resurrection.settings.glass.GlassClockFragment;
import com.resurrection.settings.glass.LiquidGlassSettings;
import com.resurrection.settings.island.IslandSettings;
import com.resurrection.settings.nightstand.NightstandSettings;
import com.resurrection.settings.nowbar.NowBarSettings;
import com.resurrection.settings.nowbar.NowBarShowSettings;
import com.resurrection.settings.quickswitch.QuickSwitchSettings;
import com.resurrection.settings.sidebar.SidebarSettings;
import com.resurrection.settings.spoof.fragments.miscellaneous.PlayIntegrityFix;
import com.resurrection.settings.spoof.fragments.miscellaneous.TrickyStore;
import com.resurrection.settings.statusbar.DualRowSettings;

import org.xmlpull.v1.XmlPullParser;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Puts Remixer in Settings search. Every page is indexed under the fragment that shows it, and
 * an entry that opens a Remixer screen (fonts, volume panel, QS style...) opens that screen
 * straight from the result, through {@link RemixerSearchTrampoline}.
 */
@SearchIndexable
public class RemixerSearch {

    private static final String TAG = "RemixerSearch";
    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";

    /** Result keys for entries that open a screen: the entry's key after this. */
    static final String OPEN_PREFIX = "remixer_open:";
    static final String ACTION_OPEN = "com.resurrection.settings.action.SEARCH_OPEN";

    private static final class Page {
        final int xml;
        final Class<?> fragment;

        Page(int xml, Class<?> fragment) {
            this.xml = xml;
            this.fragment = fragment;
        }
    }

    private static List<Page> pages(Context context) {
        final List<Page> pages = new ArrayList<>();
        pages.add(new Page(R.xml.remixer_settings, RemixerSettings.class));
        for (RemixerSection.Section section : RemixerSection.Section.values()) {
            pages.add(new Page(section.xml, section.page));
        }
        if (AodSettings.isAvailable(context)) {
            pages.add(new Page(R.xml.remixer_aod, AodSettings.class));
        }
        if (QuickSwitchSettings.isAvailable()) {
            pages.add(new Page(R.xml.remixer_quick_switch, QuickSwitchSettings.class));
        }
        pages.add(new Page(R.xml.remixer_backup, BackupSettings.class));
        pages.add(new Page(R.xml.remixer_charge_report, ChargeReportSettings.class));
        pages.add(new Page(R.xml.remixer_depth, DepthSettings.class));
        pages.add(new Page(R.xml.remixer_dual_row, DualRowSettings.class));
        pages.add(new Page(R.xml.remixer_edge_light, EdgeLightSettings.class));
        pages.add(new Page(R.xml.remixer_eye_comfort, EyeComfortSettings.class));
        pages.add(new Page(R.xml.remixer_gaming, GamingSettings.class));
        pages.add(new Page(R.xml.remixer_glass_clock, GlassClockFragment.class));
        pages.add(new Page(R.xml.remixer_island, IslandSettings.class));
        pages.add(new Page(R.xml.remixer_liquid_glass, LiquidGlassSettings.class));
        pages.add(new Page(R.xml.remixer_nightstand, NightstandSettings.class));
        pages.add(new Page(R.xml.remixer_now_bar, NowBarSettings.class));
        pages.add(new Page(R.xml.remixer_now_bar_show, NowBarShowSettings.class));
        pages.add(new Page(R.xml.remixer_pie, PieSettings.class));
        pages.add(new Page(R.xml.remixer_sidebar, SidebarSettings.class));
        pages.add(new Page(R.xml.play_integrity_fix, PlayIntegrityFix.class));
        pages.add(new Page(R.xml.tricky_store, TrickyStore.class));
        return pages;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {

        @Override
        public List<SearchIndexableResource> getXmlResourcesToIndex(Context context,
                boolean enabled) {
            final List<SearchIndexableResource> resources = new ArrayList<>();
            for (Page page : pages(context)) {
                final SearchIndexableResource sir = new SearchIndexableResource(context);
                sir.xmlResId = page.xml;
                sir.className = page.fragment.getName();
                resources.add(sir);
            }
            return resources;
        }

        @Override
        public List<SearchIndexableRaw> getRawDataToIndex(Context context, boolean enabled) {
            final List<SearchIndexableRaw> raws = super.getRawDataToIndex(context, enabled);
            final Set<String> hidden = new HashSet<>(RemixerSection.unavailableKeys(context));
            final Set<String> seen = new HashSet<>();
            for (RemixerSection.Section section : RemixerSection.Section.values()) {
                for (Bundle entry : metadata(context, section.xml)) {
                    final String key = entry.getString(PreferenceXmlParserUtils.METADATA_KEY);
                    final String title = entry.getString(PreferenceXmlParserUtils.METADATA_TITLE);
                    if (key == null || title == null || hidden.contains(key) || !seen.add(key)
                            || RemixerSection.intentFor(context, key) == null) {
                        continue;
                    }
                    // The section hides it off the main thread; this is off it already.
                    if (key.equals("remixer_lockscreen_shortcuts")
                            && !CustomizableLockScreenUtils.isFeatureEnabled(context)) {
                        continue;
                    }
                    final SearchIndexableRaw raw = new SearchIndexableRaw(context);
                    raw.key = OPEN_PREFIX + key;
                    raw.title = title;
                    raw.summaryOn = entry.getString(PreferenceXmlParserUtils.METADATA_SUMMARY);
                    raw.keywords = entry.getString(PreferenceXmlParserUtils.METADATA_KEYWORDS);
                    raw.screenTitle = context.getString(section.title);
                    raw.intentAction = ACTION_OPEN;
                    raw.intentTargetPackage = context.getPackageName();
                    raw.intentTargetClass = RemixerSearchTrampoline.class.getName();
                    raws.add(raw);
                }
            }
            return raws;
        }

        @Override
        public List<String> getNonIndexableKeys(Context context) {
            final List<String> keys = super.getNonIndexableKeys(context);
            // Entries that open a screen are indexed above as rows that open it directly.
            for (RemixerSection.Section section : RemixerSection.Section.values()) {
                for (Bundle entry : metadata(context, section.xml)) {
                    final String key = entry.getString(PreferenceXmlParserUtils.METADATA_KEY);
                    if (RemixerSection.intentFor(context, key) != null) {
                        keys.add(key);
                    }
                }
            }
            for (String key : RemixerSection.unavailableKeys(context)) {
                for (RemixerSection.Section section : RemixerSection.Section.values()) {
                    keys.addAll(keysUnder(context, section.xml, key));
                }
            }
            if (!EyeComfortSettings.isPwmSupported(context)) {
                keys.addAll(keysUnder(context, R.xml.remixer_eye_comfort,
                        "eye_comfort_pwm_category"));
            }
            if (!GamingSettings.isBypassSupported(context)) {
                keys.addAll(keysUnder(context, R.xml.remixer_gaming, "gaming_bypass"));
            }
            if (!GamingSettings.hasRefreshChoice(context)) {
                keys.addAll(keysUnder(context, R.xml.remixer_gaming, "gaming_refresh"));
            }
            if (!AodSettings.isMinModeSupported(context)) {
                keys.add("rr_aod_minmode_enabled");
            }
            if (!BypassChargeController.isSupported(context)) {
                keys.add("charge_report_limit");
            }
            if (!QuickLaunchActivity.isSupported(context)) {
                keys.add("now_bar_above_fingerprint");
            }
            return keys;
        }
    };

    private static List<Bundle> metadata(Context context, int xml) {
        try {
            return PreferenceXmlParserUtils.extractMetadata(context, xml,
                    MetadataFlag.FLAG_NEED_KEY | MetadataFlag.FLAG_NEED_PREF_TITLE
                            | MetadataFlag.FLAG_NEED_PREF_SUMMARY
                            | MetadataFlag.FLAG_NEED_KEYWORDS);
        } catch (Exception e) {
            Log.w(TAG, "Can't read " + context.getResources().getResourceEntryName(xml), e);
            return new ArrayList<>();
        }
    }

    /** The key and every key inside it, if the page has it. */
    private static List<String> keysUnder(Context context, int xml, String key) {
        final List<String> keys = new ArrayList<>();
        final XmlResourceParser parser = context.getResources().getXml(xml);
        try {
            // Depth of the matching element while inside it, 0 before.
            int inside = 0;
            int type;
            while ((type = parser.next()) != XmlPullParser.END_DOCUMENT) {
                if (type == XmlPullParser.END_TAG) {
                    if (parser.getDepth() == inside) {
                        break;
                    }
                    continue;
                }
                if (type != XmlPullParser.START_TAG) {
                    continue;
                }
                final String found = parser.getAttributeValue(ANDROID_NS, "key");
                if (inside == 0 && key.equals(found)) {
                    inside = parser.getDepth();
                }
                if (inside != 0 && found != null) {
                    keys.add(found);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Can't read " + context.getResources().getResourceEntryName(xml), e);
        } finally {
            parser.close();
        }
        return keys;
    }
}
