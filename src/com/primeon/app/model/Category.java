package com.primeon.app.model;

/** A category ("pasta") as returned by get_*_categories. */
public class Category {

    /** Empty id means "all". */
    public final String id;
    public final String name;
    public int count;
    /** Protected category (panel "is_adult" flag or adult name): shown with the yellow key. */
    public boolean locked;

    public Category(String id, String name) {
        this.id = id == null ? "" : id;
        this.name = name == null ? "" : name;
    }
}
