package com.primeon.app.util;

import java.text.Normalizer;
import java.util.Locale;

/** Text helpers shared by search and sorting. */
public final class Texts {

    private Texts() {
    }

    /** Lower-case, accent-free version used for matching. */
    public static String fold(String s) {
        if (s == null) {
            return "";
        }
        String n = Normalizer.normalize(s, Normalizer.Form.NFD);
        n = n.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return n.toLowerCase(new Locale("pt", "BR")).trim();
    }

    public static boolean contains(String haystack, String needle) {
        if (needle == null || needle.length() == 0) {
            return true;
        }
        return fold(haystack).contains(fold(needle));
    }

    public static String year(String date) {
        if (date == null) {
            return "";
        }
        String d = date.trim();
        if (d.length() >= 4 && isDigits(d.substring(0, 4))) {
            return d.substring(0, 4);
        }
        return "";
    }

    private static boolean isDigits(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return s.length() > 0;
    }

    /** "6.2" style rating, or empty when unknown. */
    public static String rating(String raw) {
        if (raw == null) {
            return "";
        }
        String r = raw.trim().replace(',', '.');
        if (r.length() == 0) {
            return "";
        }
        try {
            double d = Double.parseDouble(r);
            if (d <= 0d) {
                return "";
            }
            if (d > 10d) {
                d = d / 10d;
            }
            return String.format(Locale.US, "%.1f", d);
        } catch (Exception e) {
            return "";
        }
    }

    public static String empty(String s) {
        return s == null ? "" : s;
    }
}
