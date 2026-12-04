package com.primeon.app.ui;

import android.view.View;

import com.primeon.app.model.Category;
import com.primeon.app.model.Episode;
import com.primeon.app.model.History;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Series;
import com.primeon.app.model.Settings;
import com.primeon.app.model.Stream;
import com.primeon.app.model.WatchList;
import com.primeon.app.net.Repository;
import com.primeon.app.util.Texts;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Novos & Recentes: what the server added recently (movies and series, newest first) and
 * what the user watched recently (history and "continue watching"). The history part is
 * rebuilt from the player every time the screen is shown, so it follows the use.
 */
public class NewReleasesPage extends ShellPage {

    private static final String CAT_NEW = "new";
    private static final String CAT_MOVIES = "movies";
    private static final String CAT_SERIES = "series";
    private static final String CAT_SEEN = "seen";
    private static final String CAT_RESUME = "resume";

    private static final int LIMIT = 400;

    private final List<Category> categories = new ArrayList<Category>();
    private final List<Category> liveCategories = new ArrayList<Category>();
    private final List<Category> vodCategories = new ArrayList<Category>();
    private final List<Category> seriesCategories = new ArrayList<Category>();
    private final Set<String> hidden = new HashSet<String>();
    private final List<Stream> live = new ArrayList<Stream>();
    private final List<Stream> movies = new ArrayList<Stream>();
    private final List<Series> series = new ArrayList<Series>();
    private final List<History.Entry> history = new ArrayList<History.Entry>();
    private final Map<Integer, Stream> liveById = new HashMap<Integer, Stream>();
    private final Map<Integer, Stream> movieById = new HashMap<Integer, Stream>();
    private final Map<Integer, Series> seriesById = new HashMap<Integer, Series>();

    private WatchList watchList;
    private String profileId = "";
    private boolean loaded;
    private boolean loading;
    private int pending;
    private String error;
    private int selected;
    private String query = "";
    /** Layout currently applied to the grid (see {@link #applyStyle(String)}). */
    private int gridStyle = -1;
    /** Bumped on every reload: callbacks of an older load are ignored. */
    private int generation;

    public NewReleasesPage(HomeActivity home) {
        super(home, TopBar.SECTION_NEW, STYLE_SERIES, false);
        // full-width page: the lists become tabs and every card is a 16:10 thumbnail
        useTabs(false);
        setupGrid();
        adapter().setStyle(Cards.STYLE_THUMB);
        applyStyle(STYLE_MOVIES);
    }

    // ------------------------------------------------------------------ lifecycle

    public void onShow() {
        bindProfile();
        if (!loaded && !loading) {
            load();
        } else if (loaded) {
            reloadHistory();
            rebuild();
            focusGrid();
        }
    }

    public void onProfileChanged() {
        generation++;
        loaded = false;
        loading = false;
        live.clear();
        movies.clear();
        series.clear();
        liveCategories.clear();
        vodCategories.clear();
        seriesCategories.clear();
        adapter().setItems(null);
        watchList = null;
        bindProfile();
    }

    private void bindProfile() {
        Profile p = Repository.get(home).profile();
        String id = p == null ? "" : p.id;
        watchList = new WatchList(home, id);
        if (!id.equals(profileId)) {
            profileId = id;
            loaded = false;
        }
    }

    private void reloadHistory() {
        history.clear();
        history.addAll(History.load(home, profileId));
    }

    private void load() {
        loading = true;
        setLoading(true);
        error = null;
        Repository repo = Repository.get(home);
        final int gen = ++generation;
        pending = 6;
        repo.liveCategories(new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                if (gen != generation) {
                    return;
                }
                liveCategories.clear();
                liveCategories.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                if (gen != generation) {
                    return;
                }
                pending--;
                done();
            }
        });
        repo.vodCategories(new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                if (gen != generation) {
                    return;
                }
                vodCategories.clear();
                vodCategories.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                if (gen != generation) {
                    return;
                }
                pending--;
                done();
            }
        });
        repo.seriesCategories(new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                if (gen != generation) {
                    return;
                }
                seriesCategories.clear();
                seriesCategories.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                if (gen != generation) {
                    return;
                }
                pending--;
                done();
            }
        });
        repo.liveStreams(new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                if (gen != generation) {
                    return;
                }
                live.clear();
                live.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                if (gen != generation) {
                    return;
                }
                error = message;
                pending--;
                done();
            }
        });
        repo.vodStreams(new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                if (gen != generation) {
                    return;
                }
                movies.clear();
                movies.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                if (gen != generation) {
                    return;
                }
                error = message;
                pending--;
                done();
            }
        });
        repo.series(new Call<List<Series>>() {
            public void onResult(List<Series> result) {
                if (gen != generation) {
                    return;
                }
                series.clear();
                series.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                if (gen != generation) {
                    return;
                }
                error = message;
                pending--;
                done();
            }
        });
    }

    private void done() {
        if (pending > 0) {
            return;
        }
        loading = false;
        if (error != null) {
            setError(error, new View.OnClickListener() {
                public void onClick(View v) {
                    load();
                }
            });
            return;
        }
        clearStatus();
        index();
        reloadHistory();
        buildCategories();
        loaded = true;
        rebuild();
        focusGrid();
    }

    private void index() {
        liveById.clear();
        movieById.clear();
        seriesById.clear();
        for (Stream s : live) {
            liveById.put(s.id, s);
        }
        for (Stream s : movies) {
            movieById.put(s.id, s);
        }
        for (Series s : series) {
            seriesById.put(s.id, s);
        }
        Items.fold(live, series);
        Items.fold(movies, null);
        hidden.clear();
        if (Settings.hideAdult(home)) {
            for (Category c : liveCategories) {
                if (c.locked) {
                    hidden.add("l:" + c.id);
                }
            }
            for (Category c : vodCategories) {
                if (c.locked) {
                    hidden.add("m:" + c.id);
                }
            }
            for (Category c : seriesCategories) {
                if (c.locked) {
                    hidden.add("s:" + c.id);
                }
            }
        }
    }

    private void buildCategories() {
        categories.clear();
        // the lists are the tabs of the page: short names, like the reference theme
        categories.add(new Category(CAT_NEW, "Todos"));
        categories.add(new Category(CAT_MOVIES, "Filmes"));
        categories.add(new Category(CAT_SERIES, "Séries"));
        categories.add(new Category(CAT_SEEN, "Visto"));
        categories.add(new Category(CAT_RESUME, "Continuar"));
        updateCounts();
        sidebar.setCategories(categories);
    }

    private void updateCounts() {
        if (categories.isEmpty()) {
            return;
        }
        int moviesCount = 0;
        for (Stream s : movies) {
            if (!hidden.contains("m:" + s.categoryId)) {
                moviesCount++;
            }
        }
        int seriesCount = 0;
        for (Series s : series) {
            if (!hidden.contains("s:" + s.categoryId)) {
                seriesCount++;
            }
        }
        int seen = 0;
        int resume = 0;
        for (History.Entry e : history) {
            if (historyItem(e) == null) {
                continue;
            }
            seen++;
            if (!"l".equals(e.type) && e.resumable()) {
                resume++;
            }
        }
        categories.get(0).count = moviesCount + seriesCount;
        categories.get(1).count = moviesCount;
        categories.get(2).count = seriesCount;
        categories.get(3).count = seen;
        categories.get(4).count = resume;
        sidebar.updateCategories(categories);
        sidebar.setSelected(selected);
    }

    // ------------------------------------------------------------------ items

    /** Turns a history entry into a card; null when the item is no longer in the catalogue. */
    private PosterItem historyItem(History.Entry e) {
        if ("m".equals(e.type)) {
            Stream s = movieById.get(e.id);
            if (s == null || hidden.contains("m:" + s.categoryId)) {
                return null;
            }
            PosterItem item = Items.movie(s, watchList);
            item.progress = e.progress();
            return item;
        }
        if ("e".equals(e.type)) {
            Series s = seriesById.get(e.parentId);
            if (s == null || hidden.contains("s:" + s.categoryId)) {
                return null;
            }
            Episode episode = new Episode();
            episode.id = e.id;
            episode.title = e.title;
            episode.cover = e.image;
            PosterItem item = Items.episode(episode, s);
            item.progress = e.progress();
            item.ref = e;
            return item;
        }
        if ("l".equals(e.type)) {
            Stream s = liveById.get(e.id);
            if (s == null || hidden.contains("l:" + s.categoryId)) {
                return null;
            }
            return Items.channel(s, watchList);
        }
        return null;
    }

    private static long addedOf(PosterItem item) {
        if (item.ref instanceof Stream) {
            return ((Stream) item.ref).added;
        }
        if (item.ref instanceof Series) {
            return ((Series) item.ref).added;
        }
        return 0L;
    }

    private static String foldedOf(PosterItem item) {
        if (item.ref instanceof Stream) {
            return ((Stream) item.ref).folded;
        }
        if (item.ref instanceof Series) {
            return ((Series) item.ref).folded;
        }
        return Texts.fold(item.title);
    }

    /** Every list is a grid of four 16:10 thumbnails, like the reference page. */
    private void applyStyle(String wanted) {
        int style = STYLE_MOVIES;
        if (style == gridStyle) {
            return;
        }
        gridStyle = style;
        applyStyle(style);
        adapter().setStyle(Cards.STYLE_THUMB);
        adapter().setShowTags(false);
    }

    /** "hoje", "ontem" or "há N dias" for a catalogue timestamp (seconds). */
    private static String daysAgo(long epochSeconds) {
        if (epochSeconds <= 0) {
            return "recentemente";
        }
        long days = Math.max(0, (System.currentTimeMillis() / 1000L - epochSeconds) / 86400L);
        if (days == 0) {
            return "hoje";
        }
        if (days == 1) {
            return "ontem";
        }
        return "há " + days + " dias";
    }

    /** "agora", "há N min", "há N h" or "há N dias" for a history timestamp (milliseconds). */
    private static String ago(long millis) {
        long minutes = Math.max(0, (System.currentTimeMillis() - millis) / 60000L);
        if (minutes < 1) {
            return "agora";
        }
        if (minutes < 60) {
            return "há " + minutes + " min";
        }
        if (minutes < 1440) {
            return "há " + (minutes / 60) + " h";
        }
        return "há " + (minutes / 1440) + " dias";
    }

    private void rebuild() {
        if (!loaded) {
            return;
        }
        Category category = sidebar.category(selected);
        String wanted = category == null ? CAT_NEW : category.id;
        applyStyle(wanted);
        String needle = Texts.fold(query);
        boolean search = needle.length() > 0;
        List<PosterItem> items = new ArrayList<PosterItem>();

        if (CAT_SEEN.equals(wanted) || CAT_RESUME.equals(wanted)) {
            boolean resume = CAT_RESUME.equals(wanted);
            for (History.Entry e : history) {
                if (resume && ("l".equals(e.type) || !e.resumable())) {
                    continue;
                }
                PosterItem item = historyItem(e);
                if (item != null && (!search || foldedOf(item).contains(needle))) {
                    item.sub = item.kind == PosterItem.KIND_CHANNEL ? "Ao vivo"
                            : (resume ? "Continuar" : "Visto") + " " + ago(e.time);
                    items.add(item);
                }
            }
        } else {
            boolean withMovies = !CAT_SERIES.equals(wanted);
            boolean withSeries = !CAT_MOVIES.equals(wanted);
            if (withMovies) {
                for (Stream s : movies) {
                    if (!hidden.contains("m:" + s.categoryId)
                            && (!search || s.folded.contains(needle))) {
                        items.add(Items.movie(s, watchList));
                    }
                }
            }
            if (withSeries) {
                for (Series s : series) {
                    if (!hidden.contains("s:" + s.categoryId)
                            && (!search || s.folded.contains(needle))) {
                        items.add(Items.series(s, watchList));
                    }
                }
            }
            Collections.sort(items, new Comparator<PosterItem>() {
                public int compare(PosterItem a, PosterItem b) {
                    long x = addedOf(a);
                    long y = addedOf(b);
                    return x < y ? 1 : (x > y ? -1 : 0);
                }
            });
            if (items.size() > LIMIT) {
                items = new ArrayList<PosterItem>(items.subList(0, LIMIT));
            }
            for (PosterItem item : items) {
                item.badge = "NOVO";
                item.sub = (item.kind == PosterItem.KIND_SERIES ? "Série" : "Filme")
                        + " • adicionado " + daysAgo(addedOf(item));
            }
        }

        updateCounts();
        adapter().setItems(items);
        header.setTitle("Novos & Recentes", false);
        if (items.isEmpty()) {
            showEmpty(search ? "Nenhum resultado para \"" + query + "\"."
                    : (CAT_SEEN.equals(wanted) || CAT_RESUME.equals(wanted)
                    ? "Nada por aqui ainda. Assista a um filme, série ou canal e ele aparecerá nesta lista."
                    : "Nenhum item recente nesta categoria."));
        } else {
            showEmpty(null);
        }
    }

    // ------------------------------------------------------------------ panel / header

    public void onCategory(int index) {
        selected = index;
        sidebar.setSelected(index);
        rebuild();
    }

    public void onQueryChanged(String text) {
        query = text == null ? "" : text;
        rebuild();
    }

    public void onMenu() {
        final String[] items = {"Ocultar categorias", "Mostrar categorias", "Tela inicial"};
        home.showMenu("Opções", items, isSidebarVisible() ? 1 : 0,
                new BaseActivity.MenuCallback() {
                    public void onSelect(int index) {
                        if (index <= 1) {
                            onClosePressed();
                        } else {
                            home.goHome();
                        }
                    }
                });
    }

    // ------------------------------------------------------------------ grid callbacks

    /** OK / click on a card: the item plays straight away in the native player. */
    public void onClick(PosterItem item) {
        if (item.kind == PosterItem.KIND_SERIES) {
            home.playSeries((Series) item.ref);
        } else if (item.kind == PosterItem.KIND_CHANNEL) {
            home.playChannel((Stream) item.ref, "");
        } else if (item.kind == PosterItem.KIND_EPISODE) {
            home.playEntry((History.Entry) item.ref);
        } else {
            home.playMovie((Stream) item.ref);
        }
    }

    public void onLongClick(PosterItem item) {
        if (item.kind == PosterItem.KIND_EPISODE) {
            return;
        }
        boolean added = Items.toggleWatchList(item, watchList);
        toast(added ? "Adicionado à Watch List" : "Removido da Watch List");
        adapter().refreshVisible(grid());
    }
}
