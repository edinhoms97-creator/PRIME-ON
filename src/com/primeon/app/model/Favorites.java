package com.primeon.app.model;

import android.content.Context;
import android.content.SharedPreferences;

import com.primeon.app.App;

import org.json.JSONArray;

import java.util.LinkedHashSet;
import java.util.Set;

/** Per-profile favorites (channels, movies and series). */
public class Favorites {

    private final SharedPreferences prefs;
    private final String profileId;
    private final Set<String> keys = new LinkedHashSet<String>();

    public Favorites(Context context, String profileId) {
        this.prefs = App.prefs(context);
        this.profileId = profileId == null ? "" : profileId;
        String raw = prefs.getString(App.KEY_FAVORITES + this.profileId, "[]");
        try {
            JSONArray arr = new JSONArray(raw == null ? "[]" : raw);
            for (int i = 0; i < arr.length(); i++) {
                String k = arr.optString(i, "");
                if (k.length() > 0) {
                    keys.add(k);
                }
            }
        } catch (Exception ignored) {
            // corrupted data: start empty
        }
    }

    private void save() {
        JSONArray arr = new JSONArray();
        for (String k : keys) {
            arr.put(k);
        }
        prefs.edit().putString(App.KEY_FAVORITES + profileId, arr.toString()).apply();
    }

    public static String key(String type, int id) {
        return type + ":" + id;
    }

    public boolean has(String key) {
        return keys.contains(key);
    }

    public boolean toggle(String key) {
        boolean added;
        if (keys.contains(key)) {
            keys.remove(key);
            added = false;
        } else {
            keys.add(key);
            added = true;
        }
        save();
        return added;
    }

    public int size() {
        return keys.size();
    }
}
