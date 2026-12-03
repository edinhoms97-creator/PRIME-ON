package com.primeon.app.ui;

/** View model for anything shown in a grid or a row (movie, series, episode or channel). */
public class PosterItem {

    public static final int KIND_MOVIE = 1;
    public static final int KIND_SERIES = 2;
    public static final int KIND_CHANNEL = 3;
    public static final int KIND_EPISODE = 4;

    public int kind;
    public String title = "";
    public String image = "";
    public String rating = "";
    public String year = "";
    /** "m:<categoryId>" or "s:<categoryId>" (home screen). */
    public String categoryId = "";
    /** Original model object (Stream, Series, Episode ...). */
    public Object ref;
    /** The item is in the Watch List. */
    public boolean favorite;
    /** 0..1 when the item has a saved playback position, -1 otherwise. */
    public float progress = -1f;
    /** Small tag shown on the card in mixed grids ("FILME", "SÉRIE", "CANAL"). */
    public String tag = "";
    /** Channel number of live cards. */
    public int number;

    public PosterItem(int kind, String title, String image, String rating, Object ref) {
        this.kind = kind;
        this.title = title == null ? "" : title;
        this.image = image == null ? "" : image;
        this.rating = rating == null ? "" : rating;
        this.ref = ref;
    }
}
