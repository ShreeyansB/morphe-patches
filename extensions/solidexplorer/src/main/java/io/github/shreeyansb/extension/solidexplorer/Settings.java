package io.github.shreeyansb.extension.solidexplorer;

import android.content.SharedPreferences;
import android.util.Log;

import pl.solidexplorer.SEApp;

/**
 * Reads the settings added by the patches. They are stored in the preferences of the app,
 * so the settings screen of the app can change them.
 */
final class Settings {
    private static final String TAG = "MorpheSolidExplorer";

    private Settings() {
    }

    static boolean getBoolean(String key, boolean defaultValue) {
        try {
            SharedPreferences preferences = SEApp.getPreferences();
            return preferences == null ? defaultValue : preferences.getBoolean(key, defaultValue);
        } catch (Throwable ex) {
            Log.e(TAG, "Could not read setting: " + key, ex);
            return defaultValue;
        }
    }
}
