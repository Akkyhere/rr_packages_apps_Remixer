package com.resurrection.settings;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import com.android.settings.R;
import com.android.settings.SettingsActivity;

/**
 * Opens the Remixer screen a search result points at. Settings search starts results from its
 * own app, so the result names this exported activity and the entry's key, and the screens
 * themselves stay unexported.
 */
public class RemixerSearchTrampoline extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final String key = getIntent().getStringExtra(SettingsActivity.EXTRA_FRAGMENT_ARG_KEY);
        final Intent target = key != null && key.startsWith(RemixerSearch.OPEN_PREFIX)
                ? RemixerSection.intentFor(this,
                        key.substring(RemixerSearch.OPEN_PREFIX.length()))
                : null;
        if (target != null) {
            try {
                startActivity(target);
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, R.string.missing_app, Toast.LENGTH_SHORT).show();
            }
        }
        finish();
    }
}
