package com.primeon.app.ui;

import android.view.View;

import com.primeon.app.model.Category;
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
 * Watch List: every movie, series and channel the user saved, in the order they were added.
 * The left panel filters by type (with counters); a long press on a card removes it and the
 * list, the counters and the cards update immediately.
 */
public class WatchListPage extends ShellPage {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_MOVIES = 1;
    private static final int FILTER_SERIES = 2;
    private static final int FILTER_CHANNELS = 3;
    private static final String[] FILTER_NAMES = {"TODOS", "FILMES", "SÉRIES", "CANAIS"};

    private static final int SORT_ADDED = 0;
    private static final int SORT_AZ = 1;
    private static final int SORT_ZA = 2;

    private final List<Category> filters = new ArrayList<Category>();
    private final List<Category> liveCategories = new ArrayList<Category>();
    private final List<Category> vodCategories = new ArrayList<Category>();
    private final List<Category> seriesCategories = new ArrayList<Category>();
    private final Set<String> hidden = new HashSet<String>();
    private final List<Stream> live = new ArrayList<Stream>();
    private final List<Stream> movies = new ArrayList<Stream>();
    private final List<Series> series = new ArrayList<Series>();
    private final Map<Integer, Stream> liveById = new HashMap<Integer, Stream>();
    private final Map<Integer, Stream> movieById = new HashMap<Integer, Stream>();
    private final Map<Integer, Series> seriesById = new HashMap<Integer, Series>();

    private WatchList watchList;
    private String profileId = "";
    private boolean loaded;
    private boolean loading;
    private int pending;
    private String error;
    private int filter = FILTER_ALL;
    private int sort = SORT_ADDED;
    private String query = "";
    /** Layout currently applied to the grid (the Séries layout unless the filter is Filmes). */
    private int gridStyle = -1;
    /** Bumped on every reload: callbacks of an older load are ignored. */
    private int generation;

    public WatchListPage(HomeActivity home) {
        super(home, TopBar.SECTION_WATCHLIST, STYLE_SERIES, false);
        // full-width page: the filters become tabs with their item counts
        useTabs(true);
        setupGrid();
        adapter().setShowTags(true);
        for (String name : FILTER_NAMES) {
            filters.add(new Category(name, name));
        }
        sidebar.setCategories(filters);
    }

    // ------------------------------------------------------------------ lifecycle

    public void onShow() {
        bindProfile();
        if (!loaded && !loading) {
            load();
        } else if (loaded) {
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
        // always re-read: another screen or the player may have changed the list
        watchList = new WatchList(home, id);
        if (!id.equals(profileId)) {
            profileId = id;
            loaded = false;
        }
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

    // ------------------------------------------------------------------ list

    private PosterItem resolve(String key) {
        int colon = key.indexOf(':');
        if (colon <= 0) {
            return null;
        }
        String type = key.substring(0, colon);
        int id;
        try {
            id = Integer.parseInt(key.substring(colon + 1));
        } catch (NumberFormatException e) {
            return null;
        }
        if (WatchList.TYPE_MOVIE.equals(type)) {
            Stream s = movieById.get(id);
            return s != null && !hidden.contains("m:" + s.categoryId) ? Items.movie(s, watchList) : null;
        }
        if (WatchList.TYPE_SERIES.equals(type)) {
            Series s = seriesById.get(id);
            return s != null && !hidden.contains("s:" + s.categoryId) ? Items.series(s, watchList) : null;
        }
        if (WatchList.TYPE_LIVE.equals(type)) {
            Stream s = liveById.get(id);
            return s != null && !hidden.contains("l:" + s.categoryId) ? Items.channel(s, watchList) : null;
        }
        return null;
    }

    private static int kindOf(PosterItem item) {
        if (item.kind == PosterItem.KIND_MOVIE) {
            return FILTER_MOVIES;
        }
        if (item.kind == PosterItem.KIND_SERIES) {
            return FILTER_SERIES;
        }
        return FILTER_CHANNELS;
    }

    /**
     * Cards keep the layout of their own screen: movies in 4 columns with the title over the
     * artwork (Filmes), channels in 5 columns (TV), everything else in 5 columns with the
     * title under the card (Séries).
     */
    private void applyStyle() {
        int style = filter == FILTER_MOVIES ? STYLE_MOVIES
                : (filter == FILTER_CHANNELS ? STYLE_TV : STYLE_SERIES);
        if (style == gridStyle) {
            return;
        }
        gridStyle = style;
        applyStyle(style);
        adapter().setStyle(style == STYLE_MOVIES ? Cards.STYLE_OVER
                : (style == STYLE_TV ? Cards.STYLE_CHANNEL : Cards.STYLE_UNDER));
        adapter().setShowTags(style == STYLE_SERIES);
    }

    private void rebuild() {
        if (!loaded) {
            return;
        }
        applyStyle();
        String needle = Texts.fold(query);
        boolean search = needle.length() > 0;
        int[] counts = new int[FILTER_NAMES.length];
        List<PosterItem> items = new ArrayList<PosterItem>();
        for (String key : watchList.keys()) {
            PosterItem item = resolve(key);
            if (item == null) {
                continue;
            }
            int kind = kindOf(item);
            counts[FILTER_ALL]++;
            counts[kind]++;
            if (filter != FILTER_ALL && filter != kind) {
                continue;
            }
            String name = item.ref instanceof Stream ? ((Stream) item.ref).folded
                    : (item.ref instanceof Series ? ((Series) item.ref).folded : Texts.fold(item.title));
            if (search && !name.contains(needle)) {
                continue;
            }
            items.add(item);
        }
        if (sort != SORT_ADDED) {
            Collections.sort(items, new Comparator<PosterItem>() {
                public int compare(PosterItem a, PosterItem b) {
                    String x = Texts.fold(a.title);
                    String y = Texts.fold(b.title);
                    return sort == SORT_AZ ? x.compareTo(y) : y.compareTo(x);
                }
            });
        }
        for (int i = 0; i < filters.size(); i++) {
            filters.get(i).count = counts[i];
        }
        sidebar.updateCategories(filters);
        sidebar.setSelected(filter);
        adapter().setItems(items);
        header.setTitle("Watch List", false);
        if (items.isEmpty()) {
            showEmpty(search ? "Nenhum resultado para \"" + query + "\"."
                    : (watchList.size() == 0
                    ? "Sua Watch List está vazia. Mantenha pressionado um filme, série ou canal para salvar."
                    : "Nenhum item nesta categoria."));
        } else {
            showEmpty(null);
        }
    }

    // ------------------------------------------------------------------ panel / header

    public void onCategory(int index) {
        filter = index;
        sidebar.setSelected(index);
        rebuild();
    }

    public void onQueryChanged(String text) {
        query = text == null ? "" : text;
        rebuild();
    }

    public void onMenu() {
        final String[] items = {"Ordem de adição", "Nome (A–Z)", "Nome (Z–A)", "Limpar Watch List",
                "Tela inicial"};
        home.showMenu("Opções", items, sort, new BaseActivity.MenuCallback() {
            public void onSelect(int index) {
                if (index <= SORT_ZA) {
                    sort = index;
                    rebuild();
                } else if (index == 3) {
                    confirmClear();
                } else {
                    home.goHome();
                }
            }
        });
    }

    private void confirmClear() {
        if (watchList.size() == 0) {
            toast("A Watch List já está vazia.");
            return;
        }
        home.showDialog("Limpar Watch List",
                "Todos os itens salvos neste perfil serão removidos.", "LIMPAR", "CANCELAR",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        watchList.clear();
                        rebuild();
                        focusGrid();
                        toast("Watch List limpa.");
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
        } else {
            home.playMovie((Stream) item.ref);
        }
    }

    public void onLongClick(PosterItem item) {
        String type = Items.typeOf(item);
        int id = Items.idOf(item);
        if (type == null || id == 0) {
            return;
        }
        watchList.remove(WatchList.key(type, id));
        item.favorite = false;
        toast("Removido da Watch List");
        rebuild();
        focusGrid();
    }
}
