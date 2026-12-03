package com.primeon.app.model;

import android.content.Context;
import android.content.SharedPreferences;

import com.primeon.app.App;

/** User preferences edited in the Config screen and honoured by the catalogue and the player. */
public final class Settings {

    public static final String KEY_ASPECT = "aspect";
    public static final String KEY_RECONNECT = "auto_reconnect";
    public static final String KEY_RESUME = "resume_playback";
    public static final String KEY_AUDIO_LANG = "audio_lang";
    public static final String KEY_SUB_LANG = "subtitle_lang";
    public static final String KEY_HIDE_ADULT = "hide_adult";
    public static final String KEY_AUTO_UPDATE = "auto_update";
    public static final String KEY_GRAY_ART = "gray_art";

    public static final int ASPECT_FIT = 0;
    public static final int ASPECT_FILL = 1;
    public static final int ASPECT_ZOOM = 2;
    public static final int ASPECT_16_9 = 3;
    public static final int ASPECT_4_3 = 4;

    public static final String[] ASPECT_NAMES = {
            "Ajustar", "Preencher", "Ampliar", "16:9", "4:3"
    };

    /** Language choices for audio and subtitles ("" = automatic / disabled). */
    public static final String[] LANG_CODES = {"", "pt", "en", "es", "fr", "it"};
    public static final String[] LANG_NAMES = {
            "Automático", "Português", "Inglês", "Espanhol", "Francês", "Italiano"
    };
    public static final String[] SUB_LANG_NAMES = {
            "Desativadas", "Português", "Inglês", "Espanhol", "Francês", "Italiano"
    };

    private Settings() {
    }

    private static SharedPreferences prefs(Context context) {
        return App.prefs(context);
    }

    public static int aspect(Context context) {
        int value = prefs(context).getInt(KEY_ASPECT, ASPECT_FIT);
        return value < 0 || value > ASPECT_4_3 ? ASPECT_FIT : value;
    }

    public static void setAspect(Context context, int value) {
        prefs(context).edit().putInt(KEY_ASPECT, value).apply();
    }

    public static boolean autoReconnect(Context context) {
        return prefs(context).getBoolean(KEY_RECONNECT, true);
    }

    public static void setAutoReconnect(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_RECONNECT, value).apply();
    }

    public static boolean resume(Context context) {
        return prefs(context).getBoolean(KEY_RESUME, true);
    }

    public static void setResume(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_RESUME, value).apply();
    }

    public static String audioLanguage(Context context) {
        return prefs(context).getString(KEY_AUDIO_LANG, "");
    }

    public static void setAudioLanguage(Context context, String value) {
        prefs(context).edit().putString(KEY_AUDIO_LANG, value == null ? "" : value).apply();
    }

    public static String subtitleLanguage(Context context) {
        return prefs(context).getString(KEY_SUB_LANG, "");
    }

    public static void setSubtitleLanguage(Context context, String value) {
        prefs(context).edit().putString(KEY_SUB_LANG, value == null ? "" : value).apply();
    }

    public static boolean hideAdult(Context context) {
        return prefs(context).getBoolean(KEY_HIDE_ADULT, false);
    }

    public static void setHideAdult(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_HIDE_ADULT, value).apply();
    }

    public static boolean autoUpdate(Context context) {
        return prefs(context).getBoolean(KEY_AUTO_UPDATE, true);
    }

    public static void setAutoUpdate(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_AUTO_UPDATE, value).apply();
    }

    /** Shows posters, logos and backdrops in black and white. */
    public static boolean grayArt(Context context) {
        return prefs(context).getBoolean(KEY_GRAY_ART, false);
    }

    public static void setGrayArt(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_GRAY_ART, value).apply();
    }

    public static int indexOf(String[] values, String value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(value)) {
                return i;
            }
        }
        return 0;
    }
}
