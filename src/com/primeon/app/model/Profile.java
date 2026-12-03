package com.primeon.app.model;

import com.primeon.app.util.Json;

import org.json.JSONObject;

import java.util.Locale;
import java.util.UUID;

/** One Xtream Codes account. Each account is a profile. */
public class Profile {

    public String id = UUID.randomUUID().toString();
    public String name = "";
    public String host = "";
    public String username = "";
    public String password = "";
    public String color = "#1F3BFF";
    public long createdAt = System.currentTimeMillis();

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name);
            o.put("host", host);
            o.put("username", username);
            o.put("password", password);
            o.put("color", color);
            o.put("createdAt", createdAt);
        } catch (Exception ignored) {
            // JSONObject.put only throws for NaN/Infinity, which we never store.
        }
        return o;
    }

    public static Profile fromJson(JSONObject o) {
        Profile p = new Profile();
        p.id = Json.str(o, "id");
        if (p.id.length() == 0) {
            p.id = UUID.randomUUID().toString();
        }
        p.name = Json.str(o, "name");
        p.host = Json.str(o, "host");
        p.username = Json.str(o, "username");
        p.password = Json.str(o, "password");
        p.color = Json.str(o, "color");
        if (p.color.length() == 0) {
            p.color = "#1F3BFF";
        }
        p.createdAt = Json.longer(o, "createdAt", System.currentTimeMillis());
        return p;
    }

    public String initials() {
        String n = name == null ? "" : name.trim();
        if (n.length() == 0) {
            return "?";
        }
        String[] parts = n.split("\\s+");
        if (parts.length >= 2 && parts[0].length() > 0 && parts[1].length() > 0) {
            return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase(Locale.US);
        }
        return n.substring(0, Math.min(2, n.length())).toUpperCase(Locale.US);
    }

    /** Host without the scheme, for display. */
    public String shortHost() {
        String h = host == null ? "" : host;
        int i = h.indexOf("://");
        if (i >= 0) {
            h = h.substring(i + 3);
        }
        while (h.endsWith("/")) {
            h = h.substring(0, h.length() - 1);
        }
        return h;
    }
}
