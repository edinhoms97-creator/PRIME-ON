package com.primeon.app.model;

/** One entry of the EPG (electronic programme guide) of a live channel. */
public class Programme {

    public String title = "";
    public String description = "";
    /** Start and stop as epoch milliseconds (0 when the server did not provide them). */
    public long start;
    public long stop;
    /** "now_playing" flag of the Xtream API. */
    public boolean nowPlaying;

    public boolean isCurrent(long now) {
        return start > 0 && stop > start && start <= now && now < stop;
    }

    public boolean hasTimes() {
        return start > 0 && stop > start;
    }
}
