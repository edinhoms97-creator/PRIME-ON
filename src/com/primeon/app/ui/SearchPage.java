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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Global search across movies, series and live channels, in the same shell as the
 * catalogue: type filters on the left, search field and result grid on the right.
 */
public class SearchPage extends ShellPage {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_MOVIES = 1;
    private static final int FILTER_SERIES = 2;
    private static final int FILTER_CHANNELS = 3;
    private static final String[] FILTER_NAMES = {"TUDO", "FILMES", "SÉRIES", "CANAIS"};
    private static final int MAX_RESULTS = 300;
    private static final int MIN_QUERY = 2;

    private final List<Category> filters = new ArrayList<Category>();
    private final List<Category> liveCategories = new ArrayList<Category>();
    private final List<Category> vodCategories = new ArrayList<Category>();
    private final List<Category> seriesCategories = new ArrayList<Category>();
    private final Set<String> hidden = new HashSet<String>();
    private final List<Stream> live = new ArrayList<Stream>();
    private final List<Stream> movies = new ArrayList<Stream>();
    private final List<Series> series = new ArrayList<Series>();

    private WatchList watchList;
    private String profileId = "";
    private boolean loaded;
    private boolean loading;
    private int pending;
    private String error;
    private int filter = FILTER_ALL;
    private String query = "";
    /** Layout currently applied to the grid (the Séries layout unless the filter is Filmes). */
    private int gridStyle = -1;
    /** Bumped on every reload: callbacks of an older load are ignored. */
    private int generation;

    public SearchPage(HomeActivity home) {
        super(home, TopBar.SECTION_NONE, STYLE_SERIES, false);
        // full-width page: the filters become tabs with their result counts
        useTabs(true);
        setupGrid();
        adapter().setShowTags(true);
        header.setMenuVisible(false);
        for (String name : FILTER_NAMES) {
            filters.add(new Category(name, name));
        }
        sidebar.setCategories(filters);
    }

    // ------------------------------------------------------------------ lifecycle

    public void onShow() {
        bindProfile();
        if (!header.isSearching()) {
            header.showSearch();
        }
        if (!loaded && !loading) {
            load();
        } else if (loaded) {
            run();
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
        Items.fold(live, series);
        Items.fold(movies, null);
        indexHidden();
        loaded = true;
        run();
    }

    private void indexHidden() {
        hidden.clear();
        if (!Settings.hideAdult(home)) {
            return;
        }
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

    /**
     * Results keep the layout of their own screen: movies in 4 columns with the title over
     * the artwork (Filmes), channels in 5 columns (TV), series in 5 columns with the title
     * under the card (Séries). Mixed results are laid out like Séries and carry a type tag.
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

    private void run() {
        if (!loaded) {
            return;
        }
        applyStyle();
        String needle = Texts.fold(query);
        List<PosterItem> items = new ArrayList<PosterItem>();
        int movieCount = 0;
        int seriesCount = 0;
        int channelCount = 0;
        if (needle.length() >= MIN_QUERY) {
            if (filter == FILTER_ALL || filter == FILTER_MOVIES) {
                for (int i = 0; i < movies.size(); i++) {
                    Stream s = movies.get(i);
                    if (!s.folded.contains(needle) || hidden.contains("m:" + s.categoryId)) {
                        continue;
                    }
                    movieCount++;
                    if (items.size() < MAX_RESULTS) {
                        items.add(Items.movie(s, watchList));
                    }
                }
            }
            if (filter == FILTER_ALL || filter == FILTER_SERIES) {
                for (int i = 0; i < series.size(); i++) {
                    Series s = series.get(i);
                    if (!s.folded.contains(needle) || hidden.contains("s:" + s.categoryId)) {
                        continue;
                    }
                    seriesCount++;
                    if (items.size() < MAX_RESULTS) {
                        items.add(Items.series(s, watchList));
                    }
                }
            }
            if (filter == FILTER_ALL || filter == FILTER_CHANNELS) {
                for (int i = 0; i < live.size(); i++) {
                    Stream s = live.get(i);
                    if (!s.folded.contains(needle) || hidden.contains("l:" + s.categoryId)) {
                        continue;
                    }
                    channelCount++;
                    if (items.size() < MAX_RESULTS) {
                        items.add(Items.channel(s, watchList));
                    }
                }
            }
        }
        filters.get(FILTER_ALL).count = movieCount + seriesCount + channelCount;
        filters.get(FILTER_MOVIES).count = movieCount;
        filters.get(FILTER_SERIES).count = seriesCount;
        filters.get(FILTER_CHANNELS).count = channelCount;
        sidebar.updateCategories(filters);
        sidebar.setSelected(filter);

        adapter().setItems(items);
        header.setTitle(needle.length() >= MIN_QUERY
                ? "Resultados para “" + query.trim() + "”" : "Buscar", false);
        String message = null;
        if (needle.length() < MIN_QUERY) {
            message = "Digite o nome de um filme, série ou canal.";
        } else if (items.isEmpty()) {
            message = "Nenhum resultado para \"" + query.trim() + "\".";
        }
        showEmpty(message);
    }

    // ------------------------------------------------------------------ callbacks

    public void onCategory(int index) {
        filter = index;
        sidebar.setSelected(index);
        run();
    }

    public boolean onBack() {
        if (header.isSearching()) {
            header.hideSearch();
            focusGrid();
            return true;
        }
        return false;
    }

    public void onQueryChanged(String text) {
        query = text == null ? "" : text;
        run();
    }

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
        boolean added = Items.toggleWatchList(item, watchList);
        toast(added ? "Adicionado à Watch List" : "Removido da Watch List");
        adapter().refreshVisible(grid());
    }
}
