package com.primeon.app.ui;

import android.view.View;
import android.view.ViewGroup;

import com.primeon.app.model.Category;
import com.primeon.app.model.Episode;
import com.primeon.app.model.History;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Season;
import com.primeon.app.model.Series;
import com.primeon.app.model.SeriesInfo;
import com.primeon.app.model.WatchList;
import com.primeon.app.net.Repository;
import com.primeon.app.util.Texts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Series details: poster, synopsis and the "Assistir" / "Watch List" pills on top; the seasons
 * in the left panel and the episodes of the selected season as cards in the grid. A card
 * shows the episode label, the cover and the progress bar of the saved position.
 */
public class SeriesDetailPage extends ShellPage {

    private static final String ROW_ALL = "";
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Series series;
    private final DetailHeader detail;
    private final List<Category> rows = new ArrayList<Category>();
    private final Map<Integer, History.Entry> history = new HashMap<Integer, History.Entry>();

    private WatchList watchList;
    private String profileId = "";
    private SeriesInfo info;
    private boolean loading;
    private int selected;
    private String query = "";

    public SeriesDetailPage(HomeActivity home, Series series) {
        super(home, TopBar.SECTION_SERIES, STYLE_SERIES, false);
        this.series = series;
        setupGrid();
        // the detail block is the title of this screen: no strip above it
        header.setVisibility(View.GONE);

        detail = new DetailHeader(home, series.cover, new DetailHeader.Listener() {
            public void onPlay() {
                SeriesDetailPage.this.home.playSeries(SeriesDetailPage.this.series);
            }

            public void onWatchList() {
                toggleWatchList();
            }
        }, GRID_INSET_LEFT);
        content.addView(detail, 1, Ui.lp(MATCH, WRAP));
    }

    // ------------------------------------------------------------------ lifecycle

    public void onShow() {
        Profile p = Repository.get(home).profile();
        profileId = p == null ? "" : p.id;
        watchList = new WatchList(home, profileId);
        detail.setTitle(series.name);
        detail.setWatchList(watchList.has(WatchList.TYPE_SERIES, series.id));
        bindDetail();
        if (info == null && !loading) {
            load();
        } else if (info != null) {
            // the player may have changed the saved positions
            reloadHistory();
            rebuild();
            focusGrid();
        }
    }

    private void load() {
        loading = true;
        setLoading(true);
        Repository.get(home).seriesInfo(series.id, new Call<SeriesInfo>() {
            public void onResult(SeriesInfo result) {
                loading = false;
                info = result;
                clearStatus();
                buildRows();
                reloadHistory();
                rebuild();
                focusGrid();
            }

            public void onError(String message) {
                loading = false;
                setError(message, new View.OnClickListener() {
                    public void onClick(View v) {
                        load();
                    }
                });
            }
        });
    }

    private void reloadHistory() {
        history.clear();
        for (History.Entry e : History.load(home, profileId)) {
            if ("e".equals(e.type)) {
                history.put(e.id, e);
            }
        }
    }

    private void bindDetail() {
        String rating = info != null && info.rating.length() > 0 ? info.rating : series.rating;
        String year = info != null && info.year.length() > 0 ? info.year : series.year;
        StringBuilder meta = new StringBuilder();
        if (rating != null && rating.length() > 0) {
            meta.append(rating).append("/10");
        }
        if (year != null && year.length() > 0) {
            append(meta, year);
        }
        if (info != null) {
            append(meta, info.genre);
            int episodes = 0;
            for (Season s : info.seasons) {
                episodes += info.episodesOf(s.number).size();
            }
            if (episodes > 0) {
                append(meta, episodes + " episódios");
            }
        }
        detail.setMeta(meta.toString());
        detail.setPlot(info != null && info.plot.length() > 0 ? info.plot : series.plot);
        StringBuilder credits = new StringBuilder();
        if (info != null) {
            if (info.director.length() > 0) {
                credits.append("Direção: ").append(info.director);
            }
            if (info.cast.length() > 0) {
                if (credits.length() > 0) {
                    credits.append("   •   ");
                }
                credits.append("Elenco: ").append(info.cast);
            }
        }
        detail.setCredits(credits.toString());
    }

    private static void append(StringBuilder sb, String part) {
        if (part == null || part.length() == 0) {
            return;
        }
        if (sb.length() > 0) {
            sb.append("  ·  ");
        }
        sb.append(part);
    }

    private void buildRows() {
        rows.clear();
        int total = 0;
        for (Season s : info.seasons) {
            total += info.episodesOf(s.number).size();
        }
        Category all = new Category(ROW_ALL, "TODOS OS EPISÓDIOS");
        all.count = total;
        rows.add(all);
        for (Season s : info.seasons) {
            Category c = new Category(String.valueOf(s.number),
                    s.name.length() > 0 ? s.name : "Temporada " + s.number);
            c.count = info.episodesOf(s.number).size();
            rows.add(c);
        }
        sidebar.setCategories(rows);
        sidebar.setSelected(selected);
        bindDetail();
    }

    // ------------------------------------------------------------------ grid

    private void rebuild() {
        if (info == null) {
            return;
        }
        Category row = sidebar.category(selected);
        String wanted = row == null ? ROW_ALL : row.id;
        String needle = Texts.fold(query);
        boolean search = needle.length() > 0;
        List<PosterItem> items = new ArrayList<PosterItem>();
        for (Season s : info.seasons) {
            if (wanted.length() > 0 && !wanted.equals(String.valueOf(s.number))) {
                continue;
            }
            for (Episode e : info.episodesOf(s.number)) {
                PosterItem item = Items.episode(e, series);
                if (search && !Texts.fold(item.title).contains(needle)) {
                    continue;
                }
                item.progress = Items.progressOf(history.get(e.id));
                items.add(item);
            }
        }
        adapter().setItems(items);
        header.setTitle(series.name, false);
        if (items.isEmpty()) {
            showEmpty(search ? "Nenhum resultado para \"" + query + "\"."
                    : "Nenhum episódio nesta temporada.");
        } else {
            showEmpty(null);
        }
    }

    // ------------------------------------------------------------------ callbacks

    public void onCategory(int index) {
        selected = index;
        sidebar.setSelected(index);
        rebuild();
    }

    public void onBackPressed() {
        home.closeDetail();
    }

    public void onClosePressed() {
        home.closeDetail();
    }

    public void onQueryChanged(String text) {
        query = text == null ? "" : text;
        rebuild();
    }

    public void onClick(PosterItem item) {
        Episode episode = (Episode) item.ref;
        home.playEpisode(series, episode.id);
    }

    public void onLongClick(PosterItem item) {
        // episodes are not stored on their own: the whole series goes to the Watch List
        toggleWatchList();
    }

    private void toggleWatchList() {
        boolean added = watchList.toggle(WatchList.TYPE_SERIES, series.id);
        detail.setWatchList(added);
        toast(added ? "Série adicionada à Watch List" : "Série removida da Watch List");
    }
}
