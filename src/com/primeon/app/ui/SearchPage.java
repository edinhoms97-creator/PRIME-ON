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
import com.primeon.app.model.Media;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Series;
import com.primeon.app.model.Settings;
import com.primeon.app.model.Stream;
import com.primeon.app.net.Repository;
import com.primeon.app.util.Texts;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Global search across movies, series and live channels, in the same shell as the
 * catalogue: filter rows on the left, result grid on the right.
 */
public class SearchPage extends Page implements CategoryPanel.Listener, PosterAdapter.OnClick,
        ContentHeader.Listener {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_MOVIES = 1;
    private static final int FILTER_SERIES = 2;
    private static final int FILTER_CHANNELS = 3;
    private static final String[] FILTER_NAMES = {"TUDO", "FILMES", "SÉRIES", "CANAIS"};
    private static final int MAX_RESULTS = 300;
    private static final int MIN_QUERY = 2;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    private final FrameLayout body;
    private final CategoryPanel sidebar;
    private final ContentHeader header;
    private final GridView grid;
    private final PosterAdapter adapter;
    private final TextView empty;
    private final List<Category> filters = new ArrayList<Category>();
    private final List<Category> liveCategories = new ArrayList<Category>();
    private final List<Category> vodCategories = new ArrayList<Category>();
    private final List<Category> seriesCategories = new ArrayList<Category>();
    private final Set<String> hidden = new HashSet<String>();
    private final List<Stream> live = new ArrayList<Stream>();
    private final List<Stream> movies = new ArrayList<Stream>();
    private final List<Series> series = new ArrayList<Series>();
    private String[] liveFolded = new String[0];
    private String[] moviesFolded = new String[0];
    private String[] seriesFolded = new String[0];

    private Favorites favorites;
    private String profileId = "";
    private boolean loaded;
    private boolean loading;
    private int pending;
    private String error;
    private int filter = FILTER_ALL;
    private String query = "";

    public SearchPage(HomeActivity home) {
        super(home);

        body = new FrameLayout(home);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout row = Ui.row(home);
        row.setGravity(Gravity.TOP);
        body.addView(row, new FrameLayout.LayoutParams(MATCH, MATCH));

        sidebar = new CategoryPanel(home, "BUSCA", false, this);
        row.addView(sidebar, Ui.lp(Ui.px(CategoryPanel.WIDTH), MATCH));

        FrameLayout right = new FrameLayout(home);
        row.addView(right, Ui.lp(0, MATCH, 1f));
        right.addView(Backdrop.view(home), new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout content = Ui.column(home);
        right.addView(content, new FrameLayout.LayoutParams(MATCH, MATCH));

        header = new ContentHeader(home, "Busca", IconDrawable.SEARCH, this);
        header.setMenuVisible(false);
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
        int spacing = Ui.px(7.2f);
        int columnWidth = (Ui.px(640 - CategoryPanel.WIDTH) - Ui.px(8.5f) - 4 * spacing) / 5;
        grid.setColumnWidth(columnWidth);
        adapter.setCardWidthPx(columnWidth);
        content.addView(grid, Ui.lp(MATCH, 0, 1f));

        empty = Ui.label(home, "", 11, Ui.TEXT_DIM, false);
        empty.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams emptyParams = new FrameLayout.LayoutParams(MATCH, MATCH);
        emptyParams.topMargin = Ui.px(ContentHeader.HEIGHT);
        right.addView(empty, emptyParams);

        for (String name : FILTER_NAMES) {
            filters.add(new Category(name, name));
        }
        sidebar.setCategories(filters);
    }

    protected FrameLayout body() {
        return body;
    }

    public void onShow() {
        bindProfile();
        if (!header.isSearching() && header.query().length() == 0) {
            header.showSearch();
        }
        if (!loaded && !loading) {
            load();
        } else if (loaded) {
            run();
        }
    }

    public void onProfileChanged() {
        loaded = false;
        loading = false;
        live.clear();
        movies.clear();
        series.clear();
        liveCategories.clear();
        vodCategories.clear();
        seriesCategories.clear();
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
        }
    }

    private void load() {
        loading = true;
        setLoading(true);
        error = null;
        Repository repo = Repository.get(home);
        pending = 6;
        repo.liveCategories(new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                liveCategories.clear();
                liveCategories.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                pending--;
                done();
            }
        });
        repo.vodCategories(new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                vodCategories.clear();
                vodCategories.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                pending--;
                done();
            }
        });
        repo.seriesCategories(new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                seriesCategories.clear();
                seriesCategories.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                pending--;
                done();
            }
        });
        repo.liveStreams(new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                live.clear();
                live.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                error = message;
                pending--;
                done();
            }
        });
        repo.vodStreams(new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                movies.clear();
                movies.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                error = message;
                pending--;
                done();
            }
        });
        repo.series(new Call<List<Series>>() {
            public void onResult(List<Series> result) {
                series.clear();
                series.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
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
        new Thread(new Runnable() {
            public void run() {
                final String[] a = fold(live);
                final String[] b = fold(movies);
                final String[] c = foldSeries(series);
                home.runOnUiThread(new Runnable() {
                    public void run() {
                        liveFolded = a;
                        moviesFolded = b;
                        seriesFolded = c;
                        indexHidden();
                        loaded = true;
                        run();
                    }
                });
            }
        }, "primeon-search").start();
    }

    private static String[] fold(List<Stream> list) {
        String[] out = new String[list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = Texts.fold(list.get(i).name);
        }
        return out;
    }

    private static String[] foldSeries(List<Series> list) {
        String[] out = new String[list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = Texts.fold(list.get(i).name);
        }
        return out;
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

    private void run() {
        if (!loaded) {
            return;
        }
        String needle = Texts.fold(query);
        List<PosterItem> items = new ArrayList<PosterItem>();
        int movieCount = 0;
        int seriesCount = 0;
        int channelCount = 0;
        if (needle.length() >= MIN_QUERY) {
            if (filter == FILTER_ALL || filter == FILTER_MOVIES) {
                for (int i = 0; i < movies.size(); i++) {
                    if (!moviesFolded[i].contains(needle)
                            || hidden.contains("m:" + movies.get(i).categoryId)) {
                        continue;
                    }
                    movieCount++;
                    if (items.size() < MAX_RESULTS) {
                        Stream s = movies.get(i);
                        PosterItem item = new PosterItem(PosterItem.KIND_MOVIE, s.name, s.icon,
                                s.rating, s);
                        item.favorite = favorites.has(Favorites.key("m", s.id));
                        items.add(item);
                    }
                }
            }
            if (filter == FILTER_ALL || filter == FILTER_SERIES) {
                for (int i = 0; i < series.size(); i++) {
                    if (!seriesFolded[i].contains(needle)
                            || hidden.contains("s:" + series.get(i).categoryId)) {
                        continue;
                    }
                    seriesCount++;
                    if (items.size() < MAX_RESULTS) {
                        Series s = series.get(i);
                        PosterItem item = new PosterItem(PosterItem.KIND_SERIES, s.name, s.cover,
                                s.rating, s);
                        item.favorite = favorites.has(Favorites.key("s", s.id));
                        items.add(item);
                    }
                }
            }
            if (filter == FILTER_ALL || filter == FILTER_CHANNELS) {
                for (int i = 0; i < live.size(); i++) {
                    if (!liveFolded[i].contains(needle)
                            || hidden.contains("l:" + live.get(i).categoryId)) {
                        continue;
                    }
                    channelCount++;
                    if (items.size() < MAX_RESULTS) {
                        Stream s = live.get(i);
                        PosterItem item = new PosterItem(PosterItem.KIND_CHANNEL, s.name, s.icon,
                                "", s);
                        item.favorite = favorites.has(Favorites.key("l", s.id));
                        items.add(item);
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

        adapter.setItems(items);
        header.setTitle(needle.length() > 0 ? "\"" + query.trim() + "\"" : "BUSCA", false);
        String message = null;
        if (needle.length() < MIN_QUERY) {
            message = "Digite o nome de um filme, série ou canal.";
        } else if (items.isEmpty()) {
            message = "Nenhum resultado para \"" + query.trim() + "\".";
        }
        empty.setText(message == null ? "" : message);
        empty.setVisibility(message == null ? View.GONE : View.VISIBLE);
    }

    // ------------------------------------------------------------------ callbacks

    public void onCategory(int index) {
        filter = index;
        sidebar.setSelected(index);
        run();
    }

    public void onBackPressed() {
        home.goHome();
    }

    public void onClosePressed() {
        home.goHome();
    }

    public boolean onBack() {
        if (header.isSearching()) {
            header.hideSearch();
            Ui.focusFirst(grid);
            return true;
        }
        return false;
    }

    public void onQueryChanged(String text) {
        query = text == null ? "" : text;
        run();
    }

    public void onMenu() {
    }

    public void onList() {
    }

    public void onClick(PosterItem item) {
        if (item.kind == PosterItem.KIND_SERIES) {
            home.openSeries((Series) item.ref);
        } else if (item.kind == PosterItem.KIND_CHANNEL) {
            home.play(Collections.singletonList(home.liveMedia((Stream) item.ref)), 0);
        } else {
            home.play(Collections.singletonList(home.movieMedia((Stream) item.ref)), 0);
        }
    }

    public void onLongClick(PosterItem item) {
        if (favorites == null) {
            return;
        }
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
        item.favorite = favorites.toggle(Favorites.key(type, id));
        toast(item.favorite ? "Adicionado aos favoritos" : "Removido dos favoritos");
        adapter.notifyDataSetChanged();
    }
}
