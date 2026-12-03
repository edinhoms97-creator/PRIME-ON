package com.primeon.app.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Result of get_series_info: seasons on the left, episodes on the right. */
public class SeriesInfo {

    public String name = "";
    public String cover = "";
    public String plot = "";
    public String cast = "";
    public String director = "";
    public String genre = "";
    public String year = "";
    public String rating = "";
    public final List<Season> seasons = new ArrayList<Season>();
    public final Map<Integer, List<Episode>> episodes = new LinkedHashMap<Integer, List<Episode>>();

    public List<Episode> episodesOf(int seasonNumber) {
        List<Episode> list = episodes.get(seasonNumber);
        return list == null ? new ArrayList<Episode>() : list;
    }
}
