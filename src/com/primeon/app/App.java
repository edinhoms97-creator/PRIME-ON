package com.primeon.app;

import android.content.Context;
import android.content.SharedPreferences;

/** Global constants and preferences access. */
public final class App {

    public static final String PREFS = "primeon_prefs";

    public static final String KEY_PROFILES = "profiles";
    public static final String KEY_ACTIVE = "active_profile";
    public static final String KEY_UPDATE_URL = "update_url";
    public static final String KEY_SECTION = "section";
    /** Stored key of the Watch List (the old name is kept so saved lists keep working). */
    public static final String KEY_WATCH_LIST = "favorites_";
    public static final String KEY_HISTORY = "history_";
    public static final String KEY_LAST_UPDATE_CHECK = "last_update_check";

    /** How long to wait between automatic update checks. */
    public static final long UPDATE_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L;

    /** Keep in sync with apktool.yml (versionCode / versionName). */
    public static final int VERSION_CODE = 210;
    public static final String VERSION_NAME = "2.1.0";

    public static final String USER_AGENT = "PRIME ON/" + VERSION_NAME + " (Android)";

    /**
     * Endpoint used by the update checker. It must return a GitHub "latest release" JSON
     * (tag_name, html_url, assets[].browser_download_url). Releases must be tagged
     * "v<versionName>-<versionCode>", e.g. "v2.0.0-200".
     */
    public static final String DEFAULT_UPDATE_URL =
            "https://api.github.com/repos/edinhoms97-creator/PRIME-ON/releases/latest";

    /** Human-readable page listing every release (used when no direct link is available). */
    public static final String RELEASES_URL =
            "https://github.com/edinhoms97-creator/PRIME-ON/releases";

    private App() {
    }

    public static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
