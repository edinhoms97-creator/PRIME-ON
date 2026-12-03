package com.primeon.app.ui;

import android.graphics.Color;
import android.graphics.Paint;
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
import com.primeon.app.model.MovieInfo;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Series;
import com.primeon.app.model.SeriesInfo;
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
 * Home screen (reference image 1): the top bar over a full-bleed hero, the tag pill, the
 * serif title, the meta line, the synopsis, the "Assistir" / "Mais informações" buttons and
 * the indicators of the carousel, then the sections "Em alta", "Histórico" and the other
 * rows, each one with six posters per screen and "Ver tudo" on the right.
 * <p>
 * The indicators switch the featured item for real: the title, the tag, the meta line, the
 * synopsis and the picture all follow the selected item (the synopsis, the duration and the
 * landscape backdrop come from the server details of the item). "Assistir" and every card
 * open the item in the native player, in landscape; "Mais informações" opens the detail
 * screen of a movie or a series. Every row is fed by the
 * same data as the other screens, so what the user does elsewhere (watching, saving to the
 * Watch List) shows up here on the next visit.
 */
public class HomePage extends Page implements TopBar.Listener {

    private static final int ROW_LIMIT = 30;
    private static final int FEATURED = 8;
    private static final long ROTATE_MS = 10000L;

    /** Geometry of the reference image, in design units. */
    private static final float HERO_HEIGHT = 197f;
    private static final float HERO_IMAGE_HEIGHT = 206f;
    private static final float CONTENT_LEFT = 36.5f;
    private static final float CONTENT_RIGHT = 26.5f;
    /** Right margin of the row header: the "Ver tudo" link ends with the sixth card. */
    private static final float MORE_RIGHT = 29.6f;
    private static final float TILE_W = 83.4f;
    private static final float TILE_GAP = 13.9f;
    private static final float TITLE_BASELINE = 99.6f;
    private static final float TITLE_MAX_WIDTH = 540f;
    private static final float TITLE_MAX_SIZE = 28.5f;
    private static final float TITLE_MIN_SIZE = 14f;
    private static final float SYNOPSIS_WIDTH = 326f;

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

    /** Server details of a featured item (synopsis, duration, genre and backdrop). */
    private static final class HeroInfo {
        String plot = "";
        String duration = "";
        String genre = "";
        String age = "";
        String backdrop = "";
    }

    private final Handler handler = new Handler();
    private final FrameLayout body;
    private final ScrollView scroll;
    private final LinearLayout column;
    private final TopBar topBar;

    private final FrameLayout hero;
    private final ImageView heroImage;
    private final TextView tagView;
    private final TextView titleView;
    private final LinearLayout metaRow;
    private final TextView synopsis;
    private final FrameLayout playButton;
    private final FrameLayout infoButton;
    private final LinearLayout dots;
    private final LinearLayout rowsBox;

    private final ProgressBar progress;
    private final LinearLayout errorBox;
    private final TextView errorText;

    private final List<Row> rows = new ArrayList<Row>();
    private final Map<View, Tile> tiles = new HashMap<View, Tile>();
    private final List<FrameLayout> dotCells = new ArrayList<FrameLayout>();
    private final List<View> dotMarks = new ArrayList<View>();
    private final Map<String, HeroInfo> heroInfo = new HashMap<String, HeroInfo>();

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
        body.setBackgroundColor(Ui.BG_HOME);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));

        // near-black gradient with black fades behind the hero and the rows
        body.addView(Backdrop.view(home, Backdrop.KIND_HOME), new FrameLayout.LayoutParams(MATCH, MATCH));

        scroll = new ScrollView(home);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFocusable(false);
        body.addView(scroll, new FrameLayout.LayoutParams(MATCH, MATCH));

        column = Ui.column(home);
        scroll.addView(column, new FrameLayout.LayoutParams(MATCH, WRAP));

        // ---- hero: picture with the dark fades, then the text block over it
        hero = new FrameLayout(home);
        hero.setClipChildren(false);
        column.addView(hero, Ui.lp(MATCH, Ui.px(HERO_HEIGHT)));

        // the picture runs a little below the text block and fades into the first row
        heroImage = new ImageView(home);
        heroImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroImage.setBackgroundColor(Ui.BG_HOME);
        hero.addView(heroImage, new FrameLayout.LayoutParams(MATCH, Ui.px(HERO_IMAGE_HEIGHT)));

        View heroLeft = new View(home);
        heroLeft.setBackground(Backdrop.fadeLeft(330, Ui.BG_HOME, 246));
        hero.addView(heroLeft, new FrameLayout.LayoutParams(Ui.px(330), MATCH));

        View heroBottom = new View(home);
        heroBottom.setBackground(Backdrop.fadeBottom(Ui.BG_HOME, 255));
        FrameLayout.LayoutParams bottomParams = new FrameLayout.LayoutParams(MATCH, Ui.px(66));
        bottomParams.gravity = Gravity.BOTTOM;
        bottomParams.bottomMargin = Ui.px(HERO_HEIGHT - HERO_IMAGE_HEIGHT);
        hero.addView(heroBottom, bottomParams);

        View heroTop = new View(home);
        heroTop.setBackground(Backdrop.fadeTop(0xFF000000, 150));
        FrameLayout.LayoutParams heroTopParams = new FrameLayout.LayoutParams(MATCH, Ui.px(70));
        heroTopParams.gravity = Gravity.TOP;
        hero.addView(heroTop, heroTopParams);

        // tag pill
        tagView = Ui.caps(home, "", 6.3f, Ui.TEXT, true, 0.06f);
        tagView.setGravity(Gravity.CENTER);
        tagView.setSingleLine(true);
        tagView.setPadding(Ui.px(6), 0, Ui.px(6), 0);
        tagView.setBackground(Ui.shape(0x66000000, 5.9f, 0x59FFFFFF, 0.5f));
        FrameLayout.LayoutParams tagParams = new FrameLayout.LayoutParams(WRAP, Ui.px(11.7f));
        tagParams.gravity = Gravity.TOP | Gravity.START;
        tagParams.leftMargin = Ui.px(CONTENT_LEFT);
        tagParams.topMargin = Ui.px(58.1f);
        hero.addView(tagView, tagParams);

        // title: its baseline is pinned at TITLE_BASELINE whatever the size chosen by fitText
        titleView = Ui.serif(home, "", TITLE_MAX_SIZE, Ui.TEXT);
        titleView.setSingleLine(true);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams titleParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        titleParams.gravity = Gravity.TOP | Gravity.START;
        titleParams.leftMargin = Ui.px(CONTENT_LEFT);
        titleParams.topMargin = Ui.px(79f);
        hero.addView(titleView, titleParams);

        // meta line: year, rating box, duration, genre
        metaRow = Ui.row(home);
        FrameLayout.LayoutParams metaParams = new FrameLayout.LayoutParams(WRAP, Ui.px(9));
        metaParams.gravity = Gravity.TOP | Gravity.START;
        metaParams.leftMargin = Ui.px(CONTENT_LEFT);
        metaParams.topMargin = Ui.px(108.7f);
        hero.addView(metaRow, metaParams);

        // synopsis (two lines)
        synopsis = Ui.label(home, "", 7.8f, 0xFFD3D6DB, false);
        synopsis.setLineSpacing(0f, 1.12f);
        synopsis.setMaxWidth(Ui.px(SYNOPSIS_WIDTH));
        Ui.ellipsize(synopsis, 2);
        FrameLayout.LayoutParams synopsisParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        synopsisParams.gravity = Gravity.TOP | Gravity.START;
        synopsisParams.leftMargin = Ui.px(CONTENT_LEFT);
        synopsisParams.topMargin = Ui.px(125f);
        hero.addView(synopsis, synopsisParams);

        // buttons
        LinearLayout buttons = Ui.row(home);
        FrameLayout.LayoutParams buttonsParams = new FrameLayout.LayoutParams(WRAP, Ui.px(18.3f));
        buttonsParams.gravity = Gravity.TOP | Gravity.START;
        buttonsParams.leftMargin = Ui.px(CONTENT_LEFT);
        buttonsParams.topMargin = Ui.px(151.4f);
        hero.addView(buttons, buttonsParams);

        View.OnFocusChangeListener heroFocus = new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    focusKey = "hero";
                    focusRow = -1;
                }
            }
        };
        playButton = Ui.pill(home, "Assistir", IconDrawable.PLAY, true, 4,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        playCurrent();
                    }
                }, heroFocus);
        LinearLayout.LayoutParams playParams = Ui.pillParams(WRAP, 18.3f);
        playParams.rightMargin = Ui.px(4.6f);
        buttons.addView(playButton, playParams);
        infoButton = Ui.pill(home, "Mais informações", IconDrawable.INFO, false, 4,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        openDetails(current);
                    }
                }, heroFocus);
        buttons.addView(infoButton, Ui.pillParams(WRAP, 18.3f));

        // indicators: one focusable cell per featured item
        dots = Ui.row(home);
        dots.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout.LayoutParams dotsParams = new FrameLayout.LayoutParams(WRAP, Ui.px(6));
        dotsParams.gravity = Gravity.TOP | Gravity.START;
        dotsParams.leftMargin = Ui.px(CONTENT_LEFT);
        dotsParams.topMargin = Ui.px(177.3f);
        hero.addView(dots, dotsParams);

        // ---- sections
        rowsBox = Ui.column(home);
        column.addView(rowsBox, Ui.lp(MATCH, WRAP));

        // ---- top bar over the hero
        View topFade = new View(home);
        topFade.setBackground(Backdrop.fadeTop(0xFF000000, 190));
        FrameLayout.LayoutParams fadeParams = new FrameLayout.LayoutParams(MATCH, Ui.px(62));
        fadeParams.gravity = Gravity.TOP;
        body.addView(topFade, fadeParams);

        topBar = new TopBar(home, this, TopBar.STYLE_HOME);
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
        heroInfo.clear();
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
        addRow("Em alta", TopBar.SECTION_MOVIES, STYLE_POSTER, trending);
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
        } else if (!trending.isEmpty()) {
            current = trending.get(0);
        } else if (!topChannels.isEmpty()) {
            current = topChannels.get(0);
        }
        buildDots();
        if (current != null) {
            bindHero(current);
        } else {
            tagView.setVisibility(View.GONE);
            titleView.setText("");
            metaRow.removeAllViews();
            synopsis.setText("");
            playButton.setVisibility(View.GONE);
            infoButton.setVisibility(View.GONE);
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
        TextView title = Ui.medium(home, row.title, 10.5f, Ui.TEXT);
        header.addView(title, Ui.lp(WRAP, WRAP));
        header.addView(new View(home), Ui.lp(0, 1, 1f));

        LinearLayout more = Ui.row(home);
        more.setPadding(Ui.px(4), Ui.px(2), Ui.px(4), Ui.px(2));
        more.setBackground(Ui.navBackground());
        more.setFocusable(true);
        more.setFocusableInTouchMode(false);
        more.setClickable(true);
        Ui.hover(more);
        more.addView(Ui.label(home, "Ver tudo", 7.2f, 0xFFD3D6DB, false), Ui.lp(WRAP, WRAP));
        ImageView chevron = new ImageView(home);
        chevron.setImageDrawable(new IconDrawable(IconDrawable.CHEVRON_RIGHT, 0xFFD3D6DB,
                Ui.px(1f)));
        chevron.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams chevronParams = Ui.lp(Ui.px(5), Ui.px(5));
        chevronParams.leftMargin = Ui.px(2.5f);
        more.addView(chevron, chevronParams);
        more.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                home.navigate(row.section);
            }
        });
        header.addView(more, Ui.lp(WRAP, WRAP));

        LinearLayout.LayoutParams headerParams = Ui.lp(MATCH, Ui.px(10));
        headerParams.topMargin = Ui.px(row == rows.get(0) ? 2f : 11.3f);
        headerParams.leftMargin = Ui.px(CONTENT_LEFT);
        headerParams.rightMargin = Ui.px(MORE_RIGHT);
        row.box.addView(header, headerParams);

        if (row.items.isEmpty()) {
            TextView hint = Ui.label(home, "Nada por aqui ainda.", 8f, Ui.TEXT_FAINT, false);
            LinearLayout.LayoutParams hintParams = Ui.lp(MATCH, Ui.px(22));
            hintParams.leftMargin = Ui.px(CONTENT_LEFT);
            row.box.addView(hint, hintParams);
            return;
        }

        int cardWidth = Ui.px(TILE_W);
        int cardHeight = Cards.heightFor(Cards.STYLE_HOME, cardWidth);
        HorizontalScrollView stripScroll = new HorizontalScrollView(home);
        stripScroll.setHorizontalScrollBarEnabled(false);
        stripScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        stripScroll.setFocusable(false);
        stripScroll.setClipToPadding(false);
        stripScroll.setClipChildren(false);
        stripScroll.setPadding(Ui.px(CONTENT_LEFT), 0, Ui.px(CONTENT_RIGHT), 0);
        row.strip = Ui.row(home);
        row.strip.setGravity(Gravity.TOP);
        row.strip.setClipChildren(false);
        stripScroll.addView(row.strip, new FrameLayout.LayoutParams(WRAP, WRAP));
        LinearLayout.LayoutParams stripParams = Ui.lp(MATCH, cardHeight + Ui.px(3));
        stripParams.topMargin = Ui.px(4.5f);
        row.box.addView(stripScroll, stripParams);

        for (PosterItem item : row.items) {
            addTile(row, item, cardWidth);
        }
    }

    private void addTile(final Row row, final PosterItem item, int cardWidth) {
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
                if (hasFocus) {
                    focusKey = keyOf(item);
                    focusRow = rows.indexOf(row);
                }
            }
        };

        Cards.Card card = Cards.tile(home, Cards.STYLE_HOME, cardWidth);
        Cards.bind(card, item, cardWidth);
        Cards.clickable(card, click, longClick, focus);
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) card.root.getLayoutParams();
        params.rightMargin = Ui.px(TILE_GAP);
        row.strip.addView(card.root);
        tiles.put(card.root, new Tile(item, card, rows.indexOf(row)));
    }

    // ------------------------------------------------------------------ hero

    /** True while the focus is on the hero buttons or on the indicators (no rotation). */
    private boolean focusHoldsHero() {
        View focus = home.getCurrentFocus();
        if (focus == null) {
            return false;
        }
        return isInside(focus, playButton) || isInside(focus, infoButton) || isInside(focus, dots);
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

    /** Asks the server for the details of a featured item (once per item). */
    private void requestHeroInfo(final PosterItem item) {
        final String key = keyOf(item);
        if (heroInfo.containsKey(key)) {
            return;
        }
        final HeroInfo info = new HeroInfo();
        heroInfo.put(key, info);
        if (item.kind == PosterItem.KIND_MOVIE) {
            Repository.get(home).vodInfo(Items.idOf(item), new Call<MovieInfo>() {
                public void onResult(MovieInfo result) {
                    info.plot = result.plot;
                    info.duration = result.durationLabel();
                    info.genre = result.genre;
                    info.age = result.age;
                    info.backdrop = result.backdrop;
                    heroInfoReady(key);
                }

                public void onError(String message) {
                    // the list data (title, year, rating) is enough to show the hero
                }
            });
        } else if (item.kind == PosterItem.KIND_SERIES && item.ref instanceof Series) {
            info.plot = ((Series) item.ref).plot;
            Repository.get(home).seriesInfo(Items.idOf(item), new Call<SeriesInfo>() {
                public void onResult(SeriesInfo result) {
                    if (result.plot.length() > 0) {
                        info.plot = result.plot;
                    }
                    info.genre = result.genre;
                    info.age = result.age;
                    info.backdrop = result.backdrop;
                    heroInfoReady(key);
                }

                public void onError(String message) {
                    // the plot of the list is kept
                }
            });
        }
    }

    private void heroInfoReady(String key) {
        if (current != null && keyOf(current).equals(key)) {
            bindHero(current);
        }
    }

    private void bindHero(PosterItem item) {
        current = item;
        if (item == null) {
            return;
        }
        playButton.setVisibility(View.VISIBLE);
        infoButton.setVisibility(View.VISIBLE);
        requestHeroInfo(item);
        HeroInfo info = heroInfo.get(keyOf(item));
        if (info == null) {
            info = new HeroInfo();
        }

        // tag: the category of the item (or its type when the category is unknown)
        String category = categoryNames.get(item.categoryId);
        String tag = category != null && category.length() > 0 ? category
                : (item.kind == PosterItem.KIND_CHANNEL ? "CANAL AO VIVO" : Items.tagOf(item));
        tagView.setText(tag);
        tagView.setVisibility(View.VISIBLE);

        // title: serif capitals, shrunk to fit one line; the baseline stays at TITLE_BASELINE
        String name = item.title == null ? "" : item.title.toUpperCase(Ui.PT_BR);
        Ui.fitText(titleView, name, Ui.px(TITLE_MAX_WIDTH), TITLE_MAX_SIZE, TITLE_MIN_SIZE);
        Paint.FontMetrics metrics = titleView.getPaint().getFontMetrics();
        FrameLayout.LayoutParams titleParams = (FrameLayout.LayoutParams) titleView.getLayoutParams();
        titleParams.topMargin = Ui.px(TITLE_BASELINE) + Math.round(metrics.ascent);
        titleView.setLayoutParams(titleParams);

        // meta line: year, rating box, duration, genre
        metaRow.removeAllViews();
        boolean first = true;
        if (item.year != null && item.year.length() > 0) {
            addMetaText(item.year);
            first = false;
        }
        String box = info.age != null && info.age.length() > 0 ? info.age
                : (item.rating != null && item.rating.length() > 0 ? "★ " + item.rating : "");
        if (box.length() > 0) {
            if (!first) {
                addMetaDot();
            }
            addMetaBox(box);
            first = false;
        }
        if (info.duration != null && info.duration.length() > 0) {
            if (!first) {
                addMetaDot();
            }
            addMetaText(info.duration);
            first = false;
        }
        String genre = info.genre != null && info.genre.length() > 0 ? info.genre
                : (item.kind == PosterItem.KIND_SERIES ? "Série"
                : (item.kind == PosterItem.KIND_CHANNEL ? "Canal ao vivo" : "Filme"));
        if (!first) {
            addMetaDot();
        }
        addMetaText(genre);

        synopsis.setText(info.plot == null ? "" : info.plot);

        ImageLoader.loadHero(heroImage, info.backdrop, item.image);
        updateDots();
    }

    private void addMetaText(String text) {
        metaRow.addView(Ui.label(home, text, 8f, 0xFFE6E8EB, false), Ui.lp(WRAP, WRAP));
    }

    private void addMetaDot() {
        TextView dot = Ui.label(home, "•", 8f, 0x99FFFFFF, false);
        LinearLayout.LayoutParams params = Ui.lp(WRAP, WRAP);
        params.leftMargin = Ui.px(3);
        params.rightMargin = Ui.px(3);
        metaRow.addView(dot, params);
    }

    private void addMetaBox(String text) {
        TextView box = Ui.label(home, text, 6.4f, Ui.TEXT, false);
        box.setBackground(Ui.shape(0x00000000, 2, 0x99FFFFFF, 0.5f));
        box.setPadding(Ui.px(3), Ui.px(0.9f), Ui.px(3), Ui.px(0.9f));
        metaRow.addView(box, Ui.lp(WRAP, WRAP));
    }

    /** Builds one focusable cell per featured item (only when the list changes). */
    private void buildDots() {
        dots.removeAllViews();
        dotCells.clear();
        dotMarks.clear();
        if (featured.size() < 2) {
            return;
        }
        for (int i = 0; i < featured.size(); i++) {
            final int index = i;
            FrameLayout cell = new FrameLayout(home);
            cell.setFocusable(true);
            cell.setFocusableInTouchMode(false);
            cell.setClickable(true);
            cell.setBackground(Ui.navBackground());
            View mark = new View(home);
            FrameLayout.LayoutParams markParams = new FrameLayout.LayoutParams(Ui.px(2.1f),
                    Ui.px(2.1f));
            markParams.gravity = Gravity.CENTER;
            cell.addView(mark, markParams);
            cell.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) {
                        focusKey = "hero";
                        focusRow = -1;
                        selectHero(index);
                    }
                }
            });
            cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    selectHero(index);
                }
            });
            Ui.hover(cell);
            dots.addView(cell, Ui.lp(Ui.px(7.2f), Ui.px(6)));
            dotCells.add(cell);
            dotMarks.add(mark);
        }
    }

    private void selectHero(int index) {
        if (index < 0 || index >= featured.size()) {
            return;
        }
        if (current != featured.get(index)) {
            heroIndex = index;
            bindHero(featured.get(index));
        } else {
            heroIndex = index;
        }
    }

    /** The active item is a wide white pill, the others are small gray dots. */
    private void updateDots() {
        int active = featured.indexOf(current);
        for (int i = 0; i < dotMarks.size(); i++) {
            boolean on = i == active;
            View mark = dotMarks.get(i);
            mark.setBackground(on ? Ui.shape(Color.WHITE, 1.3f, 0, 0) : Ui.circle(0x66FFFFFF));
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) mark.getLayoutParams();
            params.width = Ui.px(on ? 11.2f : 2.1f);
            params.height = Ui.px(on ? 2.6f : 2.1f);
            mark.setLayoutParams(params);
            // the active item is a wide pill: its cell is wider than the dots
            LinearLayout.LayoutParams cellParams =
                    (LinearLayout.LayoutParams) dotCells.get(i).getLayoutParams();
            cellParams.width = Ui.px(on ? 12f : 7.2f);
            dotCells.get(i).setLayoutParams(cellParams);
        }
    }

    // ------------------------------------------------------------------ actions

    /** "Assistir" of the hero: the featured item plays straight away. */
    private void playCurrent() {
        if (current == null) {
            return;
        }
        if (current.kind == PosterItem.KIND_SERIES) {
            home.playSeries((Series) current.ref);
        } else if (current.kind == PosterItem.KIND_CHANNEL) {
            home.playChannel((Stream) current.ref, "");
        } else if (current.kind == PosterItem.KIND_EPISODE) {
            home.playEntry((History.Entry) current.ref);
        } else {
            home.playMovie((Stream) current.ref);
        }
    }

    /** "Mais informações" of the hero: movies and series have a detail screen. */
    private void openDetails(PosterItem item) {
        if (item == null) {
            return;
        }
        if (item.kind == PosterItem.KIND_SERIES) {
            home.openSeries((Series) item.ref);
        } else if (item.kind == PosterItem.KIND_CHANNEL) {
            // a channel has no detail screen: it plays
            home.playChannel((Stream) item.ref, "");
        } else if (item.kind == PosterItem.KIND_MOVIE) {
            home.openMovie((Stream) item.ref);
        } else {
            home.playEntry((History.Entry) item.ref);
        }
    }

    /** OK / click on a card of a row: the item plays straight away in the native player. */
    private void open(PosterItem item) {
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
