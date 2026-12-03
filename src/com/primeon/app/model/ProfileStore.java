package com.primeon.app.model;

import android.content.Context;
import android.content.SharedPreferences;

import com.primeon.app.App;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Persists the profile list and the active profile id in SharedPreferences. */
public class ProfileStore {

    private final SharedPreferences prefs;

    public ProfileStore(Context context) {
        prefs = App.prefs(context);
    }

    public List<Profile> list() {
        List<Profile> out = new ArrayList<Profile>();
        String raw = prefs.getString(App.KEY_PROFILES, "[]");
        if (raw == null || raw.length() == 0) {
            return out;
        }
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) {
                    out.add(Profile.fromJson(o));
                }
            }
        } catch (Exception e) {
            // Corrupted preferences: start from an empty list instead of crashing.
        }
        return out;
    }

    private void write(List<Profile> list) {
        JSONArray arr = new JSONArray();
        for (Profile p : list) {
            arr.put(p.toJson());
        }
        prefs.edit().putString(App.KEY_PROFILES, arr.toString()).apply();
    }

    public Profile get(String id) {
        if (id == null || id.length() == 0) {
            return null;
        }
        for (Profile p : list()) {
            if (p.id.equals(id)) {
                return p;
            }
        }
        return null;
    }

    public Profile active() {
        String id = prefs.getString(App.KEY_ACTIVE, "");
        Profile p = get(id);
        if (p == null) {
            List<Profile> all = list();
            if (!all.isEmpty()) {
                p = all.get(0);
                setActive(p.id);
            }
        }
        return p;
    }

    public void setActive(String id) {
        prefs.edit().putString(App.KEY_ACTIVE, id == null ? "" : id).apply();
    }

    public void save(Profile profile) {
        List<Profile> all = list();
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(profile.id)) {
                all.set(i, profile);
                found = true;
                break;
            }
        }
        if (!found) {
            all.add(profile);
        }
        write(all);
    }

    public void delete(String id) {
        List<Profile> all = list();
        for (int i = all.size() - 1; i >= 0; i--) {
            if (all.get(i).id.equals(id)) {
                all.remove(i);
            }
        }
        write(all);
        if (id != null && id.equals(prefs.getString(App.KEY_ACTIVE, ""))) {
            setActive(all.isEmpty() ? "" : all.get(0).id);
        }
    }
}
