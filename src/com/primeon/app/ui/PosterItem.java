package com.primeon.app.ui;

/** View model for anything shown in a grid (section button, movie, series or channel). */
public class PosterItem {

    public static final int KIND_BUTTON = 0;
    public static final int KIND_MOVIE = 1;
    public static final int KIND_SERIES = 2;
    public static final int KIND_CHANNEL = 3;

    public int kind;
    public String title = "";
    public String image = "";
    public String rating = "";
    public String tag = "";
    /** Original model object (Stream, Series, ...). */
    public Object ref;

    public PosterItem(int kind, String title, String image, String rating, String tag, Object ref) {
        this.kind = kind;
        this.title = title == null ? "" : title;
        this.image = image == null ? "" : image;
        this.rating = rating == null ? "" : rating;
        this.tag = tag == null ? "" : tag;
        this.ref = ref;
    }
}
