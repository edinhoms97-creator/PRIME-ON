package com.primeon.app.model;

/** Details of a movie returned by get_vod_info. */
public class MovieInfo {

    public String name = "";
    public String cover = "";
    public String plot = "";
    public String cast = "";
    public String director = "";
    public String genre = "";
    public String year = "";
    public String rating = "";
    public String country = "";
    /** Duration as sent by the server ("01:58:00" or "118 min"); may be empty. */
    public String duration = "";
    public long durationSeconds;

    /** "2 h 45 min", "45 min" or an empty string when unknown. */
    public String durationLabel() {
        long seconds = durationSeconds;
        if (seconds <= 0) {
            seconds = parseDuration(duration);
        }
        if (seconds <= 0) {
            return "";
        }
        long minutes = seconds / 60L;
        long hours = minutes / 60L;
        long rest = minutes % 60L;
        if (hours > 0) {
            return hours + " h " + rest + " min";
        }
        return rest + " min";
    }

    private static long parseDuration(String raw) {
        if (raw == null) {
            return 0L;
        }
        String s = raw.trim();
        if (s.length() == 0) {
            return 0L;
        }
        try {
            if (s.indexOf(':') >= 0) {
                String[] parts = s.split(":");
                long total = 0L;
                for (String part : parts) {
                    total = total * 60L + Long.parseLong(part.trim());
                }
                return total;
            }
            String digits = s.replaceAll("[^0-9]", "");
            return digits.length() == 0 ? 0L : Long.parseLong(digits) * 60L;
        } catch (Exception e) {
            return 0L;
        }
    }
}
