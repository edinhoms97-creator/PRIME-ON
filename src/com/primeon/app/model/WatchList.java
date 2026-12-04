package com.primeon.app.model;

import android.content.Context;
import android.content.SharedPreferences;

import com.primeon.app.App;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Per-profile Watch List: the live channels ("l"), movies ("m") and series ("s") the user
 * saved. The list is an ordered JSON array of "type:id" keys in SharedPreferences, so it
 * keeps the order in which the items were added and survives restarts.
 */
public class WatchList {

    public static final String TYPE_LIVE = "l";
    public static final String TYPE_MOVIE = "m";
    public static final String TYPE_SERIES = "s";

    private final SharedPreferences prefs;
    private final String profileId;
    private final Set<String> keys = new LinkedHashSet<String>();

    public WatchList(Context context, String profileId) {
        this.prefs = App.prefs(context);
        this.profileId = profileId == null ? "" : profileId;
        String raw = prefs.getString(App.KEY_WATCH_LIST + this.profileId, "[]");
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
        prefs.edit().putString(App.KEY_WATCH_LIST + profileId, arr.toString()).apply();
    }

    public static String key(String type, int id) {
        return type + ":" + id;
    }

    public boolean has(String key) {
        return keys.contains(key);
    }

    public boolean has(String type, int id) {
        return keys.contains(key(type, id));
    }

    /** Adds or removes {@code key}; returns true when the item is now in the list. */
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

    public boolean toggle(String type, int id) {
        return toggle(key(type, id));
    }

    /** Removes {@code key}; returns true when it was in the list. */
    public boolean remove(String key) {
        if (!keys.remove(key)) {
            return false;
        }
        save();
        return true;
    }

    public int size() {
        return keys.size();
    }

    /** The saved keys, oldest first. */
    public List<String> keys() {
        return new ArrayList<String>(keys);
    }

    public void clear() {
        keys.clear();
        save();
    }
}
