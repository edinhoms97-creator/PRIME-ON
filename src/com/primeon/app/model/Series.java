package com.primeon.app.model;

/** A TV show (series) from get_series. */
public class Series {

    public int id;
    public String name = "";
    public String cover = "";
    public String categoryId = "";
    public String rating = "";
    public String year = "";
    public String plot = "";
    public long added;
    /** Accent-free lower-case name, cached by the screens for fast search and sorting. */
    public String folded = "";
}
