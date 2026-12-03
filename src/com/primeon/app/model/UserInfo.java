package com.primeon.app.model;

/** Account status returned by player_api.php. */
public class UserInfo {

    public String username = "";
    public String status = "";
    public String expDate = "";
    public int maxConnections;
    public int activeConnections;
    public boolean trial;
    public String serverTime = "";

    public boolean active() {
        return "Active".equalsIgnoreCase(status);
    }

    /** Expiry as "dd/MM/yyyy", or empty when unlimited/unknown. */
    public String expDateFormatted() {
        if (expDate == null || expDate.length() == 0 || "0".equals(expDate) || "null".equals(expDate)) {
            return "";
        }
        try {
            long seconds = Long.parseLong(expDate);
            java.text.SimpleDateFormat f =
                    new java.text.SimpleDateFormat("dd/MM/yyyy", new java.util.Locale("pt", "BR"));
            return f.format(new java.util.Date(seconds * 1000L));
        } catch (Exception e) {
            return "";
        }
    }
}
