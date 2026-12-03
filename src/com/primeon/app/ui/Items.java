package com.primeon.app.ui;

import com.primeon.app.model.Episode;
import com.primeon.app.model.History;
import com.primeon.app.model.Series;
import com.primeon.app.model.Stream;
import com.primeon.app.model.WatchList;

import java.util.List;

/**
 * Builders that turn the model objects (Stream, Series, Episode) into the view model used
 * by the grids and rows, and the Watch List helpers shared by every screen.
 */
public final class Items {

    private Items() {
    }

    /** Caches the accent-free names used by the search fields and the sorting. */
    public static void fold(List<Stream> streams, List<Series> series) {
        if (streams != null) {
            for (int i = 0; i < streams.size(); i++) {
                streams.get(i).folded = com.primeon.app.util.Texts.fold(streams.get(i).name);
            }
        }
        if (series != null) {
            for (int i = 0; i < series.size(); i++) {
                series.get(i).folded = com.primeon.app.util.Texts.fold(series.get(i).name);
            }
        }
    }

    public static PosterItem movie(Stream s, WatchList list) {
        PosterItem item = new PosterItem(PosterItem.KIND_MOVIE, s.name, s.icon, s.rating, s);
        item.year = s.year;
        item.categoryId = "m:" + s.categoryId;
        item.favorite = list != null && list.has(WatchList.TYPE_MOVIE, s.id);
        return item;
    }

    public static PosterItem series(Series s, WatchList list) {
        PosterItem item = new PosterItem(PosterItem.KIND_SERIES, s.name, s.cover, s.rating, s);
        item.year = s.year;
        item.categoryId = "s:" + s.categoryId;
        item.favorite = list != null && list.has(WatchList.TYPE_SERIES, s.id);
        return item;
    }

    public static PosterItem channel(Stream s, WatchList list) {
        PosterItem item = new PosterItem(PosterItem.KIND_CHANNEL, s.name, s.icon, "", s);
        item.categoryId = "l:" + s.categoryId;
        item.number = s.num > 0 ? s.num : s.id;
        item.favorite = list != null && list.has(WatchList.TYPE_LIVE, s.id);
        return item;
    }

    public static PosterItem episode(Episode e, Series series) {
        String label = e.number > 0
                ? String.format(java.util.Locale.US, "S%02dE%02d", e.season, e.number) + " • " + e.title
                : e.title;
        String cover = e.cover != null && e.cover.length() > 0
                ? e.cover : (series == null ? "" : series.cover);
        return new PosterItem(PosterItem.KIND_EPISODE, label, cover, e.rating, e);
    }

    /** Watch List type of an item ("l", "m" or "s"); null for episodes. */
    public static String typeOf(PosterItem item) {
        switch (item.kind) {
            case PosterItem.KIND_SERIES:
                return WatchList.TYPE_SERIES;
            case PosterItem.KIND_CHANNEL:
                return WatchList.TYPE_LIVE;
            case PosterItem.KIND_MOVIE:
                return WatchList.TYPE_MOVIE;
            default:
                return null;
        }
    }

    public static int idOf(PosterItem item) {
        Object ref = item.ref;
        if (ref instanceof Stream) {
            return ((Stream) ref).id;
        }
        if (ref instanceof Series) {
            return ((Series) ref).id;
        }
        if (ref instanceof Episode) {
            return ((Episode) ref).id;
        }
        return 0;
    }

    /**
     * Adds the item to the Watch List or removes it from it. Episodes are not stored on
     * their own (the series is), so the caller's {@code item.favorite} is left untouched.
     */
    public static boolean toggleWatchList(PosterItem item, WatchList list) {
        String type = typeOf(item);
        int id = idOf(item);
        if (list == null || type == null || id == 0) {
            return item.favorite;
        }
        item.favorite = list.toggle(type, id);
        return item.favorite;
    }

    /** Progress (0..1) of a movie or series in the history, or -1. */
    public static float progressOf(History.Entry entry) {
        return entry == null ? -1f : entry.progress();
    }

    public static String tagOf(PosterItem item) {
        switch (item.kind) {
            case PosterItem.KIND_SERIES:
                return "SÉRIE";
            case PosterItem.KIND_CHANNEL:
                return "CANAL";
            case PosterItem.KIND_EPISODE:
                return "EPISÓDIO";
            default:
                return "FILME";
        }
    }
}
