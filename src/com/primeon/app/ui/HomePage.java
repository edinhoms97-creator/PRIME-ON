package com.primeon.app.ui;

import android.graphics.Color;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.primeon.app.model.Category;
import com.primeon.app.model.Episode;
import com.primeon.app.model.History;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Series;
import com.primeon.app.model.Settings;
import com.primeon.app.model.Stream;
import com.primeon.app.model.WatchList;
import com.primeon.app.net.ImageLoader;
import com.primeon.app.net.Repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Home screen (reference image 1): the top bar, a full-bleed hero with the genre pills, the
 * title, the meta line and the "Assistir" / "Mais informações" pills, the carousel dots and
 * the sections below it (Em alta, Histórico, Adicionados recentemente, Watch List, Filmes,
 * Séries, Canais ao vivo). Focusing a poster of the first section previews it in the hero.
 * Every row is fed by the same data as the other screens, so what the user does elsewhere
 * (watching, saving to the Watch List) shows up here on the next visit.
 */
public class HomePage extends Page implements TopBar.Listener {

    private static final int ROW_LIMIT = 30;
    private static final int FEATURED = 8;
    private static final long ROTATE_MS = 10000L;
    private static final float TILE_W = 80f;
    private static final float TILE_H = 118.5f;
    private static final float CHANNEL_H = 83f;
    /** Height of the hero content area; the picture goes a little lower, under the first row. */
    private static final float HERO_HEIGHT = 170f;
    private static final float HERO_IMAGE_HEIGHT = 200f;
    private static final float CONTENT_LEFT = 28f;
    private static final float TITLE_MAX_WIDTH = 330f;
    private static final float TITLE_MAX_SIZE = 25f;
    private static final float TITLE_MIN_SIZE = 12f;

    private static final int STYLE_POSTER = 0;
    private static final int STYLE_HISTORY = 1;
    private static final int STYLE_CHANNEL = 2;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    /** A card of a section: the item it shows and the row it belongs to. */
    private static final class Tile {
        final PosterItem item;
        final Cards.Card card;
        final int row;

        Tile(PosterItem item, Cards.Card card, int row) {
            this.item = item;
            this.card = card;
            this.row = row;
        }
    }

    /** One section of the home: title, "Ver tudo" link and a horizontal strip of cards. */
    private static final class Row {
        final String title;
        final int section;
        final int style;
        final List<PosterItem> items = new ArrayList<PosterItem>();
        LinearLayout box;
        LinearLayout strip;

        Row(String title, int section, int style) {
            this.title = title;
            this.section = section;
            this.style = style;
        }
    }

    private final Handler handler = new Handler();
    private final FrameLayout body;
    private final ScrollView scroll;
    private final LinearLayout column;
    private final TopBar topBar;

    private final FrameLayout hero;
    private final ImageView heroImage;
    private final LinearLayout pills;
    private final TextView titleView;
    private final LinearLayout metaRow;
    private final ImageView starIcon;
    private final TextView metaText;
    private final FrameLayout playButton;
    private final FrameLayout infoButton;
    private final LinearLayout dots;
    private final LinearLayout rowsBox;

    private final ProgressBar progress;
    private final LinearLayout errorBox;
    private final TextView errorText;

    private final List<Row> rows = new ArrayList<Row>();
    private final Map<View, Tile> tiles = new HashMap<View, Tile>();

    private final List<Category> liveCategories = new ArrayList<Category>();
    private final List<Category> vodCategories = new ArrayList<Category>();
    private final List<Category> seriesCategories = new ArrayList<Category>();
    private final List<Stream> live = new ArrayList<Stream>();
    private final List<Stream> movies = new ArrayList<Stream>();
    private final List<Series> series = new ArrayList<Series>();
    private final Map<String, String> categoryNames = new HashMap<String, String>();
    private final Map<Integer, Stream> liveById = new HashMap<Integer, Stream>();
    private final Map<Integer, Stream> movieById = new HashMap<Integer, Stream>();
    private final Map<Integer, Series> seriesById = new HashMap<Integer, Series>();
    private final Map<String, History.Entry> historyByKey = new HashMap<String, History.Entry>();
    private final Set<String> hidden = new HashSet<String>();

    private final List<PosterItem> featured = new ArrayList<PosterItem>();
    private List<PosterItem> trending = new ArrayList<PosterItem>();
    private List<PosterItem> recent = new ArrayList<PosterItem>();
    private List<PosterItem> topMovies = new ArrayList<PosterItem>();
    private List<PosterItem> topSeries = new ArrayList<PosterItem>();
    private List<PosterItem> topChannels = new ArrayList<PosterItem>();
    private List<String> watchKeys = new ArrayList<String>();

    private WatchList watchList;
    private String profileId = "";
    private boolean loaded;
    private boolean loading;
    private boolean visible;
    private int pending;
    private String error;
    private int failures;
    private int heroIndex;
    private PosterItem current;
    /** Key of the card that had the focus (or "hero" for the hero buttons); null at first. */
    private String focusKey;
    private int focusRow = -1;
    /** Bumped on every reload: callbacks of an older load are ignored. */
    private int generation;

    private final Runnable rotate = new Runnable() {
        public void run() {
            if (!visible) {
                return;
            }
            handler.postDelayed(this, ROTATE_MS);
            if (featured.size() < 2 || focusHoldsHero()) {
                return;
            }
            heroIndex = (heroIndex + 1) % featured.size();
            bindHero(featured.get(heroIndex));
        }
    };

    public HomePage(HomeActivity home) {
        super(home);
        body = new FrameLayout(home);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));

        scroll = new ScrollView(home);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFocusable(false);
        body.addView(scroll, new FrameLayout.LayoutParams(MATCH, MATCH));

        column = Ui.column(home);
        scroll.addView(column, new FrameLayout.LayoutParams(MATCH, WRAP));

        // ---- hero: picture with the black fades, then the text block
        hero = new FrameLayout(home);
        hero.setClipChildren(false);
        column.addView(hero, Ui.lp(MATCH, Ui.px(HERO_HEIGHT)));

        heroImage = new ImageView(home);
        heroImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroImage.setBackgroundColor(Color.BLACK);
        hero.addView(heroImage, new FrameLayout.LayoutParams(MATCH, Ui.px(HERO_IMAGE_HEIGHT)));

        View heroLeft = new View(home);
        heroLeft.setBackground(Backdrop.fadeLeft(270, 255));
        hero.addView(heroLeft, new FrameLayout.LayoutParams(Ui.px(270), Ui.px(HERO_IMAGE_HEIGHT)));

        View heroBottom = new View(home);
        heroBottom.setBackground(Backdrop.fadeBottom(255));
        FrameLayout.LayoutParams bottomParams = new FrameLayout.LayoutParams(MATCH, Ui.px(96));
        bottomParams.topMargin = Ui.px(HERO_IMAGE_HEIGHT - 96);
        hero.addView(heroBottom, bottomParams);

        LinearLayout heroText = Ui.column(home);
        FrameLayout.LayoutParams textParams = new FrameLayout.LayoutParams(MATCH, WRAP);
        textParams.leftMargin = Ui.px(CONTENT_LEFT);
        textParams.rightMargin = Ui.px(60);
        textParams.topMargin = Ui.px(49);
        hero.addView(heroText, textParams);

        pills = Ui.row(home);
        LinearLayout.LayoutParams pillsParams = Ui.lp(WRAP, Ui.px(9));
        pillsParams.bottomMargin = Ui.px(6);
        heroText.addView(pills, pillsParams);

        titleView = Ui.label(home, "", TITLE_MAX_SIZE, Ui.TEXT, false);
        titleView.setSingleLine(true);
        LinearLayout.LayoutParams titleParams = Ui.lp(WRAP, Ui.px(29));
        titleParams.bottomMargin = Ui.px(5);
        heroText.addView(titleView, titleParams);

        metaRow = Ui.row(home);
        starIcon = new ImageView(home);
        starIcon.setImageDrawable(new IconDrawable(IconDrawable.STAR, Ui.TEXT, 0));
        starIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        metaRow.addView(starIcon, Ui.lp(Ui.px(6.5f), Ui.px(6.5f)));
        metaText = Ui.label(home, "", 7.4f, Ui.TEXT_DIM, false);
        LinearLayout.LayoutParams metaTextParams = Ui.lp(WRAP, WRAP);
        metaTextParams.leftMargin = Ui.px(4);
        metaRow.addView(metaText, metaTextParams);
        LinearLayout.LayoutParams metaParams = Ui.lp(WRAP, Ui.px(9));
        metaParams.bottomMargin = Ui.px(10);
        heroText.addView(metaRow, metaParams);

        LinearLayout buttons = Ui.row(home);
        View.OnFocusChangeListener heroFocus = new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    focusKey = "hero";
                    focusRow = -1;
                }
            }
        };
        playButton = Ui.pill(home, "Assistir", IconDrawable.PLAY, true, 9,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        playCurrent();
                    }
                }, heroFocus);
        LinearLayout.LayoutParams playParams = Ui.pillParams(WRAP, 18);
        playParams.rightMargin = Ui.px(6);
        buttons.addView(playButton, playParams);
        infoButton = Ui.pill(home, "Mais informações", IconDrawable.INFO, false, 9,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        openDetails(current);
                    }
                }, heroFocus);
        buttons.addView(infoButton, Ui.pillParams(WRAP, 18));
        heroText.addView(buttons, Ui.lp(WRAP, Ui.px(18)));

        dots = Ui.row(home);
        dots.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams dotsParams = new FrameLayout.LayoutParams(WRAP, Ui.px(5));
        dotsParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        dotsParams.topMargin = Ui.px(148);
        hero.addView(dots, dotsParams);

        // ---- sections
        rowsBox = Ui.column(home);
        column.addView(rowsBox, Ui.lp(MATCH, WRAP));

        // ---- top bar over the hero
        View topFade = new View(home);
        topFade.setBackground(Backdrop.fadeTop(190));
        FrameLayout.LayoutParams fadeParams = new FrameLayout.LayoutParams(MATCH, Ui.px(46));
        fadeParams.gravity = Gravity.TOP;
        body.addView(topFade, fadeParams);

        topBar = new TopBar(home, this);
        topBar.setActive(TopBar.SECTION_HOME);
        FrameLayout.LayoutParams barParams = new FrameLayout.LayoutParams(MATCH, Ui.px(TopBar.HEIGHT));
        barParams.gravity = Gravity.TOP;
        body.addView(topBar, barParams);

        // ---- loading / error
        progress = Ui.spinner(home);
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(Ui.px(30), Ui.px(30));
        progressParams.gravity = Gravity.CENTER;
        body.addView(progress, progressParams);

        errorBox = Ui.column(home);
        errorBox.setGravity(Gravity.CENTER);
        errorBox.setVisibility(View.GONE);
        errorText = Ui.label(home, "", 10, Ui.TEXT_DIM, false);
        errorText.setGravity(Gravity.CENTER);
        Ui.ellipsize(errorText, 3);
        errorBox.addView(errorText, Ui.lp(MATCH, WRAP));
        FrameLayout retry = Ui.button(home, "TENTAR NOVAMENTE", true, new View.OnClickListener() {
            public void onClick(View v) {
                load();
            }
        });
        LinearLayout.LayoutParams retryParams = Ui.lp(WRAP, Ui.px(26));
        retryParams.topMargin = Ui.px(10);
        retryParams.gravity = Gravity.CENTER_HORIZONTAL;
        errorBox.addView(retry, retryParams);
        FrameLayout.LayoutParams errorParams = new FrameLayout.LayoutParams(Ui.px(320), WRAP);
        errorParams.gravity = Gravity.CENTER;
        body.addView(errorBox, errorParams);
    }

    protected FrameLayout body() {
        return body;
    }

    // ------------------------------------------------------------------ lifecycle

    public void onShow() {
        visible = true;
        bindProfile();
        if (!loaded && !loading) {
            load();
        }
        handler.removeCallbacks(rotate);
        handler.postDelayed(rotate, ROTATE_MS);
        if (loaded) {
            refresh();
            restoreFocus();
        }
    }

    public void onHide() {
        visible = false;
        handler.removeCallbacks(rotate);
    }

    public void onProfileChanged() {
        generation++;
        loaded = false;
        loading = false;
        movies.clear();
        series.clear();
        live.clear();
        vodCategories.clear();
        seriesCategories.clear();
        liveCategories.clear();
        featured.clear();
        trending = new ArrayList<PosterItem>();
        recent = new ArrayList<PosterItem>();
        topMovies = new ArrayList<PosterItem>();
        topSeries = new ArrayList<PosterItem>();
        topChannels = new ArrayList<PosterItem>();
        watchKeys = new ArrayList<String>();
        current = null;
        watchList = null;
        bindProfile();
    }

    private void bindProfile() {
        Profile p = Repository.get(home).profile();
        String id = p == null ? "" : p.id;
        // always re-read: the player or another page may have changed the Watch List
        watchList = new WatchList(home, id);
        if (!id.equals(profileId)) {
            profileId = id;
            loaded = false;
        }
    }

    private void focusDefault() {
        focusKey = "hero";
        focusRow = -1;
        playButton.post(new Runnable() {
            public void run() {
                if (playButton.getVisibility() == View.VISIBLE && !playButton.isFocused()) {
                    playButton.requestFocus();
                }
            }
        });
    }

    /** Puts the focus back where it was before the sections were rebuilt. */
    private void restoreFocus() {
        final String key = focusKey;
        final int row = focusRow;
        if (key == null || "hero".equals(key)) {
            focusDefault();
            return;
        }
        body.post(new Runnable() {
            public void run() {
                for (Map.Entry<View, Tile> entry : tiles.entrySet()) {
                    if (keyOf(entry.getValue().item).equals(key)) {
                        entry.getKey().requestFocus();
                        return;
                    }
                }
                for (Map.Entry<View, Tile> entry : tiles.entrySet()) {
                    if (entry.getValue().row == row) {
                        entry.getKey().requestFocus();
                        return;
                    }
                }
                focusDefault();
            }
        });
    }

    // ------------------------------------------------------------------ top bar

    public void onSection(int section) {
        home.navigate(section);
    }

    public void onSearch() {
        home.openSearch();
    }

    public void onNotifications() {
        home.showNotifications();
    }

    public void onProfile() {
        home.openSettings();
    }

    // ------------------------------------------------------------------ data

    private void load() {
        loading = true;
        error = null;
        failures = 0;
        progress.setVisibility(View.VISIBLE);
        errorBox.setVisibility(View.GONE);
        scroll.setVisibility(View.INVISIBLE);
        final Repository repo = Repository.get(home);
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
                failures++;
                error = message;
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
                failures++;
                error = message;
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
                failures++;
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
                failures++;
                error = message;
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
                failures++;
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
                failures++;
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
        if (failures >= 6) {
            // nothing could be loaded: offer to try again
            progress.setVisibility(View.GONE);
            errorText.setText(error);
            errorBox.setVisibility(View.VISIBLE);
            return;
        }
        index();
        if (failures > 0) {
            toast(error);
        }
        final int gen = generation;
        final List<String> keys = new WatchList(home, profileId).keys();
        // snapshots: the lists may be replaced while the ranking is computed off the main thread
        final List<Stream> movies = new ArrayList<Stream>(this.movies);
        final List<Series> series = new ArrayList<Series>(this.series);
        final List<Stream> live = new ArrayList<Stream>(this.live);
        final Set<String> hidden = new HashSet<String>(this.hidden);
        new Thread(new Runnable() {
            public void run() {
                final List<PosterItem> movieItems = new ArrayList<PosterItem>(movies.size());
                for (Stream s : movies) {
                    if (!hidden.contains("m:" + s.categoryId)) {
                        movieItems.add(Items.movie(s, null));
                    }
                }
                final List<PosterItem> seriesItems = new ArrayList<PosterItem>(series.size());
                for (Series s : series) {
                    if (!hidden.contains("s:" + s.categoryId)) {
                        seriesItems.add(Items.series(s, null));
                    }
                }
                final List<PosterItem> all = new ArrayList<PosterItem>(movieItems.size()
                        + seriesItems.size());
                all.addAll(movieItems);
                all.addAll(seriesItems);

                final List<PosterItem> a = top(all, byRating, ROW_LIMIT);
                final List<PosterItem> b = top(all, byAdded, ROW_LIMIT);
                final List<PosterItem> c = top(movieItems, byRating, ROW_LIMIT);
                final List<PosterItem> d = top(seriesItems, byRating, ROW_LIMIT);
                final List<PosterItem> e = new ArrayList<PosterItem>();
                for (Stream s : live) {
                    if (e.size() >= ROW_LIMIT) {
                        break;
                    }
                    if (!hidden.contains("l:" + s.categoryId)) {
                        e.add(Items.channel(s, null));
                    }
                }
                final List<PosterItem> picks = new ArrayList<PosterItem>();
                List<PosterItem> pool = b.isEmpty() ? a : b;
                for (PosterItem item : pool) {
                    if (item.image.length() > 0 && picks.size() < FEATURED) {
                        picks.add(item);
                    }
                }
                handler.post(new Runnable() {
                    public void run() {
                        if (gen == generation) {
                            apply(a, b, c, d, e, picks, keys);
                        }
                    }
                });
            }
        }, "primeon-home").start();
    }

    private void index() {
        categoryNames.clear();
        hidden.clear();
        liveById.clear();
        movieById.clear();
        seriesById.clear();
        historyByKey.clear();
        boolean hideAdult = Settings.hideAdult(home);
        for (Category c : liveCategories) {
            categoryNames.put("l:" + c.id, c.name);
            if (hideAdult && c.locked) {
                hidden.add("l:" + c.id);
            }
        }
        for (Category c : vodCategories) {
            categoryNames.put("m:" + c.id, c.name);
            if (hideAdult && c.locked) {
                hidden.add("m:" + c.id);
            }
        }
        for (Category c : seriesCategories) {
            categoryNames.put("s:" + c.id, c.name);
            if (hideAdult && c.locked) {
                hidden.add("s:" + c.id);
            }
        }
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
        for (History.Entry e : History.load(home, profileId)) {
            if ("l".equals(e.type)) {
                continue;
            }
            historyByKey.put(e.type + ":" + e.id, e);
            if ("e".equals(e.type) && e.parentId != 0
                    && !historyByKey.containsKey("s:" + e.parentId)) {
                historyByKey.put("s:" + e.parentId, e);
            }
        }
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

    private static double ratingOf(PosterItem item) {
        try {
            return Double.parseDouble(item.rating);
        } catch (Exception e) {
            return 0d;
        }
    }

    private static String foldedOf(PosterItem item) {
        if (item.ref instanceof Stream) {
            return ((Stream) item.ref).folded;
        }
        if (item.ref instanceof Series) {
            return ((Series) item.ref).folded;
        }
        return item.title;
    }

    private static final Comparator<PosterItem> byAdded = new Comparator<PosterItem>() {
        public int compare(PosterItem a, PosterItem b) {
            long x = addedOf(a);
            long y = addedOf(b);
            return x < y ? 1 : (x > y ? -1 : 0);
        }
    };

    private static final Comparator<PosterItem> byRating = new Comparator<PosterItem>() {
        public int compare(PosterItem a, PosterItem b) {
            double x = ratingOf(a);
            double y = ratingOf(b);
            if (x != y) {
                return x < y ? 1 : -1;
            }
            return foldedOf(a).compareTo(foldedOf(b));
        }
    };

    /** The {@code limit} best items according to {@code cmp} (bounded insertion sort). */
    private static List<PosterItem> top(List<PosterItem> all, Comparator<PosterItem> cmp, int limit) {
        List<PosterItem> out = new ArrayList<PosterItem>(limit);
        for (PosterItem item : all) {
            int i = 0;
            while (i < out.size() && cmp.compare(out.get(i), item) <= 0) {
                i++;
            }
            if (i < limit) {
                out.add(i, item);
                if (out.size() > limit) {
                    out.remove(limit);
                }
            }
        }
        return out;
    }

    private void apply(List<PosterItem> a, List<PosterItem> b, List<PosterItem> c,
                       List<PosterItem> d, List<PosterItem> e, List<PosterItem> picks,
                       List<String> keys) {
        loaded = true;
        progress.setVisibility(View.GONE);
        errorBox.setVisibility(View.GONE);
        scroll.setVisibility(View.VISIBLE);
        trending = a;
        recent = b;
        topMovies = c;
        topSeries = d;
        topChannels = e;
        watchKeys = keys;
        featured.clear();
        featured.addAll(picks);
        heroIndex = 0;
        current = null;
        refresh();
        focusDefault();
    }

    // ------------------------------------------------------------------ rows

    /** Re-binds the sections (the Watch List and the history may have changed). */
    private void refresh() {
        watchKeys = watchList.keys();
        sync(trending);
        sync(recent);
        sync(topMovies);
        sync(topSeries);
        sync(topChannels);
        List<PosterItem> watchItems = watchItems();
        sync(watchItems);
        List<PosterItem> historyItems = historyItems();

        rows.clear();
        rowsBox.removeAllViews();
        tiles.clear();
        addRow("Em alta", TopBar.SECTION_NEW, STYLE_POSTER, trending);
        addRow("Histórico", TopBar.SECTION_NEW, STYLE_HISTORY, historyItems);
        addRow("Adicionados recentemente", TopBar.SECTION_NEW, STYLE_POSTER, recent);
        if (!watchItems.isEmpty()) {
            addRow("Sua Watch List", TopBar.SECTION_WATCHLIST, STYLE_POSTER, watchItems);
        }
        addRow("Filmes em destaque", TopBar.SECTION_MOVIES, STYLE_POSTER, topMovies);
        addRow("Séries em destaque", TopBar.SECTION_SERIES, STYLE_POSTER, topSeries);
        addRow("Canais ao vivo", TopBar.SECTION_TV, STYLE_CHANNEL, topChannels);
        for (Row row : rows) {
            buildRow(row);
            rowsBox.addView(row.box, Ui.lp(MATCH, WRAP));
        }

        if (!featured.isEmpty()) {
            if (current == null) {
                current = featured.get(Math.min(heroIndex, featured.size() - 1));
            }
            bindHero(current);
        } else if (!trending.isEmpty()) {
            current = trending.get(0);
            bindHero(current);
        } else if (!topChannels.isEmpty()) {
            current = topChannels.get(0);
            bindHero(current);
        }
    }

    /** Updates the Watch List marks and the progress bars of already built items. */
    private void sync(List<PosterItem> items) {
        for (PosterItem item : items) {
            String type = Items.typeOf(item);
            int id = Items.idOf(item);
            if (type != null && id != 0) {
                item.favorite = watchList.has(type, id);
            }
            if (item.kind == PosterItem.KIND_MOVIE) {
                item.progress = Items.progressOf(historyByKey.get("m:" + id));
            } else if (item.kind == PosterItem.KIND_SERIES) {
                item.progress = Items.progressOf(historyByKey.get("s:" + id));
            }
        }
    }

    private List<PosterItem> watchItems() {
        List<PosterItem> out = new ArrayList<PosterItem>();
        for (String key : watchKeys) {
            if (out.size() >= ROW_LIMIT) {
                break;
            }
            int colon = key.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            int id;
            try {
                id = Integer.parseInt(key.substring(colon + 1));
            } catch (NumberFormatException e) {
                continue;
            }
            String type = key.substring(0, colon);
            if (WatchList.TYPE_MOVIE.equals(type)) {
                Stream s = movieById.get(id);
                if (s != null && !hidden.contains("m:" + s.categoryId)) {
                    out.add(Items.movie(s, watchList));
                }
            } else if (WatchList.TYPE_SERIES.equals(type)) {
                Series s = seriesById.get(id);
                if (s != null && !hidden.contains("s:" + s.categoryId)) {
                    out.add(Items.series(s, watchList));
                }
            } else if (WatchList.TYPE_LIVE.equals(type)) {
                Stream s = liveById.get(id);
                if (s != null && !hidden.contains("l:" + s.categoryId)) {
                    out.add(Items.channel(s, watchList));
                }
            }
        }
        return out;
    }

    private List<PosterItem> historyItems() {
        List<PosterItem> out = new ArrayList<PosterItem>();
        for (History.Entry e : History.load(home, profileId)) {
            if (out.size() >= ROW_LIMIT) {
                break;
            }
            PosterItem item;
            if ("m".equals(e.type)) {
                Stream s = movieById.get(e.id);
                if (s == null || hidden.contains("m:" + s.categoryId)) {
                    continue;
                }
                item = Items.movie(s, watchList);
                item.progress = e.progress();
            } else if ("e".equals(e.type)) {
                Series s = seriesById.get(e.parentId);
                if (s == null || hidden.contains("s:" + s.categoryId)) {
                    continue;
                }
                Episode episode = new Episode();
                episode.id = e.id;
                episode.title = e.title;
                episode.cover = e.image;
                item = Items.episode(episode, s);
                item.progress = e.progress();
                item.ref = e;
            } else if ("l".equals(e.type)) {
                Stream s = liveById.get(e.id);
                if (s == null || hidden.contains("l:" + s.categoryId)) {
                    continue;
                }
                item = Items.channel(s, watchList);
            } else {
                continue;
            }
            out.add(item);
        }
        return out;
    }

    private void addRow(String title, int section, int style, List<PosterItem> items) {
        Row row = new Row(title, section, style);
        row.items.addAll(items);
        rows.add(row);
    }

    private void buildRow(final Row row) {
        row.box = Ui.column(home);

        LinearLayout header = Ui.row(home);
        TextView title = Ui.label(home, row.title, 10.5f, Ui.TEXT, false);
        header.addView(title, Ui.lp(WRAP, WRAP));
        header.addView(new View(home), Ui.lp(0, 1, 1f));

        LinearLayout more = Ui.row(home);
        more.setPadding(Ui.px(5), Ui.px(3), Ui.px(5), Ui.px(3));
        more.setBackground(Ui.navBackground());
        more.setFocusable(true);
        more.setFocusableInTouchMode(false);
        more.setClickable(true);
        Ui.hover(more);
        more.addView(Ui.label(home, "Ver tudo", 6.8f, Ui.TEXT_DIM, false), Ui.lp(WRAP, WRAP));
        ImageView chevron = new ImageView(home);
        chevron.setImageDrawable(new IconDrawable(IconDrawable.CHEVRON_RIGHT, Ui.TEXT_DIM,
                Ui.px(1.2f)));
        chevron.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams chevronParams = Ui.lp(Ui.px(7), Ui.px(7));
        chevronParams.leftMargin = Ui.px(2);
        more.addView(chevron, chevronParams);
        more.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                home.navigate(row.section);
            }
        });
        LinearLayout.LayoutParams moreParams = Ui.lp(WRAP, WRAP);
        moreParams.rightMargin = Ui.px(12);
        header.addView(more, moreParams);

        LinearLayout.LayoutParams headerParams = Ui.lp(MATCH, WRAP);
        headerParams.topMargin = Ui.px(row == rows.get(0) ? 0 : 12);
        headerParams.bottomMargin = Ui.px(6);
        headerParams.leftMargin = Ui.px(CONTENT_LEFT);
        row.box.addView(header, headerParams);

        if (row.items.isEmpty()) {
            TextView hint = Ui.label(home, "Nada por aqui ainda.", 8f, Ui.TEXT_FAINT, false);
            LinearLayout.LayoutParams hintParams = Ui.lp(MATCH, Ui.px(22));
            hintParams.leftMargin = Ui.px(CONTENT_LEFT);
            row.box.addView(hint, hintParams);
            return;
        }

        HorizontalScrollView stripScroll = new HorizontalScrollView(home);
        stripScroll.setHorizontalScrollBarEnabled(false);
        stripScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        stripScroll.setFocusable(false);
        row.strip = Ui.row(home);
        row.strip.setGravity(Gravity.TOP);
        stripScroll.addView(row.strip, new FrameLayout.LayoutParams(WRAP, MATCH));
        LinearLayout.LayoutParams stripParams = Ui.lp(MATCH,
                Ui.px(row.style == STYLE_CHANNEL ? CHANNEL_H : TILE_H + 14f));
        stripParams.leftMargin = Ui.px(CONTENT_LEFT);
        row.box.addView(stripScroll, stripParams);

        for (PosterItem item : row.items) {
            addTile(row, item);
        }
    }

    private void addTile(final Row row, final PosterItem item) {
        final boolean first = !rows.isEmpty() && row == rows.get(0);
        View.OnClickListener click = new View.OnClickListener() {
            public void onClick(View v) {
                open(item);
            }
        };
        View.OnLongClickListener longClick = new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                toggleWatchList(item, rows.indexOf(row));
                return true;
            }
        };
        View.OnFocusChangeListener focus = new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                if (!hasFocus) {
                    return;
                }
                focusKey = keyOf(item);
                focusRow = rows.indexOf(row);
                if (first && !item.equals(current)) {
                    bindHero(item);
                }
            }
        };

        if (row.style == STYLE_CHANNEL || item.kind == PosterItem.KIND_CHANNEL) {
            // a channel logo is wide: it gets the landscape card even inside a poster row
            Cards.Card card = Cards.channelTile(home, Ui.px(TILE_W), Ui.px(CHANNEL_H));
            Cards.bind(card, item, Ui.px(TILE_W));
            Cards.clickable(card, click, longClick, focus);
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) card.root.getLayoutParams();
            params.rightMargin = Ui.px(12);
            row.strip.addView(card.root);
            tiles.put(card.root, new Tile(item, card, rows.indexOf(row)));
            return;
        }

        Cards.Card card = Cards.tile(home, Ui.px(TILE_W), Ui.px(TILE_H));
        Cards.bind(card, item, Ui.px(TILE_W));
        Cards.clickable(card, click, longClick, focus);
        LinearLayout box = Ui.column(home);
        box.addView(card.root, Ui.lp(Ui.px(TILE_W), Ui.px(TILE_H)));
        TextView caption = Ui.label(home, item.title, 6.4f, Ui.TEXT_DIM, false);
        Ui.ellipsize(caption, 1);
        LinearLayout.LayoutParams captionParams = Ui.lp(Ui.px(TILE_W), Ui.px(9));
        captionParams.topMargin = Ui.px(3);
        box.addView(caption, captionParams);
        LinearLayout.LayoutParams boxParams = Ui.lp(WRAP, WRAP);
        boxParams.rightMargin = Ui.px(12);
        row.strip.addView(box, boxParams);
        tiles.put(card.root, new Tile(item, card, rows.indexOf(row)));
    }

    // ------------------------------------------------------------------ hero

    /** True while the focus is on the hero buttons or on the first section (no rotation). */
    private boolean focusHoldsHero() {
        View focus = home.getCurrentFocus();
        if (focus == null) {
            return false;
        }
        if (isInside(focus, playButton) || isInside(focus, infoButton)) {
            return true;
        }
        return !rows.isEmpty() && rows.get(0).strip != null && isInside(focus, rows.get(0).strip);
    }

    private static boolean isInside(View view, ViewGroup parent) {
        View current = view;
        while (current != null) {
            if (current == parent) {
                return true;
            }
            current = current.getParent() instanceof View ? (View) current.getParent() : null;
        }
        return false;
    }

    private void bindHero(PosterItem item) {
        current = item;
        if (item == null) {
            return;
        }
        Ui.fitText(titleView, item.title, Ui.px(TITLE_MAX_WIDTH), TITLE_MAX_SIZE, TITLE_MIN_SIZE);

        // genre pills: the first one is solid white, the others are translucent
        pills.removeAllViews();
        List<String> names = new ArrayList<String>();
        String category = categoryNames.get(item.categoryId);
        if (item.kind == PosterItem.KIND_CHANNEL) {
            names.add("AO VIVO");
        }
        if (category != null && category.length() > 0) {
            names.add(category);
        }
        if (item.kind == PosterItem.KIND_EPISODE) {
            names.add("EPISÓDIO");
        }
        if (names.isEmpty()) {
            names.add(Items.tagOf(item));
        }
        for (int i = 0; i < names.size() && i < 3; i++) {
            TextView pill = Ui.label(home, names.get(i), 5.6f, i == 0 ? Ui.TEXT_INVERSE : Ui.TEXT,
                    true);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(Ui.px(4), 0, Ui.px(4), 0);
            pill.setBackground(i == 0 ? Ui.shape(Ui.ACCENT, 4.5f, 0, 0)
                    : Ui.shape(0x73000000, 4.5f, 0xFF6E6E6E, 0.5f));
            LinearLayout.LayoutParams params = Ui.lp(WRAP, Ui.px(9));
            params.rightMargin = Ui.px(3);
            pills.addView(pill, params);
        }
        pills.setVisibility(View.VISIBLE);

        // meta line: rating, year, type
        StringBuilder meta = new StringBuilder();
        boolean rated = item.rating != null && item.rating.length() > 0;
        starIcon.setVisibility(rated ? View.VISIBLE : View.GONE);
        if (rated) {
            meta.append(item.rating).append("/10");
        }
        if (item.year != null && item.year.length() > 0) {
            if (meta.length() > 0) {
                meta.append("  ·  ");
            }
            meta.append(item.year);
        }
        String kind = item.kind == PosterItem.KIND_SERIES ? "Série"
                : (item.kind == PosterItem.KIND_CHANNEL ? "Canal"
                : (item.kind == PosterItem.KIND_EPISODE ? "Episódio" : "Filme"));
        if (meta.length() > 0) {
            meta.append("  ·  ");
        }
        meta.append(kind);
        metaText.setText(meta.toString());

        ImageLoader.loadBackdrop(heroImage, item.image);
        updateDots();
    }

    private void updateDots() {
        dots.removeAllViews();
        if (featured.size() < 2) {
            return;
        }
        int active = featured.indexOf(current);
        for (int i = 0; i < featured.size(); i++) {
            final int index = i;
            View dot = new View(home);
            boolean on = i == active;
            dot.setBackground(on ? Ui.shape(Ui.TEXT, 1.5f, 0, 0)
                    : Ui.shape(0x66FFFFFF, 1.5f, 0, 0));
            dot.setClickable(true);
            dot.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    heroIndex = index;
                    bindHero(featured.get(index));
                }
            });
            LinearLayout.LayoutParams params = Ui.lp(Ui.px(on ? 11 : 3), Ui.px(3));
            params.leftMargin = Ui.px(2);
            params.rightMargin = Ui.px(2);
            params.gravity = Gravity.CENTER_VERTICAL;
            dots.addView(dot, params);
        }
    }

    // ------------------------------------------------------------------ actions

    private void playCurrent() {
        if (current == null) {
            return;
        }
        if (current.kind == PosterItem.KIND_SERIES) {
            home.playSeries((Series) current.ref);
        } else if (current.kind == PosterItem.KIND_CHANNEL) {
            home.openLive((Stream) current.ref, "");
        } else if (current.kind == PosterItem.KIND_EPISODE) {
            home.playEntry((History.Entry) current.ref);
        } else {
            home.playMovie((Stream) current.ref);
        }
    }

    private void openDetails(PosterItem item) {
        if (item == null) {
            return;
        }
        if (item.kind == PosterItem.KIND_SERIES) {
            home.openSeries((Series) item.ref);
        } else if (item.kind == PosterItem.KIND_CHANNEL) {
            home.openLive((Stream) item.ref, "");
        } else if (item.kind == PosterItem.KIND_MOVIE) {
            home.openMovie((Stream) item.ref);
        } else {
            home.playEntry((History.Entry) item.ref);
        }
    }

    private void open(PosterItem item) {
        if (item.kind == PosterItem.KIND_SERIES) {
            home.openSeries((Series) item.ref);
        } else if (item.kind == PosterItem.KIND_CHANNEL) {
            home.openLive((Stream) item.ref, "");
        } else if (item.kind == PosterItem.KIND_EPISODE) {
            home.playEntry((History.Entry) item.ref);
        } else {
            home.openMovie((Stream) item.ref);
        }
    }

    /** Key that identifies an item across a rebuild of the sections. */
    private static String keyOf(PosterItem item) {
        String type = Items.typeOf(item);
        int id = Items.idOf(item);
        if (type != null && id != 0) {
            return type + ":" + id;
        }
        return item.kind + ":" + item.title;
    }

    private void toggleWatchList(PosterItem item, int rowIndex) {
        if (item == null || watchList == null || item.kind == PosterItem.KIND_EPISODE) {
            return;
        }
        boolean added = Items.toggleWatchList(item, watchList);
        toast(added ? "Adicionado à Watch List" : "Removido da Watch List");
        if (!loaded) {
            return;
        }
        // the "Sua Watch List" section and the marks follow the change right away
        String key = keyOf(item);
        focusKey = key;
        focusRow = rowIndex;
        refresh();
        refocus(key, rowIndex);
    }

    /** Puts the focus back on the card of {@code key} (or on the same row) after a rebuild. */
    private void refocus(final String key, final int rowIndex) {
        body.post(new Runnable() {
            public void run() {
                for (Map.Entry<View, Tile> entry : tiles.entrySet()) {
                    Tile tile = entry.getValue();
                    if (keyOf(tile.item).equals(key)) {
                        entry.getKey().requestFocus();
                        return;
                    }
                }
                for (Map.Entry<View, Tile> entry : tiles.entrySet()) {
                    if (entry.getValue().row == rowIndex) {
                        entry.getKey().requestFocus();
                        return;
                    }
                }
                playButton.requestFocus();
            }
        });
    }
}
