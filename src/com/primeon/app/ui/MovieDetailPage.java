package com.primeon.app.ui;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.primeon.app.model.Category;
import com.primeon.app.model.History;
import com.primeon.app.model.MovieInfo;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Settings;
import com.primeon.app.model.Stream;
import com.primeon.app.model.WatchList;
import com.primeon.app.net.Repository;
import com.primeon.app.util.Texts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Movie details: poster, synopsis, cast and the "Assistir" / "Watch List" pills, with the
 * left panel listing other movies (related, the whole catalogue and the Watch List) so the
 * user can keep browsing without leaving the screen.
 */
public class MovieDetailPage extends ShellPage {

    private static final String ROW_RELATED = "related";
    private static final String ROW_ALL = "all";
    private static final String ROW_WATCHLIST = "watchlist";
    private static final int LIMIT = 600;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private static final float SIMILAR_W = 75f;
    private static final int SIMILAR_LIMIT = 20;

    private final Stream movie;
    private final DetailHeader detail;
    private final List<PosterItem> similarItems = new ArrayList<PosterItem>();
    private final TextView similarTitle;
    private final HorizontalScrollView similar;
    private final LinearLayout similarTrack;
    private int similarFocus;
    private final List<Category> rows = new ArrayList<Category>();
    private final List<Stream> all = new ArrayList<Stream>();
    private final List<Stream> streams = new ArrayList<Stream>();
    private final List<Stream> related = new ArrayList<Stream>();
    private final Map<Integer, Stream> byId = new HashMap<Integer, Stream>();

    private WatchList watchList;
    private String profileId = "";
    private MovieInfo info;
    private boolean loadingInfo;
    private boolean listLoaded;
    private int selected;
    private String query = "";

    public MovieDetailPage(HomeActivity home, Stream movie) {
        super(home, TopBar.SECTION_MOVIES, STYLE_MOVIES, false);
        this.movie = movie;
        // full-width page: the rows of movies become tabs under the detail block
        useTabs(false);
        setupGrid();
        header.setVisibility(View.GONE);

        detail = new DetailHeader(home, "FILME", movie.icon, new DetailHeader.Listener() {
            public void onPlay() {
                MovieDetailPage.this.home.playMovie(MovieDetailPage.this.movie);
            }

            public void onWatchList() {
                toggleWatchList();
            }

            public void onClose() {
                MovieDetailPage.this.home.closeDetail();
            }
        });
        content.addView(detail, 0, Ui.lp(MATCH, WRAP));

        // "Títulos semelhantes": a carousel of square cards under the detail block
        similarTitle = Ui.text(home, "Títulos semelhantes", 8.5f, Ui.TEXT, Ui.inter(600));
        LinearLayout.LayoutParams similarTitleParams = Ui.lp(MATCH, WRAP);
        similarTitleParams.topMargin = Ui.px(13);
        similarTitleParams.bottomMargin = Ui.px(3);
        content.addView(similarTitle, similarTitleParams);
        similar = new HorizontalScrollView(home);
        similar.setHorizontalScrollBarEnabled(false);
        similar.setOverScrollMode(View.OVER_SCROLL_NEVER);
        similar.setFocusable(false);
        similar.setClipToPadding(false);
        similar.setClipChildren(false);
        // room for the outline and the glow of the focused card
        similar.setPadding(0, Ui.px(7), 0, Ui.px(6));
        similarTrack = Ui.row(home);
        similarTrack.setGravity(Gravity.TOP);
        similarTrack.setClipChildren(false);
        similar.addView(similarTrack, new FrameLayout.LayoutParams(WRAP, WRAP));
        int similarHeight = Cards.heightFor(Cards.STYLE_HOME, Ui.px(SIMILAR_W)) + Ui.px(13);
        content.addView(similar, Ui.lp(MATCH, similarHeight));
        similarTitle.setVisibility(View.GONE);
        similar.setVisibility(View.GONE);
    }

    // ------------------------------------------------------------------ lifecycle

    public void onShow() {
        Profile p = Repository.get(home).profile();
        profileId = p == null ? "" : p.id;
        watchList = new WatchList(home, profileId);
        detail.setTitle(movie.name);
        detail.setWatchList(watchList.has(WatchList.TYPE_MOVIE, movie.id));
        bindDetail();
        if (info == null && !loadingInfo) {
            loadInfo();
        }
        if (!listLoaded) {
            loadList();
        } else {
            rebuild();
            focusContent();
        }
    }

    private void loadInfo() {
        loadingInfo = true;
        Repository.get(home).vodInfo(movie.id, new Call<MovieInfo>() {
            public void onResult(MovieInfo result) {
                loadingInfo = false;
                info = result;
                bindDetail();
            }

            public void onError(String message) {
                loadingInfo = false;
                // the list data (title, year, rating) is enough to show the screen
            }
        });
    }

    private void bindDetail() {
        String rating = info != null && info.rating.length() > 0 ? info.rating : movie.rating;
        String year = info != null && info.year.length() > 0 ? info.year : movie.year;
        StringBuilder meta = new StringBuilder();
        if (rating != null && rating.length() > 0) {
            meta.append(rating).append("/10");
        }
        if (year != null && year.length() > 0) {
            append(meta, year);
        }
        if (info != null) {
            append(meta, info.durationLabel());
            append(meta, info.genre);
        }
        detail.setMeta(meta.toString());
        detail.setPlot(info == null ? "" : info.plot);
        String extra = "";
        if (info != null && info.age != null && info.age.length() > 0) {
            extra = info.age;
        }
        if (rating != null && rating.length() > 0) {
            extra += (extra.length() > 0 ? " / " : "") + "IMDb " + rating;
        }
        detail.setGenres(info == null ? "" : info.genre, extra);
        if (info != null) {
            detail.setBackdrop(info.backdrop);
        }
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

    private void loadList() {
        setLoading(true);
        final Repository repo = Repository.get(home);
        final List<com.primeon.app.model.Category> categories = new ArrayList<com.primeon.app.model.Category>();
        final int[] pending = {2};
        final String[] error = {null};
        Runnable done = new Runnable() {
            public void run() {
                if (--pending[0] > 0) {
                    return;
                }
                if (error[0] != null) {
                    setError(error[0], new View.OnClickListener() {
                        public void onClick(View v) {
                            loadList();
                        }
                    });
                    return;
                }
                clearStatus();
                Set<String> locked = new HashSet<String>();
                if (Settings.hideAdult(home)) {
                    for (com.primeon.app.model.Category c : categories) {
                        if (c.locked) {
                            locked.add(c.id);
                        }
                    }
                }
                all.clear();
                all.addAll(streams);
                Items.fold(all, null);
                byId.clear();
                related.clear();
                for (Stream s : all) {
                    byId.put(s.id, s);
                    if (s.id != movie.id && s.categoryId.equals(movie.categoryId)
                            && !locked.contains(s.categoryId)) {
                        related.add(s);
                    }
                }
                listLoaded = true;
                buildRows();
                rebuild();
                focusContent();
            }
        };
        repo.vodCategories(new Call<List<com.primeon.app.model.Category>>() {
            public void onResult(List<com.primeon.app.model.Category> result) {
                categories.clear();
                categories.addAll(result);
                done.run();
            }

            public void onError(String message) {
                done.run();
            }
        });
        repo.vodStreams(new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                streams.clear();
                streams.addAll(result);
                done.run();
            }

            public void onError(String message) {
                error[0] = message;
                done.run();
            }
        });
    }

    private int countWatchList() {
        int n = 0;
        for (String key : watchList.keys()) {
            if (key.startsWith(WatchList.TYPE_MOVIE + ":") && byId.containsKey(idOf(key))) {
                n++;
            }
        }
        return n;
    }

    private static int idOf(String key) {
        try {
            return Integer.parseInt(key.substring(key.indexOf(':') + 1));
        } catch (Exception e) {
            return 0;
        }
    }

    private void buildRows() {
        rows.clear();
        Category relatedRow = new Category(ROW_RELATED, "RELACIONADOS");
        relatedRow.count = related.size();
        rows.add(relatedRow);
        Category allRow = new Category(ROW_ALL, "TODOS OS FILMES");
        allRow.count = all.size() - (byId.containsKey(movie.id) ? 1 : 0);
        rows.add(allRow);
        Category watchRow = new Category(ROW_WATCHLIST, "WATCH LIST");
        watchRow.count = countWatchList();
        rows.add(watchRow);
        sidebar.setCategories(rows);
        sidebar.setSelected(selected);
    }

    private void updateCounts() {
        if (rows.size() < 3) {
            return;
        }
        rows.get(2).count = countWatchList();
        sidebar.updateCategories(rows);
        sidebar.setSelected(selected);
    }

    // ------------------------------------------------------------------ grid

    private void rebuild() {
        if (!listLoaded) {
            return;
        }
        Category row = sidebar.category(selected);
        String wanted = row == null ? ROW_RELATED : row.id;
        String needle = Texts.fold(query);
        boolean search = needle.length() > 0;
        Map<Integer, History.Entry> history = new HashMap<Integer, History.Entry>();
        for (History.Entry e : History.load(home, profileId)) {
            if ("m".equals(e.type)) {
                history.put(e.id, e);
            }
        }

        List<PosterItem> items = new ArrayList<PosterItem>();
        if (ROW_WATCHLIST.equals(wanted)) {
            for (String key : watchList.keys()) {
                if (!key.startsWith(WatchList.TYPE_MOVIE + ":")) {
                    continue;
                }
                Stream s = byId.get(idOf(key));
                if (s == null || s.id == movie.id || (search && !s.folded.contains(needle))) {
                    continue;
                }
                items.add(item(s, history));
                if (items.size() >= LIMIT) {
                    break;
                }
            }
        } else {
            List<Stream> source = ROW_RELATED.equals(wanted) ? related : all;
            for (Stream s : source) {
                if (s.id == movie.id || (search && !s.folded.contains(needle))) {
                    continue;
                }
                items.add(item(s, history));
                if (items.size() >= LIMIT) {
                    break;
                }
            }
        }
        adapter().setItems(items);
        // the related films are a carousel like in the reference; the other lists are grids
        boolean strip = ROW_RELATED.equals(wanted) && !search && !items.isEmpty();
        grid().setVisibility(strip ? View.GONE : View.VISIBLE);
        similarTitle.setVisibility(strip ? View.VISIBLE : View.GONE);
        similar.setVisibility(strip ? View.VISIBLE : View.GONE);
        if (strip) {
            buildSimilar(items);
        }
        if (items.isEmpty()) {
            showEmpty(search ? "Nenhum resultado para \"" + query + "\"."
                    : (ROW_WATCHLIST.equals(wanted)
                    ? "Nenhum filme salvo na Watch List."
                    : "Nenhum filme nesta lista."));
        } else {
            showEmpty(null);
        }
    }

    /** Fills the carousel of similar titles (the cards are square with the caption under). */
    private void buildSimilar(List<PosterItem> items) {
        similarItems.clear();
        similarTrack.removeAllViews();
        int width = Ui.px(SIMILAR_W);
        for (PosterItem item : items) {
            if (similarItems.size() >= SIMILAR_LIMIT) {
                break;
            }
            final PosterItem current = item;
            similarItems.add(current);
            Cards.Card card = Cards.tile(home, Cards.STYLE_HOME, width);
            Cards.bind(card, current, width);
            Cards.clickable(card, new View.OnClickListener() {
                public void onClick(View v) {
                    MovieDetailPage.this.onClick(current);
                }
            }, new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    MovieDetailPage.this.onLongClick(current);
                    return true;
                }
            }, new View.OnFocusChangeListener() {
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) {
                        similarFocus = similarItems.indexOf(current);
                    }
                }
            });
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) card.root.getLayoutParams();
            params.rightMargin = Ui.px(8);
            similarTrack.addView(card.root);
        }
    }

    /** Puts the focus on the carousel or on the grid, whichever is showing. */
    private void focusContent() {
        if (similar.getVisibility() == View.VISIBLE) {
            Ui.focusFirst(similarTrack);
        } else {
            focusGrid();
        }
    }

    private PosterItem item(Stream s, Map<Integer, History.Entry> history) {
        PosterItem item = Items.movie(s, watchList);
        item.progress = Items.progressOf(history.get(s.id));
        return item;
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
        home.openMovie((Stream) item.ref);
    }

    public void onLongClick(PosterItem item) {
        boolean added = Items.toggleWatchList(item, watchList);
        toast(added ? "Adicionado à Watch List" : "Removido da Watch List");
        updateCounts();
        Category row = sidebar.category(selected);
        if (similar.getVisibility() == View.VISIBLE) {
            // the marks of the carousel follow the change; the focus stays on its card
            rebuild();
            final int index = Math.min(similarFocus, similarTrack.getChildCount() - 1);
            similarTrack.post(new Runnable() {
                public void run() {
                    View child = similarTrack.getChildAt(index);
                    if (child != null && !child.isFocused()) {
                        child.requestFocus();
                    }
                }
            });
        } else if (row != null && ROW_WATCHLIST.equals(row.id)) {
            rebuild();
            focusGrid();
        } else {
            adapter().refreshVisible(grid());
        }
    }

    private void toggleWatchList() {
        boolean added = watchList.toggle(WatchList.TYPE_MOVIE, movie.id);
        detail.setWatchList(added);
        toast(added ? "Adicionado à Watch List" : "Removido da Watch List");
        updateCounts();
        Category row = sidebar.category(selected);
        if (row != null && ROW_WATCHLIST.equals(row.id)) {
            rebuild();
        }
    }
}
