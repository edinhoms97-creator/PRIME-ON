package com.primeon.app.model;

import java.util.ArrayList;
import java.util.List;

/** One playable item handed to the native player (live channel, movie or episode). */
public class Media {

    public static final int KIND_LIVE = 0;
    public static final int KIND_MOVIE = 1;
    public static final int KIND_EPISODE = 2;

    public int kind;
    public int id;
    /** Series id when {@link #kind} is {@link #KIND_EPISODE} (0 otherwise). */
    public int parentId;
    public String title = "";
    public String subtitle = "";
    /** Best address of the item; always the first one of {@link #urls}. */
    public String url = "";
    /**
     * Every address the item can be played from, best first. The player tries them in order,
     * so a server that refuses one container format does not stop the playback.
     */
    public List<String> urls = new ArrayList<String>();
    public String mime;
    public String image = "";

    /** "l", "m" or "e": the key used by the history. */
    public String type() {
        return kind == KIND_LIVE ? "l" : (kind == KIND_MOVIE ? "m" : "e");
    }

    /** Favourites are stored per series for episodes. */
    public String favoriteType() {
        return kind == KIND_EPISODE ? "s" : type();
    }

    public int favoriteId() {
        return kind == KIND_EPISODE ? parentId : id;
    }

    public boolean isLive() {
        return kind == KIND_LIVE;
    }

    /**
     * Container MIME type for an Xtream file extension, or null when the player should
     * infer it from the URL (.mp4, .mkv, ...).
     */
    public static String mimeFor(String extension, String fallback) {
        String e = extension == null || extension.trim().length() == 0
                ? fallback : extension.trim().toLowerCase(java.util.Locale.US);
        if ("m3u8".equals(e)) {
            return "application/x-mpegURL";
        }
        if ("ts".equals(e) || "mpegts".equals(e)) {
            return "video/mp2t";
        }
        return null;
    }
}
