package com.primeon.app.ui;

import android.view.View;
import android.widget.AbsListView;

import com.primeon.app.model.Category;
import com.primeon.app.model.History;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Programme;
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
 * Catalogue screen used for TV (reference image 2), Filmes (image 3, four columns) and
 * Series (image 4, five columns): the category panel on the left and the grid of channel
 * cards / posters on the right, over the graphite background. On TV the cards show the
 * programme that is on now and its progress, loaded from the guide of the visible channels.
 * <p>
 * The special rows of the panel (TODOS, WATCH LIST, CONTINUAR ASSISTINDO, ADICIONADOS
 * RECENTEMENTE, HISTÓRICO) are rebuilt from the Watch List and from the history every time
 * the screen is shown, so they always reflect what the user did.
 */
public class BrowsePage extends ShellPage {

    public static final int MODE_LIVE = 0;
    public static final int MODE_MOVIES = 1;
    public static final int MODE_SERIES = 2;

    private static final String CAT_ALL = "";
    private static final String CAT_WATCHLIST = "watchlist";
    private static final String CAT_HISTORY = "history";
    private static final String CAT_RESUME = "resume";
    private static final String CAT_RECENT = "recent";

    private static final int SORT_SERVER = 0;
    private static final int SORT_AZ = 1;
    private static final int SORT_ZA = 2;
    private static final int SORT_NEWEST = 3;
    private static final int SORT_RATING = 4;

    private static final String[] SORT_CHIP = {"Relevância", "A–Z", "Z–A", "Recentes", "Nota"};

    private static final int RECENT_LIMIT = 400;
    /** Delay after the last scroll before the guide of the visible channels is asked for. */
    private static final long EPG_DELAY_MS = 400L;

    private final int mode;
    private final String sectionLabel;
    private final List<Category> categories = new ArrayList<Category>();
    private final List<Category> serverCategoryCache = new ArrayList<Category>();
    private final List<Stream> streams = new ArrayList<Stream>();
    private final List<Series> series = new ArrayList<Series>();
    private final List<History.Entry> history = new ArrayList<History.Entry>();
    private final Map<String, History.Entry> progress = new HashMap<String, History.Entry>();
    private final Map<Integer, Stream> streamById = new HashMap<Integer, Stream>();
    private final Map<Integer, Series> seriesById = new HashMap<Integer, Series>();
    private final Set<String> hiddenCategories = new HashSet<String>();
    /** "Now playing" of the visible channels (TV only). */
    private final Epg epg;

    private WatchList watchList;
    private String profileId = "";
    private boolean loaded;
    private boolean loading;
    private int pending;
    private String itemError;
    private String categoryError;
    private int selected;
    private int sort = SORT_SERVER;
    private String query = "";
    /** Bumped on every reload: callbacks of an older load are ignored. */
    private int generation;

    public BrowsePage(HomeActivity home, int mode) {
        super(home, sectionOf(mode), mode == MODE_LIVE ? STYLE_TV
                : (mode == MODE_MOVIES ? STYLE_MOVIES : STYLE_SERIES), true);
        this.mode = mode;
        this.sectionLabel = titleOf(mode);
        setupGrid();
        if (mode == MODE_LIVE) {
            epg = new Epg(home, new Epg.Listener() {
                public void onProgramme(int streamId, Programme programme) {
                    for (PosterItem item : adapter().items()) {
                        if (item.kind == PosterItem.KIND_CHANNEL
                                && Items.idOf(item) == streamId) {
                            item.subtitle = programme.title;
                            item.fraction = Epg.fraction(programme);
                        }
                    }
                    adapter().refreshVisible(grid());
                }
            });
            grid().setOnScrollListener(new AbsListView.OnScrollListener() {
                public void onScrollStateChanged(AbsListView view, int scrollState) {
                }

                public void onScroll(AbsListView view, int firstVisibleItem, int visibleItemCount,
                                     int totalItemCount) {
                    // only when the list has settled: no request per scrolled row
                    grid().removeCallbacks(epgRequest);
                    grid().postDelayed(epgRequest, EPG_DELAY_MS);
                }
            });
        } else {
            epg = null;
        }
    }

    private final Runnable epgRequest = new Runnable() {
        public void run() {
            requestVisibleEpg();
        }
    };

    /** Asks the guide of every channel that is on screen (once per channel). */
    private void requestVisibleEpg() {
        if (epg == null || grid() == null) {
            return;
        }
        List<PosterItem> all = adapter().items();
        int first = grid().getFirstVisiblePosition();
        for (int i = first; i < first + grid().getChildCount() && i < all.size(); i++) {
            PosterItem item = all.get(i);
            if (i >= 0 && item.kind == PosterItem.KIND_CHANNEL) {
                epg.request(Items.idOf(item));
            }
        }
    }

    private void applyEpg(PosterItem item) {
        if (epg == null || item.kind != PosterItem.KIND_CHANNEL) {
            return;
        }
        Programme programme = epg.get(Items.idOf(item));
        if (programme != null) {
            item.subtitle = programme.title;
            item.fraction = Epg.fraction(programme);
        }
    }

    private static int sectionOf(int mode) {
        if (mode == MODE_MOVIES) {
            return TopBar.SECTION_MOVIES;
        }
        if (mode == MODE_SERIES) {
            return TopBar.SECTION_SERIES;
        }
        return TopBar.SECTION_TV;
    }

    private static String titleOf(int mode) {
        if (mode == MODE_MOVIES) {
            return "Filmes";
        }
        if (mode == MODE_SERIES) {
            return "Séries";
        }
        return "TV";
    }

    public int mode() {
        return mode;
    }

    // ------------------------------------------------------------------ lifecycle

    public void onShow() {
        bindProfile();
        if (!loaded && !loading) {
            load();
        } else if (loaded) {
            refreshCounts();
            rebuild();
            focusGrid();
        }
    }

    /** Reloads the history and the special-category counts (the player may have changed them). */
    private void refreshCounts() {
        index();
        for (Category c : categories) {
            if (CAT_HISTORY.equals(c.id)) {
                c.count = countHistory();
            } else if (CAT_ALL.equals(c.id)) {
                c.count = mode == MODE_SERIES ? series.size() : streams.size();
            } else if (CAT_WATCHLIST.equals(c.id)) {
                c.count = countWatchList();
            } else if (CAT_RESUME.equals(c.id)) {
                c.count = countResume();
            } else if (CAT_RECENT.equals(c.id)) {
                c.count = mode == MODE_SERIES ? series.size() : streams.size();
            }
        }
        sidebar.updateCategories(categories);
        sidebar.setSelected(selected);
    }

    public void onProfileChanged() {
        generation++;
        loaded = false;
        loading = false;
        streams.clear();
        series.clear();
        categories.clear();
        adapter().setItems(null);
        watchList = null;
        if (epg != null) {
            epg.clear();
        }
        bindProfile();
    }

    private void bindProfile() {
        Profile p = Repository.get(home).profile();
        String id = p == null ? "" : p.id;
        // always re-read: the player, a detail page or another screen may have changed the list
        watchList = new WatchList(home, id);
        if (!id.equals(profileId)) {
            profileId = id;
            loaded = false;
            streams.clear();
            series.clear();
            categories.clear();
            adapter().setItems(null);
        }
    }

    private void load() {
        loading = true;
        setLoading(true);
        final Repository repo = Repository.get(home);
        final int gen = ++generation;
        pending = 2;
        itemError = null;
        categoryError = null;

        Call<List<Category>> categoryCall = new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                if (gen != generation) {
                    return;
                }
                serverCategoryCache.clear();
                serverCategoryCache.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                if (gen != generation) {
                    return;
                }
                categoryError = message;
                pending--;
                done();
            }
        };
        Call<List<Stream>> streamCall = new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                if (gen != generation) {
                    return;
                }
                streams.clear();
                streams.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                if (gen != generation) {
                    return;
                }
                itemError = message;
                pending--;
                done();
            }
        };
        Call<List<Series>> seriesCall = new Call<List<Series>>() {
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
                itemError = message;
                pending--;
                done();
            }
        };

        if (mode == MODE_LIVE) {
            repo.liveCategories(categoryCall);
            repo.liveStreams(streamCall);
        } else if (mode == MODE_MOVIES) {
            repo.vodCategories(categoryCall);
            repo.vodStreams(streamCall);
        } else {
            repo.seriesCategories(categoryCall);
            repo.series(seriesCall);
        }
    }

    private void done() {
        if (pending > 0) {
            return;
        }
        loading = false;
        if (itemError != null) {
            setError(itemError, new View.OnClickListener() {
                public void onClick(View v) {
                    load();
                }
            });
            return;
        }
        loaded = true;
        clearStatus();
        Items.fold(streams, series);
        index();
        if (categoryError != null) {
            toast(categoryError);
        }
        buildCategories();
        rebuild();
        focusGrid();
    }

    private void index() {
        streamById.clear();
        seriesById.clear();
        for (int i = 0; i < streams.size(); i++) {
            streamById.put(streams.get(i).id, streams.get(i));
        }
        for (int i = 0; i < series.size(); i++) {
            seriesById.put(series.get(i).id, series.get(i));
        }
        history.clear();
        history.addAll(History.load(home, profileId));
        progress.clear();
        for (History.Entry e : history) {
            if ("l".equals(e.type)) {
                continue;
            }
            progress.put(e.type + ":" + e.id, e);
            if ("e".equals(e.type) && e.parentId != 0 && !progress.containsKey("s:" + e.parentId)) {
                progress.put("s:" + e.parentId, e);
            }
        }
    }

    private void buildCategories() {
        Map<String, Integer> counts = new HashMap<String, Integer>();
        if (mode == MODE_SERIES) {
            for (Series s : series) {
                increment(counts, s.categoryId);
            }
        } else {
            for (Stream s : streams) {
                increment(counts, s.categoryId);
            }
        }
        boolean hideAdult = Settings.hideAdult(home);
        hiddenCategories.clear();

        categories.clear();
        Category all = new Category(CAT_ALL, mode == MODE_LIVE ? "TODOS OS CANAIS"
                : (mode == MODE_MOVIES ? "TODOS OS FILMES" : "TODAS AS SÉRIES"));
        all.count = mode == MODE_SERIES ? series.size() : streams.size();
        categories.add(all);
        Category watch = new Category(CAT_WATCHLIST, mode == MODE_LIVE ? "FAVORITOS" : "WATCH LIST");
        watch.count = countWatchList();
        categories.add(watch);
        if (mode == MODE_LIVE) {
            Category hist = new Category(CAT_HISTORY, "HISTÓRICO");
            hist.count = countHistory();
            categories.add(hist);
        }
        if (mode != MODE_LIVE) {
            Category resume = new Category(CAT_RESUME, "CONTINUAR ASSISTINDO");
            resume.count = countResume();
            categories.add(resume);
            Category recent = new Category(CAT_RECENT, mode == MODE_MOVIES
                    ? "ADICIONADOS RECENTEMENTE" : "ADICIONADAS RECENTEMENTE");
            recent.count = all.count;
            categories.add(recent);
        }
        for (Category c : serverCategoryCache) {
            if (hideAdult && c.locked) {
                hiddenCategories.add(c.id);
                continue;
            }
            Integer n = counts.get(c.id);
            c.count = n == null ? 0 : n;
            categories.add(c);
        }
        sidebar.setCategories(categories);
    }

    private static void increment(Map<String, Integer> counts, String key) {
        Integer current = counts.get(key);
        counts.put(key, current == null ? 1 : current + 1);
    }

    private int countHistory() {
        int n = 0;
        for (History.Entry e : history) {
            if ("l".equals(e.type) && streamById.containsKey(e.id)) {
                n++;
            }
        }
        return n;
    }

    private int countResume() {
        if (mode == MODE_MOVIES) {
            int n = 0;
            for (History.Entry e : history) {
                if ("m".equals(e.type) && e.resumable() && streamById.containsKey(e.id)) {
                    n++;
                }
            }
            return n;
        }
        Set<Integer> seen = new HashSet<Integer>();
        for (History.Entry e : history) {
            if ("e".equals(e.type) && e.resumable() && e.parentId != 0
                    && seriesById.containsKey(e.parentId)) {
                seen.add(e.parentId);
            }
        }
        return seen.size();
    }

    private int countWatchList() {
        int n = 0;
        if (mode == MODE_SERIES) {
            for (Series s : series) {
                if (watchList.has(WatchList.TYPE_SERIES, s.id)) {
                    n++;
                }
            }
        } else {
            String type = mode == MODE_LIVE ? WatchList.TYPE_LIVE : WatchList.TYPE_MOVIE;
            for (Stream s : streams) {
                if (watchList.has(type, s.id)) {
                    n++;
                }
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ panel

    public void onCategory(int index) {
        selected = index;
        sidebar.setSelected(index);
        rebuild();
    }

    public void onMenu() {
        final String[] items = {
                "Ordem do servidor", "Nome (A–Z)", "Nome (Z–A)", "Mais recentes", "Melhor nota",
                isSidebarVisible() ? "Ocultar categorias" : "Mostrar categorias", "Tela inicial"
        };
        home.showMenu("Opções", items, sort, new BaseActivity.MenuCallback() {
            public void onSelect(int index) {
                if (index <= SORT_RATING) {
                    sort = index;
                    rebuild();
                } else if (index == 5) {
                    onClosePressed();
                } else {
                    home.goHome();
                }
            }
        });
    }

    // ------------------------------------------------------------------ header

    public void onQueryChanged(String text) {
        query = text == null ? "" : text;
        rebuild();
    }

    // ------------------------------------------------------------------ grid

    private boolean visible(String categoryId) {
        return !hiddenCategories.contains(categoryId);
    }

    private boolean matches(String categoryId, String type, int id, String wanted) {
        if (!visible(categoryId)) {
            return false;
        }
        if (CAT_ALL.equals(wanted)) {
            return true;
        }
        if (CAT_WATCHLIST.equals(wanted)) {
            return watchList.has(type, id);
        }
        return wanted.equals(categoryId);
    }

    private PosterItem movieItem(Stream s) {
        PosterItem item = Items.movie(s, watchList);
        item.progress = Items.progressOf(progress.get("m:" + s.id));
        return item;
    }

    private PosterItem seriesItem(Series s) {
        PosterItem item = Items.series(s, watchList);
        item.progress = Items.progressOf(progress.get("s:" + s.id));
        return item;
    }

    private static double ratingValue(String rating) {
        try {
            return Double.parseDouble(rating);
        } catch (Exception e) {
            return 0d;
        }
    }

    private void sortStreams(List<Stream> list) {
        switch (sort) {
            case SORT_AZ:
                Collections.sort(list, new Comparator<Stream>() {
                    public int compare(Stream a, Stream b) {
                        return a.folded.compareTo(b.folded);
                    }
                });
                break;
            case SORT_ZA:
                Collections.sort(list, new Comparator<Stream>() {
                    public int compare(Stream a, Stream b) {
                        return b.folded.compareTo(a.folded);
                    }
                });
                break;
            case SORT_NEWEST:
                Collections.sort(list, new Comparator<Stream>() {
                    public int compare(Stream a, Stream b) {
                        return a.added < b.added ? 1 : (a.added > b.added ? -1 : 0);
                    }
                });
                break;
            case SORT_RATING:
                Collections.sort(list, new Comparator<Stream>() {
                    public int compare(Stream a, Stream b) {
                        double ra = ratingValue(a.rating);
                        double rb = ratingValue(b.rating);
                        return ra < rb ? 1 : (ra > rb ? -1 : a.folded.compareTo(b.folded));
                    }
                });
                break;
            default:
                break;
        }
    }

    private void sortSeries(List<Series> list) {
        switch (sort) {
            case SORT_AZ:
                Collections.sort(list, new Comparator<Series>() {
                    public int compare(Series a, Series b) {
                        return a.folded.compareTo(b.folded);
                    }
                });
                break;
            case SORT_ZA:
                Collections.sort(list, new Comparator<Series>() {
                    public int compare(Series a, Series b) {
                        return b.folded.compareTo(a.folded);
                    }
                });
                break;
            case SORT_NEWEST:
                Collections.sort(list, new Comparator<Series>() {
                    public int compare(Series a, Series b) {
                        return a.added < b.added ? 1 : (a.added > b.added ? -1 : 0);
                    }
                });
                break;
            case SORT_RATING:
                Collections.sort(list, new Comparator<Series>() {
                    public int compare(Series a, Series b) {
                        double ra = ratingValue(a.rating);
                        double rb = ratingValue(b.rating);
                        return ra < rb ? 1 : (ra > rb ? -1 : a.folded.compareTo(b.folded));
                    }
                });
                break;
            default:
                break;
        }
    }

    private void rebuild() {
        if (!loaded) {
            return;
        }
        Category category = sidebar.category(selected);
        String wanted = category == null ? CAT_ALL : category.id;
        String needle = Texts.fold(query);
        boolean search = needle.length() > 0;
        List<PosterItem> items = new ArrayList<PosterItem>();

        if (mode == MODE_SERIES) {
            if (CAT_RESUME.equals(wanted)) {
                Set<Integer> seen = new HashSet<Integer>();
                for (History.Entry e : history) {
                    if (!"e".equals(e.type) || !e.resumable() || e.parentId == 0
                            || !seen.add(e.parentId)) {
                        continue;
                    }
                    Series s = seriesById.get(e.parentId);
                    if (s != null && visible(s.categoryId)
                            && (!search || s.folded.contains(needle))) {
                        items.add(seriesItem(s));
                    }
                }
            } else {
                List<Series> list = new ArrayList<Series>();
                for (Series s : series) {
                    if (matches(s.categoryId, WatchList.TYPE_SERIES, s.id, wanted)) {
                        list.add(s);
                    }
                }
                if (CAT_RECENT.equals(wanted)) {
                    Collections.sort(list, new Comparator<Series>() {
                        public int compare(Series a, Series b) {
                            return a.added < b.added ? 1 : (a.added > b.added ? -1 : 0);
                        }
                    });
                    if (list.size() > RECENT_LIMIT) {
                        list = new ArrayList<Series>(list.subList(0, RECENT_LIMIT));
                    }
                } else {
                    sortSeries(list);
                }
                for (int i = 0; i < list.size(); i++) {
                    Series s = list.get(i);
                    if (!search || s.folded.contains(needle)) {
                        items.add(seriesItem(s));
                    }
                }
            }
        } else {
            String type = mode == MODE_LIVE ? WatchList.TYPE_LIVE : WatchList.TYPE_MOVIE;
            if (CAT_HISTORY.equals(wanted)) {
                for (History.Entry e : history) {
                    Stream s = "l".equals(e.type) ? streamById.get(e.id) : null;
                    if (s != null && visible(s.categoryId)
                            && (!search || s.folded.contains(needle))) {
                        PosterItem item = Items.channel(s, watchList);
                        applyEpg(item);
                        items.add(item);
                    }
                }
            } else if (CAT_RESUME.equals(wanted)) {
                for (History.Entry e : history) {
                    Stream s = "m".equals(e.type) && e.resumable() ? streamById.get(e.id) : null;
                    if (s != null && visible(s.categoryId)
                            && (!search || s.folded.contains(needle))) {
                        items.add(movieItem(s));
                    }
                }
            } else {
                List<Stream> list = new ArrayList<Stream>();
                for (Stream s : streams) {
                    if (matches(s.categoryId, type, s.id, wanted)) {
                        list.add(s);
                    }
                }
                if (CAT_RECENT.equals(wanted)) {
                    Collections.sort(list, new Comparator<Stream>() {
                        public int compare(Stream a, Stream b) {
                            return a.added < b.added ? 1 : (a.added > b.added ? -1 : 0);
                        }
                    });
                    if (list.size() > RECENT_LIMIT) {
                        list = new ArrayList<Stream>(list.subList(0, RECENT_LIMIT));
                    }
                } else {
                    sortStreams(list);
                }
                for (int i = 0; i < list.size(); i++) {
                    Stream s = list.get(i);
                    if (!search || s.folded.contains(needle)) {
                        PosterItem item;
                        if (mode == MODE_LIVE) {
                            item = Items.channel(s, watchList);
                            applyEpg(item);
                        } else {
                            item = movieItem(s);
                        }
                        items.add(item);
                    }
                }
            }
        }

        adapter().setItems(items);
        header.setTitle(category == null ? sectionLabel : category.name,
                category != null && category.locked);
        header.setCount(items.size());
        header.setMenuChip(mode == MODE_LIVE ? null : "Ordenar: " + SORT_CHIP[sort]);
        if (grid() != null) {
            grid().post(new Runnable() {
                public void run() {
                    requestVisibleEpg();
                }
            });
        }
        if (items.isEmpty()) {
            showEmpty(query.length() > 0 ? "Nenhum resultado para \"" + query + "\"."
                    : "Nenhum item nesta categoria.");
        } else {
            showEmpty(null);
        }
    }

    /** Id of the category being shown ("" for the special rows), used by the live screen. */
    private String currentCategoryId() {
        Category category = sidebar.category(selected);
        if (category == null || CAT_HISTORY.equals(category.id) || CAT_WATCHLIST.equals(category.id)) {
            return "";
        }
        return category.id;
    }

    private void updateWatchListCount() {
        for (Category c : categories) {
            if (CAT_WATCHLIST.equals(c.id)) {
                c.count = countWatchList();
            }
        }
        sidebar.updateCategories(categories);
        sidebar.setSelected(selected);
    }

    // ------------------------------------------------------------------ grid callbacks

    /** OK / click on a card: the item plays straight away in the native player. */
    public void onClick(PosterItem item) {
        if (item.kind == PosterItem.KIND_SERIES) {
            home.playSeries((Series) item.ref);
        } else if (item.kind == PosterItem.KIND_CHANNEL) {
            home.playChannel((Stream) item.ref, currentCategoryId());
        } else {
            home.playMovie((Stream) item.ref);
        }
    }

    public void onLongClick(PosterItem item) {
        boolean added = Items.toggleWatchList(item, watchList);
        toast(added ? "Adicionado à Watch List" : "Removido da Watch List");
        // rebind the visible cards in place so the focus stays on this item
        adapter().refreshVisible(grid());
        updateWatchListCount();
        Category current = sidebar.category(selected);
        if (current != null && CAT_WATCHLIST.equals(current.id)) {
            // the item no longer belongs to the list being shown
            rebuild();
            focusGrid();
        }
    }
}
