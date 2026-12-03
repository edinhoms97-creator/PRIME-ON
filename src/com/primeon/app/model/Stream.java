package com.primeon.app.model;

/** A live channel or a VOD movie. */
public class Stream {

    public static final int TYPE_LIVE = 0;
    public static final int TYPE_MOVIE = 1;

    public int id;
    public String name = "";
    public String icon = "";
    public String categoryId = "";
    public String extension = "";
    public String rating = "";
    public String year = "";
    public long added;
    public int type = TYPE_LIVE;
    /** Channel number sent by some panels ("num"); 0 when absent. */
    public int num;
    /** Accent-free lower-case name, cached by the screens for fast search and sorting. */
    public String folded = "";
}
