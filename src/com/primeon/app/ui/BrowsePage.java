package com.primeon.app.ui;

import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.primeon.app.model.Category;
import com.primeon.app.model.Favorites;
import com.primeon.app.model.History;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Series;
import com.primeon.app.model.Settings;
import com.primeon.app.model.Stream;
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

import com.primeon.app.model.Media;

/**
 * Catalogue screen used for Canais (reference image 1), Filmes and Séries (reference image 2):
 * the category panel on the left and a five-column grid of channel cards / posters on the
 * right, over the dark smoky backdrop.
 */
public class BrowsePage extends Page implements CategoryPanel.Listener, PosterAdapter.OnClick,
        ContentHeader.Listener {

    public static final int MODE_LIVE = 0;
    public static final int MODE_MOVIES = 1;
    public static final int MODE_SERIES = 2;

    private static final String CAT_ALL = "";
    private static final String CAT_FAV = "fav";
    private static final String CAT_HISTORY = "hist";
    private static final String CAT_RESUME = "resume";
    private static final String CAT_RECENT = "recent";

    private static final int SORT_SERVER = 0;
    private static final int SORT_AZ = 1;
    private static final int SORT_ZA = 2;
    private static final int SORT_NEWEST = 3;
    private static final int SORT_RATING = 4;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final int mode;
    private final FrameLayout body;
    private final CategoryPanel sidebar;
    private final ContentHeader header;
    private final GridView grid;
    private final PosterAdapter adapter;
    private final TextView empty;
    private final String sectionLabel;
    private final int sectionIcon;

    private final List<Category> categories = new ArrayList<Category>();
    private final List<Category> serverCategoryCache = new ArrayList<Category>();
    private final List<Stream> streams = new ArrayList<Stream>();
    private final List<Series> series = new ArrayList<Series>();
    private final List<History.Entry> history = new ArrayList<History.Entry>();
    private final Map<String, History.Entry> progress = new HashMap<String, History.Entry>();
    private final Map<Integer, Stream> streamById = new HashMap<Integer, Stream>();
    private final Map<Integer, Series> seriesById = new HashMap<Integer, Series>();
    private final Set<String> hiddenCategories = new HashSet<String>();

    private Favorites favorites;
    private String profileId = "";
    private boolean loaded;
    private boolean loading;
    private boolean sidebarVisible = true;
    private int pending;
    private String itemError;
    private String categoryError;
    private int selected;
    private int sort = SORT_SERVER;
    private String query = "";

    public BrowsePage(HomeActivity home, int mode) {
        super(home);
        this.mode = mode;
        if (mode == MODE_LIVE) {
            sectionLabel = "Canais";
            sectionIcon = IconDrawable.TV;
        } else if (mode == MODE_MOVIES) {
            sectionLabel = "Filmes";
            sectionIcon = IconDrawable.MOVIE;
        } else {
            sectionLabel = "Séries";
            sectionIcon = IconDrawable.SERIES;
        }

        body = new FrameLayout(home);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout row = Ui.row(home);
        row.setGravity(Gravity.TOP);
        body.addView(row, new FrameLayout.LayoutParams(MATCH, MATCH));

        sidebar = new CategoryPanel(home, sectionLabel, true, this);
        row.addView(sidebar, Ui.lp(Ui.px(CategoryPanel.WIDTH), MATCH));

        FrameLayout right = new FrameLayout(home);
        row.addView(right, Ui.lp(0, MATCH, 1f));
        right.addView(Backdrop.view(home), new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout content = Ui.column(home);
        right.addView(content, new FrameLayout.LayoutParams(MATCH, MATCH));

        header = new ContentHeader(home, sectionLabel, sectionIcon, this);
        content.addView(header, Ui.lp(MATCH, Ui.px(ContentHeader.HEIGHT)));

        adapter = new PosterAdapter(home, this);
        grid = new GridView(home);
        grid.setAdapter(adapter);
        grid.setNumColumns(5);
        grid.setStretchMode(GridView.NO_STRETCH);
        grid.setSelector(new ColorDrawable(0x00000000));
        grid.setVerticalSpacing(Ui.px(7));
        grid.setHorizontalSpacing(Ui.px(7.2f));
        grid.setPadding(Ui.px(1), 0, Ui.px(7.5f), Ui.px(7));
        grid.setClipToPadding(false);
        grid.setFocusable(false);
        grid.setFocusableInTouchMode(false);
        grid.setVerticalScrollBarEnabled(false);
        content.addView(grid, Ui.lp(MATCH, 0, 1f));

        empty = Ui.label(home, "", 11, Ui.TEXT_DIM, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        FrameLayout.LayoutParams emptyParams = new FrameLayout.LayoutParams(MATCH, MATCH);
        emptyParams.topMargin = Ui.px(ContentHeader.HEIGHT);
        right.addView(empty, emptyParams);

        applySidebar();
    }

    protected FrameLayout body() {
        return body;
    }

    private void applySidebar() {
        sidebar.setVisibility(sidebarVisible ? View.VISIBLE : View.GONE);
        header.setListVisible(!sidebarVisible);
        int designWidth = sidebarVisible ? 640 - CategoryPanel.WIDTH : 640;
        int spacing = Ui.px(7.2f);
        int columnWidth = (Ui.px(designWidth) - Ui.px(8.5f) - 4 * spacing) / 5;
        grid.setColumnWidth(columnWidth);
        adapter.setCardWidthPx(columnWidth);
    }

    // ------------------------------------------------------------------ lifecycle

    public void onShow() {
        bindProfile();
        if (!loaded && !loading) {
            load();
        } else if (loaded) {
            refreshCounts();
            rebuild();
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
            } else if (CAT_FAV.equals(c.id)) {
                c.count = countFavorites();
            } else if (CAT_RESUME.equals(c.id)) {
                c.count = countResume();
            }
        }
        sidebar.updateCategories(categories);
        sidebar.setSelected(selected);
    }

    public void onProfileChanged() {
        loaded = false;
        loading = false;
        streams.clear();
        series.clear();
        categories.clear();
        adapter.setItems(null);
        favorites = null;
        bindProfile();
    }

    private void bindProfile() {
        Profile p = Repository.get(home).profile();
        String id = p == null ? "" : p.id;
        // always re-read: the player or another page may have changed the favourites
        favorites = new Favorites(home, id);
        if (!id.equals(profileId)) {
            profileId = id;
            loaded = false;
            streams.clear();
            series.clear();
            categories.clear();
            adapter.setItems(null);
        }
    }

    private void load() {
        loading = true;
        setLoading(true);
        final Repository repo = Repository.get(home);
        pending = 2;
        itemError = null;
        categoryError = null;

        Call<List<Category>> categoryCall = new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                serverCategoryCache.clear();
                serverCategoryCache.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                categoryError = message;
                pending--;
                done();
            }
        };
        Call<List<Stream>> streamCall = new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                streams.clear();
                streams.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                itemError = message;
                pending--;
                done();
            }
        };
        Call<List<Series>> seriesCall = new Call<List<Series>>() {
            public void onResult(List<Series> result) {
                series.clear();
                series.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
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
        index();
        buildCategories();
    }

    private void index() {
        streamById.clear();
        seriesById.clear();
        for (Stream s : streams) {
            streamById.put(s.id, s);
        }
        for (Series s : series) {
            seriesById.put(s.id, s);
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
        if (mode == MODE_LIVE) {
            Category hist = new Category(CAT_HISTORY, "HISTÓRICO");
            hist.count = countHistory();
            categories.add(hist);
        }
        Category all = new Category(CAT_ALL, mode == MODE_LIVE ? "TODOS OS CANAIS"
                : (mode == MODE_MOVIES ? "TODOS OS FILMES" : "TODAS AS SÉRIES"));
        all.count = mode == MODE_SERIES ? series.size() : streams.size();
        categories.add(all);
        Category fav = new Category(CAT_FAV, "FAVORITOS");
        fav.count = countFavorites();
        categories.add(fav);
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

    private int countFavorites() {
        int n = 0;
        if (mode == MODE_SERIES) {
            for (Series s : series) {
                if (favorites.has(Favorites.key("s", s.id))) {
                    n++;
                }
            }
        } else {
            String type = mode == MODE_LIVE ? "l" : "m";
            for (Stream s : streams) {
                if (favorites.has(Favorites.key(type, s.id))) {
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

    public void onBackPressed() {
        home.goHome();
    }

    public void onClosePressed() {
        sidebarVisible = !sidebarVisible;
        applySidebar();
        if (loaded) {
            rebuild();
        }
    }

    public boolean onBack() {
        if (header.isSearching()) {
            header.hideSearch();
            Ui.focusFirst(grid);
            return true;
        }
        if (!sidebarVisible) {
            sidebarVisible = true;
            applySidebar();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ header

    public void onQueryChanged(String text) {
        query = text == null ? "" : text;
        rebuild();
    }

    public void onMenu() {
        final String[] items = {
                "Ordem do servidor", "Nome (A–Z)", "Nome (Z–A)", "Mais recentes", "Melhor nota",
                sidebarVisible ? "Ocultar categorias" : "Mostrar categorias", "Tela inicial"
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

    public void onList() {
        if (!sidebarVisible) {
            sidebarVisible = true;
            applySidebar();
        }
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
        if (CAT_FAV.equals(wanted)) {
            return favorites.has(Favorites.key(type, id));
        }
        return wanted.equals(categoryId);
    }

    private PosterItem channelItem(Stream s) {
        PosterItem item = new PosterItem(PosterItem.KIND_CHANNEL, s.name, s.icon, "", s);
        item.favorite = favorites.has(Favorites.key("l", s.id));
        return item;
    }

    private PosterItem movieItem(Stream s) {
        PosterItem item = new PosterItem(PosterItem.KIND_MOVIE, s.name, s.icon, s.rating, s);
        item.favorite = favorites.has(Favorites.key("m", s.id));
        History.Entry e = progress.get("m:" + s.id);
        item.progress = e == null ? -1f : e.progress();
        return item;
    }

    private PosterItem seriesItem(Series s) {
        PosterItem item = new PosterItem(PosterItem.KIND_SERIES, s.name, s.cover, s.rating, s);
        item.favorite = favorites.has(Favorites.key("s", s.id));
        History.Entry e = progress.get("s:" + s.id);
        item.progress = e == null ? -1f : e.progress();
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
                        return Texts.fold(a.name).compareTo(Texts.fold(b.name));
                    }
                });
                break;
            case SORT_ZA:
                Collections.sort(list, new Comparator<Stream>() {
                    public int compare(Stream a, Stream b) {
                        return Texts.fold(b.name).compareTo(Texts.fold(a.name));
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
                        return ra < rb ? 1 : (ra > rb ? -1 : Texts.fold(a.name).compareTo(Texts.fold(b.name)));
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
                        return Texts.fold(a.name).compareTo(Texts.fold(b.name));
                    }
                });
                break;
            case SORT_ZA:
                Collections.sort(list, new Comparator<Series>() {
                    public int compare(Series a, Series b) {
                        return Texts.fold(b.name).compareTo(Texts.fold(a.name));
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
                        return ra < rb ? 1 : (ra > rb ? -1 : Texts.fold(a.name).compareTo(Texts.fold(b.name)));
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
                    if (s != null && visible(s.categoryId) && Texts.contains(s.name, query)) {
                        items.add(seriesItem(s));
                    }
                }
            } else {
                List<Series> list = new ArrayList<Series>();
                for (Series s : series) {
                    if (matches(s.categoryId, "s", s.id, wanted)) {
                        list.add(s);
                    }
                }
                sortSeries(list);
                for (Series s : list) {
                    if (Texts.contains(s.name, query)) {
                        items.add(seriesItem(s));
                    }
                }
            }
        } else {
            String type = mode == MODE_LIVE ? "l" : "m";
            if (CAT_HISTORY.equals(wanted)) {
                for (History.Entry e : history) {
                    Stream s = "l".equals(e.type) ? streamById.get(e.id) : null;
                    if (s != null && visible(s.categoryId) && Texts.contains(s.name, query)) {
                        items.add(channelItem(s));
                    }
                }
            } else if (CAT_RESUME.equals(wanted)) {
                for (History.Entry e : history) {
                    Stream s = "m".equals(e.type) && e.resumable() ? streamById.get(e.id) : null;
                    if (s != null && visible(s.categoryId) && Texts.contains(s.name, query)) {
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
                sortStreams(list);
                for (Stream s : list) {
                    if (Texts.contains(s.name, query)) {
                        items.add(mode == MODE_LIVE ? channelItem(s) : movieItem(s));
                    }
                }
            }
        }

        adapter.setItems(items);
        header.setTitle(category == null ? "" : category.name, category != null && category.locked);
        if (items.isEmpty()) {
            empty.setText(query.length() > 0 ? "Nenhum resultado para \"" + query + "\"."
                    : "Nenhum item nesta categoria.");
            empty.setVisibility(View.VISIBLE);
        } else {
            empty.setVisibility(View.GONE);
        }
        Ui.focusFirst(grid);
    }

    private void toggleFavorite(PosterItem item) {
        String type;
        int id;
        if (item.kind == PosterItem.KIND_SERIES) {
            type = "s";
            id = ((Series) item.ref).id;
        } else if (item.kind == PosterItem.KIND_CHANNEL) {
            type = "l";
            id = ((Stream) item.ref).id;
        } else {
            type = "m";
            id = ((Stream) item.ref).id;
        }
        boolean added = favorites.toggle(Favorites.key(type, id));
        item.favorite = added;
        toast(added ? "Adicionado aos favoritos" : "Removido dos favoritos");
        // rebind the visible cards in place so the focus stays on this item
        adapter.notifyDataSetChanged();
        for (Category c : categories) {
            if (CAT_FAV.equals(c.id)) {
                c.count = countFavorites();
            }
        }
        sidebar.updateCategories(categories);
        sidebar.setSelected(selected);
        Category currentCategory = sidebar.category(selected);
        if (currentCategory != null && CAT_FAV.equals(currentCategory.id)) {
            // the item no longer belongs to the list being shown
            rebuild();
        }
    }

    public void onClick(PosterItem item) {
        if (item.kind == PosterItem.KIND_SERIES) {
            home.openSeries((Series) item.ref);
            return;
        }
        if (item.kind == PosterItem.KIND_CHANNEL) {
            List<Media> playlist = new ArrayList<Media>();
            int index = 0;
            for (PosterItem it : adapter.items()) {
                if (it.kind != PosterItem.KIND_CHANNEL) {
                    continue;
                }
                if (it == item) {
                    index = playlist.size();
                }
                playlist.add(home.liveMedia((Stream) it.ref));
            }
            home.play(playlist, index);
        } else {
            home.play(Collections.singletonList(home.movieMedia((Stream) item.ref)), 0);
        }
    }

    public void onLongClick(PosterItem item) {
        toggleFavorite(item);
    }
}
