package com.primeon.app.net;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.primeon.app.App;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Checks the GitHub "latest release" of the project. Releases are tagged
 * {@code v<versionName>-<versionCode>}; any release whose code is greater than the running
 * one is offered as an update. Callbacks are delivered on the main thread.
 */
public final class UpdateChecker {

    public interface Callback {
        void onResult(boolean updateAvailable, String versionName, int versionCode, String notes, String url);

        void onError(String message);
    }

    private static final ExecutorService POOL = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private UpdateChecker() {
    }

    public static void check(final Callback cb) {
        POOL.execute(new Runnable() {
            public void run() {
                try {
                    String json = new XtreamApi(null).fetch(App.DEFAULT_UPDATE_URL);
                    JSONObject o = new JSONObject(json);
                    String tag = o.optString("tag_name", "");
                    String[] parts = parseTag(tag);
                    final String name = parts[0];
                    final int code = parseCode(parts[1]);
                    final String notes = o.optString("body", "");
                    final String url = o.optString("html_url", App.RELEASES_URL);
                    final boolean newer = code > App.VERSION_CODE;
                    MAIN.post(new Runnable() {
                        public void run() {
                            cb.onResult(newer, name, code, notes, url);
                        }
                    });
                } catch (final Exception e) {
                    final String message = XtreamApi.describe(e);
                    MAIN.post(new Runnable() {
                        public void run() {
                            cb.onError(message);
                        }
                    });
                }
            }
        });
    }

    /** "v2.0.0-200" -> {"2.0.0", "200"}; "2.0.0" -> {"2.0.0", "0"}. */
    static String[] parseTag(String tag) {
        String t = tag == null ? "" : tag.trim();
        if (t.startsWith("v") || t.startsWith("V")) {
            t = t.substring(1);
        }
        int dash = t.lastIndexOf('-');
        if (dash > 0) {
            return new String[]{t.substring(0, dash), t.substring(dash + 1)};
        }
        return new String[]{t, "0"};
    }

    private static int parseCode(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    public static void open(Activity activity, String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        } catch (Exception e) {
            // No browser available: nothing else we can do.
        }
    }
}
