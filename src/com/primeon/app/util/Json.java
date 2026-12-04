package com.primeon.app.util;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Small org.json helpers that tolerate null / missing values. */
public final class Json {

    private Json() {
    }

    public static String str(JSONObject o, String key) {
        if (o == null) {
            return "";
        }
        Object v = o.opt(key);
        if (v == null || v == JSONObject.NULL) {
            return "";
        }
        return String.valueOf(v).trim();
    }

    public static int integer(JSONObject o, String key, int def) {
        if (o == null) {
            return def;
        }
        Object v = o.opt(key);
        if (v == null || v == JSONObject.NULL) {
            return def;
        }
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        try {
            return (int) Double.parseDouble(String.valueOf(v).trim());
        } catch (Exception e) {
            return def;
        }
    }

    public static long longer(JSONObject o, String key, long def) {
        if (o == null) {
            return def;
        }
        Object v = o.opt(key);
        if (v == null || v == JSONObject.NULL) {
            return def;
        }
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        try {
            return (long) Double.parseDouble(String.valueOf(v).trim());
        } catch (Exception e) {
            return def;
        }
    }

    public static List<JSONObject> objects(JSONArray arr) {
        List<JSONObject> out = new ArrayList<JSONObject>();
        if (arr == null) {
            return out;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null) {
                out.add(o);
            }
        }
        return out;
    }
}
