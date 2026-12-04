package com.primeon.app.ui;

import android.graphics.Color;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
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

    /** Geometry of the reference theme, in design units (1 unit = 2 CSS px). */
    private static final float HERO_HEIGHT = 259.2f;
    private static final float CONTENT_LEFT = Ui.PAGE_PAD;
    private static final float CONTENT_RIGHT = Ui.PAGE_PAD;
    /** The text block ends 110px above the bottom of the hero. */
    private static final float HERO_BOTTOM = 55f;
    private static final float HERO_MAX_WIDTH = 340f;
    private static final float TITLE_MAX_SIZE = 38.4f;
    private static final float TITLE_MIN_SIZE = 19f;
    /** Largest size of a title that needs two lines and still clears the top bar. */
    private static final float TITLE_TWO_LINES = 28.8f;
    /** Line box of Cinzel (ascent + descent) and the line-height of the reference (1). */
    private static final float CINZEL_NATURAL = 1.348f;
    private static final float CINZEL_LINE = 1f;
    /** Line box of Inter (1.21) and the line-height of the synopsis (1.5). */
    private static final float INTER_NATURAL = 1.21f;
    private static final float SYNOPSIS_LINE = 1.5f;
    private static final float SYNOPSIS_WIDTH = 280f;
    /** The indicators sit 84px above the bottom of the hero. */
    private static final float DOTS_BOTTOM = 42f;
    /** The rows start 62px above the bottom of the hero. */
    private static final float ROWS_OVERLAP = 31f;
    /** Six posters per screen; five 16:10 thumbnails. */
    private static final float TILE_W = 86.6f;
    private static final float TILE_WIDE = 115f;
    private static final float TILE_GAP = 8f;
    private static final float ROW_HEAD_TOP = 14f;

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
    private final TextView playLabel;
    private final FrameLayout infoButton;
    private final FrameLayout watchButton;
    private final ImageView watchIcon;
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
        body.setBackgroundColor(Ui.BG);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));

        scroll = new ScrollView(home);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFocusable(false);
        body.addView(scroll, new FrameLayout.LayoutParams(MATCH, MATCH));
        scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            public void onScrollChange(View v, int scrollX, int scrollY, int oldScrollX,
                                        int oldScrollY) {
                // the bar turns solid once the hero has scrolled away
                topBar.setSolid(scrollY > Ui.px(15));
            }
        });

        column = Ui.column(home);
        scroll.addView(column, new FrameLayout.LayoutParams(MATCH, WRAP));

        // ---- hero: full-bleed picture under the three dark fades of the reference
        hero = new FrameLayout(home);
        hero.setClipChildren(false);
        column.addView(hero, Ui.lp(MATCH, Ui.px(HERO_HEIGHT)));

        heroImage = new ImageView(home);
        heroImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroImage.setBackgroundColor(Color.BLACK);
        hero.addView(heroImage, new FrameLayout.LayoutParams(MATCH, MATCH));

        View heroLeft = new View(home);
        heroLeft.setBackground(Ui.overlay(new int[]{0xF50A0A0B, 0x990A0A0B, 0x000A0A0B},
                new float[]{0f, 0.38f, 0.72f}, true, false));
        hero.addView(heroLeft, new FrameLayout.LayoutParams(MATCH, MATCH));

        View heroBottom = new View(home);
        heroBottom.setBackground(Ui.overlay(new int[]{0xFF0A0A0B, 0x000A0A0B},
                new float[]{0f, 0.4f}, false, true));
        hero.addView(heroBottom, new FrameLayout.LayoutParams(MATCH, MATCH));

        View heroTop = new View(home);
        heroTop.setBackground(Ui.overlay(new int[]{0xBB000000, 0x00000000},
                new float[]{0f, 0.24f}, false, false));
        hero.addView(heroTop, new FrameLayout.LayoutParams(MATCH, MATCH));

        // text block: pill, title, meta line, synopsis and buttons, 55 units above the bottom
        LinearLayout heroBox = Ui.column(home);
        FrameLayout.LayoutParams boxParams = new FrameLayout.LayoutParams(Ui.px(HERO_MAX_WIDTH),
                WRAP, Gravity.BOTTOM | Gravity.START);
        boxParams.setMargins(Ui.px(CONTENT_LEFT), 0, 0, Ui.px(HERO_BOTTOM));
        hero.addView(heroBox, boxParams);

        tagView = Ui.caps(home, "", 6f, Ui.TEXT, true, 0.06f);
        tagView.setSingleLine(true);
        tagView.setPadding(Ui.px(6), Ui.px(2.5f), Ui.px(6), Ui.px(2.5f));
        tagView.setBackground(Ui.shape(0x26FFFFFF, 20, 0x30FFFFFF, 0.5f));
        heroBox.addView(tagView, Ui.lp(WRAP, WRAP));

        titleView = Ui.serif(home, "", TITLE_MAX_SIZE, Ui.TEXT);
        titleView.setLetterSpacing(0.02f);
        titleView.setMaxLines(2);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleView.setShadowLayer(Ui.px(15), 0, Ui.px(2), 0xAA000000);
        heroBox.addView(titleView, Ui.lp(MATCH, WRAP));

        metaRow = Ui.row(home);
        heroBox.addView(metaRow, Ui.lp(WRAP, WRAP));

        synopsis = Ui.text(home, "", 8f, 0xFFCFCFD3, Ui.inter(400));
        synopsis.setLineSpacing(0f, SYNOPSIS_LINE / INTER_NATURAL);
        synopsis.setMaxWidth(Ui.px(SYNOPSIS_WIDTH));
        Ui.ellipsize(synopsis, 3);
        LinearLayout.LayoutParams synopsisParams = Ui.lp(MATCH, WRAP);
        synopsisParams.topMargin = Ui.px(7);
        synopsisParams.bottomMargin = Ui.px(10);
        heroBox.addView(synopsis, synopsisParams);

        LinearLayout buttons = Ui.row(home);
        heroBox.addView(buttons, Ui.lp(MATCH, Ui.px(23)));

        View.OnFocusChangeListener heroFocus = new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    focusKey = "hero";
                    focusRow = -1;
                }
            }
        };
        playButton = Ui.action(home, "Assistir", IconDrawable.PLAY, true,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        playCurrent();
                    }
                }, heroFocus);
        playLabel = (TextView) ((LinearLayout) playButton.getChildAt(0)).getChildAt(1);
        LinearLayout.LayoutParams playParams = Ui.lp(WRAP, Ui.px(23));
        playParams.rightMargin = Ui.px(6);
        buttons.addView(playButton, playParams);
        infoButton = Ui.action(home, "Mais informações", IconDrawable.INFO, false,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        openDetails(current);
                    }
                }, heroFocus);
        LinearLayout.LayoutParams infoParams = Ui.lp(WRAP, Ui.px(23));
        infoParams.rightMargin = Ui.px(6);
        buttons.addView(infoButton, infoParams);
        watchButton = Ui.action(home, "", IconDrawable.PLUS, false,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        toggleCurrentWatchList();
                    }
                }, heroFocus);
        watchIcon = (ImageView) ((LinearLayout) watchButton.getChildAt(0)).getChildAt(0);
        buttons.addView(watchButton, Ui.lp(Ui.px(23), Ui.px(23)));

        // indicators: one focusable cell per featured item
        dots = Ui.row(home);
        dots.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout.LayoutParams dotsParams = new FrameLayout.LayoutParams(WRAP, Ui.px(8.5f),
                Gravity.BOTTOM | Gravity.START);
        dotsParams.setMargins(Ui.px(CONTENT_LEFT), 0, 0, Ui.px(DOTS_BOTTOM));
        hero.addView(dots, dotsParams);

        // ---- sections, pulled over the bottom of the hero
        rowsBox = Ui.column(home);
        LinearLayout.LayoutParams rowsParams = Ui.lp(MATCH, WRAP);
        rowsParams.topMargin = -Ui.px(ROWS_OVERLAP);
        column.addView(rowsBox, rowsParams);

        // ---- top bar over the hero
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

    public void onWeb() {
        home.openWeb();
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
        addRow("Séries em destaque", TopBar.SECTION_SERIES, STYLE_POSTER, topSeries);
        addRow("Lançamentos", TopBar.SECTION_NEW, STYLE_POSTER, recent);
        addRow("Canais ao vivo", TopBar.SECTION_TV, STYLE_CHANNEL, topChannels);
        addRow("Filmes em destaque", TopBar.SECTION_MOVIES, STYLE_POSTER, topMovies);
        if (!watchItems.isEmpty()) {
            addRow("Minha lista", TopBar.SECTION_WATCHLIST, STYLE_POSTER, watchItems);
        }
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
            watchButton.setVisibility(View.GONE);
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
                item.sub = "Filme • " + ago(e.time);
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
                item.sub = "Episódio • " + ago(e.time);
            } else if ("l".equals(e.type)) {
                Stream s = liveById.get(e.id);
                if (s == null || hidden.contains("l:" + s.categoryId)) {
                    continue;
                }
                item = Items.channel(s, watchList);
                item.sub = "Ao vivo";
            } else {
                continue;
            }
            out.add(item);
        }
        return out;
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

    private void addRow(String title, int section, int style, List<PosterItem> items) {
        Row row = new Row(title, section, style);
        row.items.addAll(items);
        rows.add(row);
    }

    private void buildRow(final Row row) {
        row.box = Ui.column(home);

        LinearLayout header = Ui.row(home);
        TextView title = Ui.text(home, row.title, 11f, Ui.TEXT, Ui.inter(600));
        header.addView(title, Ui.lp(WRAP, WRAP));
        header.addView(new View(home), Ui.lp(0, 1, 1f));

        LinearLayout more = Ui.row(home);
        more.setPadding(Ui.px(4), Ui.px(3), Ui.px(4), Ui.px(3));
        more.setBackground(Ui.navBackground());
        more.setFocusable(true);
        more.setFocusableInTouchMode(false);
        more.setClickable(true);
        Ui.hover(more);
        final TextView moreLabel = Ui.text(home, "Ver tudo", 7.5f, Ui.TEXT_DIM, Ui.inter(400));
        more.addView(moreLabel, Ui.lp(WRAP, WRAP));
        ImageView chevron = new ImageView(home);
        chevron.setImageDrawable(new IconDrawable(IconDrawable.CHEVRON_RIGHT, Ui.TEXT_DIM,
                Ui.px(1.1f)));
        chevron.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams chevronParams = Ui.lp(Ui.px(6), Ui.px(6));
        chevronParams.leftMargin = Ui.px(2);
        more.addView(chevron, chevronParams);
        more.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                moreLabel.setTextColor(hasFocus ? Ui.TEXT : Ui.TEXT_DIM);
            }
        });
        more.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                home.navigate(row.section);
            }
        });
        header.addView(more, Ui.lp(WRAP, WRAP));

        LinearLayout.LayoutParams headerParams = Ui.lp(MATCH, Ui.px(13));
        headerParams.topMargin = Ui.px(ROW_HEAD_TOP);
        headerParams.leftMargin = Ui.px(CONTENT_LEFT);
        headerParams.rightMargin = Ui.px(CONTENT_RIGHT);
        row.box.addView(header, headerParams);

        if (row.items.isEmpty()) {
            TextView hint = Ui.label(home, "Nada por aqui ainda.", 7.5f, Ui.TEXT_FAINT, false);
            LinearLayout.LayoutParams hintParams = Ui.lp(MATCH, Ui.px(22));
            hintParams.leftMargin = Ui.px(CONTENT_LEFT);
            row.box.addView(hint, hintParams);
            return;
        }

        int cardWidth = Ui.px(row.style == STYLE_HISTORY ? TILE_WIDE : TILE_W);
        int cardStyle = row.style == STYLE_HISTORY ? Cards.STYLE_THUMB
                : (row.style == STYLE_CHANNEL ? Cards.STYLE_CHANNEL : Cards.STYLE_HOME);
        int cardHeight = Cards.heightFor(cardStyle, cardWidth);
        HorizontalScrollView stripScroll = new HorizontalScrollView(home);
        stripScroll.setHorizontalScrollBarEnabled(false);
        stripScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        stripScroll.setFocusable(false);
        stripScroll.setClipToPadding(false);
        stripScroll.setClipChildren(false);
        // room for the outline and the glow of the focused card (track padding: 14px / 12px)
        stripScroll.setPadding(Ui.px(CONTENT_LEFT), Ui.px(7), Ui.px(CONTENT_RIGHT), Ui.px(6));
        row.strip = Ui.row(home);
        row.strip.setGravity(Gravity.TOP);
        row.strip.setClipChildren(false);
        stripScroll.addView(row.strip, new FrameLayout.LayoutParams(WRAP, WRAP));
        LinearLayout.LayoutParams stripParams = Ui.lp(MATCH, cardHeight + Ui.px(13));
        stripParams.topMargin = Ui.px(2);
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

        int style = row.style == STYLE_HISTORY ? Cards.STYLE_THUMB
                : (row.style == STYLE_CHANNEL || item.kind == PosterItem.KIND_CHANNEL
                ? Cards.STYLE_CHANNEL : Cards.STYLE_HOME);
        Cards.Card card = Cards.tile(home, style, cardWidth);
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
        return isInside(focus, playButton) || isInside(focus, infoButton)
                || isInside(focus, watchButton) || isInside(focus, dots);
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
        watchButton.setVisibility(View.VISIBLE);
        requestHeroInfo(item);
        HeroInfo info = heroInfo.get(keyOf(item));
        if (info == null) {
            info = new HeroInfo();
        }

        // pill: the type of the featured item
        String tag = item.kind == PosterItem.KIND_SERIES ? "SÉRIE ORIGINAL"
                : (item.kind == PosterItem.KIND_CHANNEL ? "CANAL AO VIVO" : "FILME ORIGINAL");
        tagView.setText(tag);
        tagView.setVisibility(View.VISIBLE);

        // title: Cinzel capitals
        fitHeroTitle(item.title == null ? "" : item.title.toUpperCase(Ui.PT_BR));

        // meta line: year, age box, duration, genre
        metaRow.removeAllViews();
        boolean first = true;
        if (item.year != null && item.year.length() > 0) {
            addMetaText(item.year);
            first = false;
        }
        if (info.age != null && info.age.length() > 0) {
            if (!first) {
                addMetaDot();
            }
            addMetaBox(info.age);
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
        playLabel.setText(item.progress > 0.02f && item.progress < 0.95f ? "Continuar" : "Assistir");
        updateWatchButton();

        ImageLoader.loadHero(heroImage, info.backdrop, item.image);
        updateDots();
    }

    /**
     * Hero title: one line at the size of the reference (38.4 units) whenever it fits;
     * longer names use two lines, small enough to stay under the top bar.
     */
    private void fitHeroTitle(String name) {
        int width = Ui.px(HERO_MAX_WIDTH);
        float size;
        if (fits(titleView, name, width, TITLE_MAX_SIZE, 1)) {
            size = Ui.fitLinesSize(titleView, name, width, TITLE_MAX_SIZE, TITLE_MAX_SIZE, 1,
                    Layout.Alignment.ALIGN_NORMAL);
        } else {
            size = Ui.fitLinesSize(titleView, name, width, TITLE_TWO_LINES, TITLE_MIN_SIZE, 2,
                    Layout.Alignment.ALIGN_NORMAL);
        }
        // the reference sets line-height: 1 while the line box of the font is taller: the
        // lines are tightened to the reference height and the block is pushed down by the
        // half-leading the browser adds above the caps
        titleView.setLineSpacing(0f, CINZEL_LINE / CINZEL_NATURAL);
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) titleView.getLayoutParams();
        params.topMargin = Ui.px(6f + (CINZEL_NATURAL - CINZEL_LINE) / 2f * size);
        params.bottomMargin = Ui.px(7f);
        titleView.setLayoutParams(params);
    }

    /** True when {@code text} needs no ellipsis in {@code lines} lines at {@code units}. */
    private static boolean fits(TextView view, String text, int width, float units, int lines) {
        TextPaint paint = view.getPaint();
        paint.setTextSize(Ui.textSize(units));
        StaticLayout layout = StaticLayout.Builder
                .obtain(text, 0, text.length(), paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(lines)
                .setEllipsize(android.text.TextUtils.TruncateAt.END)
                .build();
        return layout.getEllipsisCount(layout.getLineCount() - 1) == 0;
    }

    /** The square button of the hero follows the Watch List of the featured item. */
    private void updateWatchButton() {
        boolean saved = current != null && watchList != null && Items.typeOf(current) != null
                && watchList.has(Items.typeOf(current), Items.idOf(current));
        watchIcon.setImageDrawable(new IconDrawable(saved ? IconDrawable.CHECK : IconDrawable.PLUS,
                Ui.TEXT, Ui.px(1.5f)));
    }

    /** Watch List button of the hero: adds or removes the featured item. */
    private void toggleCurrentWatchList() {
        if (current == null || watchList == null || Items.typeOf(current) == null) {
            return;
        }
        boolean added = Items.toggleWatchList(current, watchList);
        toast(added ? "Adicionado à Watch List" : "Removido da Watch List");
        updateWatchButton();
        if (!loaded) {
            return;
        }
        focusKey = "hero";
        focusRow = -1;
        refresh();
        watchButton.post(new Runnable() {
            public void run() {
                if (watchButton.getVisibility() == View.VISIBLE && !watchButton.isFocused()) {
                    watchButton.requestFocus();
                }
            }
        });
    }

    private void addMetaText(String text) {
        metaRow.addView(Ui.text(home, text, 7.5f, 0xFFC2C2C6, Ui.inter(400)), Ui.lp(WRAP, WRAP));
    }

    private void addMetaDot() {
        View dot = new View(home);
        dot.setBackground(Ui.circle(0xFFBBBBBB));
        LinearLayout.LayoutParams params = Ui.lp(Ui.px(2), Ui.px(2));
        params.leftMargin = Ui.px(4.5f);
        params.rightMargin = Ui.px(4.5f);
        metaRow.addView(dot, params);
    }

    private void addMetaBox(String text) {
        TextView box = Ui.text(home, text, 6.5f, Ui.TEXT, Ui.inter(400));
        box.setBackground(Ui.shape(0x00000000, 2, 0x66FFFFFF, 0.5f));
        box.setPadding(Ui.px(3), Ui.px(0.5f), Ui.px(3), Ui.px(0.5f));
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
            final View ring = new View(home);
            ring.setBackground(Ui.ring(4.25f, 1f));
            ring.setVisibility(View.GONE);
            cell.addView(ring, new FrameLayout.LayoutParams(MATCH, MATCH));
            View mark = new View(home);
            FrameLayout.LayoutParams markParams = new FrameLayout.LayoutParams(Ui.px(4.5f),
                    Ui.px(4.5f));
            markParams.gravity = Gravity.CENTER;
            cell.addView(mark, markParams);
            cell.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                public void onFocusChange(View v, boolean hasFocus) {
                    ring.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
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
            dots.addView(cell, Ui.lp(Ui.px(8.5f), Ui.px(8.5f)));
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
            mark.setBackground(on ? Ui.shape(Color.WHITE, 2.25f, 0, 0) : Ui.circle(0x66FFFFFF));
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) mark.getLayoutParams();
            params.width = Ui.px(on ? 13f : 4.5f);
            params.height = Ui.px(4.5f);
            mark.setLayoutParams(params);
            // the active item is a wide pill: its cell is wider than the dots
            LinearLayout.LayoutParams cellParams =
                    (LinearLayout.LayoutParams) dotCells.get(i).getLayoutParams();
            cellParams.width = Ui.px(on ? 17f : 8.5f);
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
