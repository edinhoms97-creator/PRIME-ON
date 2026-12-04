package com.primeon.app.model;

import android.content.Context;
import android.content.SharedPreferences;

import com.primeon.app.App;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-profile watch history: recently watched channels, movies and episodes (newest first)
 * and the saved playback position of movies and episodes ("CONTINUAR ASSISTINDO").
 */
public final class History {

    public static final int MAX_ENTRIES = 200;
    /** Positions below this are treated as "not started". */
    public static final long MIN_RESUME_MS = 10000L;

    public static final class Entry {
        public String type = "";
        public int id;
        public int parentId;
        public long time;
        public long position;
        public long duration;
        public String title = "";
        public String image = "";

        public boolean resumable() {
            return position >= MIN_RESUME_MS;
        }

        /** 0..1 progress, or -1 when unknown. */
        public float progress() {
            if (duration <= 0 || position <= 0) {
                return -1f;
            }
            return Math.min(1f, position / (float) duration);
        }
    }

    private History() {
    }

    private static String key(String profileId) {
        return App.KEY_HISTORY + (profileId == null ? "" : profileId);
    }

    public static List<Entry> load(Context context, String profileId) {
        List<Entry> out = new ArrayList<Entry>();
        String raw = App.prefs(context).getString(key(profileId), "[]");
        try {
            JSONArray arr = new JSONArray(raw == null ? "[]" : raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Entry e = new Entry();
                e.type = o.optString("t", "");
                e.id = o.optInt("id", 0);
                e.parentId = o.optInt("p", 0);
                e.time = o.optLong("ts", 0);
                e.position = o.optLong("pos", 0);
                e.duration = o.optLong("dur", 0);
                e.title = o.optString("n", "");
                e.image = o.optString("i", "");
                if (e.type.length() > 0 && e.id != 0) {
                    out.add(e);
                }
            }
        } catch (Exception ignored) {
            // corrupted data: start empty
        }
        return out;
    }

    private static void save(Context context, String profileId, List<Entry> entries) {
        JSONArray arr = new JSONArray();
        for (Entry e : entries) {
            JSONObject o = new JSONObject();
            try {
                o.put("t", e.type);
                o.put("id", e.id);
                o.put("p", e.parentId);
                o.put("ts", e.time);
                o.put("pos", e.position);
                o.put("dur", e.duration);
                o.put("n", e.title);
                o.put("i", e.image);
            } catch (Exception ignored) {
                continue;
            }
            arr.put(o);
        }
        App.prefs(context).edit().putString(key(profileId), arr.toString()).apply();
    }

    public static Entry find(List<Entry> entries, String type, int id) {
        for (Entry e : entries) {
            if (e.type.equals(type) && e.id == id) {
                return e;
            }
        }
        return null;
    }

    public static long position(Context context, String profileId, String type, int id) {
        Entry e = find(load(context, profileId), type, id);
        return e == null ? 0 : e.position;
    }

    /**
     * Stores the playback position of {@code media} (or the fact that a channel was watched).
     * Movies and episodes that barely started are removed from the list instead.
     */
    public static void record(Context context, String profileId, Media media, long position,
                              long duration) {
        if (media == null || media.id == 0) {
            return;
        }
        List<Entry> entries = load(context, profileId);
        String type = media.type();
        Entry existing = find(entries, type, media.id);
        if (existing != null) {
            entries.remove(existing);
        }
        if (!media.isLive() && position < MIN_RESUME_MS) {
            if (existing != null) {
                save(context, profileId, entries);
            }
            return;
        }
        Entry e = existing == null ? new Entry() : existing;
        e.type = type;
        e.id = media.id;
        e.parentId = media.parentId;
        e.time = System.currentTimeMillis();
        e.position = media.isLive() ? 0 : position;
        e.duration = media.isLive() ? 0 : duration;
        e.title = media.title;
        e.image = media.image;
        entries.add(0, e);
        while (entries.size() > MAX_ENTRIES) {
            entries.remove(entries.size() - 1);
        }
        save(context, profileId, entries);
    }

    public static void remove(Context context, String profileId, String type, int id) {
        List<Entry> entries = load(context, profileId);
        Entry e = find(entries, type, id);
        if (e != null) {
            entries.remove(e);
            save(context, profileId, entries);
        }
    }

    public static void clear(Context context, String profileId) {
        App.prefs(context).edit().remove(key(profileId)).apply();
    }

    /** Drops the whole Watch List of the profile (used by the settings screen). */
    public static void clearWatchList(Context context, String profileId) {
        SharedPreferences prefs = App.prefs(context);
        prefs.edit().remove(App.KEY_WATCH_LIST + (profileId == null ? "" : profileId)).apply();
    }
}
