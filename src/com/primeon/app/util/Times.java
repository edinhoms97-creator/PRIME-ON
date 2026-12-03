package com.primeon.app.util;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Date and time formatting used by the live TV screen and the programme guide. */
public final class Times {

    private static final Locale PT_BR = new Locale("pt", "BR");

    private Times() {
    }

    /** "14:55" */
    public static String clock(long millis) {
        return format("HH:mm", millis);
    }

    /** "14:55 – 16:00" (or an empty string when the times are unknown). */
    public static String range(long start, long stop) {
        if (start <= 0 || stop <= start) {
            return "";
        }
        return clock(start) + " – " + clock(stop);
    }

    /** "3 de dezembro" */
    public static String day(long millis) {
        return format("d 'de' MMMM", millis);
    }

    private static String format(String pattern, long millis) {
        if (millis <= 0) {
            return "";
        }
        try {
            return new SimpleDateFormat(pattern, PT_BR).format(new Date(millis));
        } catch (Exception e) {
            return "";
        }
    }
}
