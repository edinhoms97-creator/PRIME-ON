package com.primeon.app.ui;

import android.graphics.Color;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.primeon.app.model.Category;
import com.primeon.app.model.Favorites;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Series;
import com.primeon.app.model.Settings;
import com.primeon.app.model.Stream;
import com.primeon.app.net.ImageLoader;
import com.primeon.app.net.Repository;
import com.primeon.app.util.Texts;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Home screen (reference image 3): full-bleed hero with a black fade on the left, title
 * logo, rating, "Play" / "Favoritos" pills, two poster rows and the vertical icon rail.
 * The rail is the main navigation: Busca, Início, Canais, Filmes, Séries and Config.
 */
public class HomePage extends Page {

    private static final int ROW_LIMIT = 30;
    private static final int FEATURED = 6;
    private static final long ROTATE_MS = 10000L;
    private static final float TILE_W = 57f;
    private static final float TILE_H = 84f;
    private static final float HERO_HEIGHT = 176f;
    private static final float CONTENT_LEFT = 47f;
    private static final float TITLE_MAX_WIDTH = 250f;
    private static final float TITLE_MAX_SIZE = 30f;
    private static final float TITLE_MIN_SIZE = 13f;

    private static final int RAIL_SEARCH = 0;
    private static final int RAIL_HOME = 1;
    private static final int RAIL_LIVE = 2;
    private static final int RAIL_MOVIES = 3;
    private static final int RAIL_SERIES = 4;
    private static final int RAIL_CONFIG = 5;
    private static final int RAIL_EXPAND = 6;
    private static final int RAIL_PLUS = 7;
    private static final int RAIL_SHUFFLE = 8;

    private static final int[] RAIL_ICONS = {
            IconDrawable.SEARCH, IconDrawable.HOME, IconDrawable.TV, IconDrawable.MOVIE,
            IconDrawable.SERIES, IconDrawable.GEAR, IconDrawable.EXPAND, IconDrawable.PLUS,
            IconDrawable.SHUFFLE
    };
    private static final float[] RAIL_Y = {52f, 79f, 106f, 133f, 160f, 187f, 218f, 244f, 270f};

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Handler handler = new Handler();
    private final FrameLayout body;
    private final ImageView heroImage;
    private final View heroLeft;
    private final View heroBottom;
    private final LinearLayout column;
    private final LinearLayout rowsBox;
    private final TextView tagLabel;
    private final TextView titleHead;
    private final TextView titleTail;
    private final TextView subTitle;
    private final LinearLayout ratingRow;
    private final TextView ratingText;
    private final LinearLayout streamsRow;
    private final TextView streamsCount;
    private final TextView streamsLabel;
    private final TextView playButton;
    private final TextView favButton;
    private final HorizontalScrollView[] scrolls = new HorizontalScrollView[2];
    private final LinearLayout[] rowViews = new LinearLayout[2];
    private final View[] arrows = new View[2];
    private final int[] railIds = new int[RAIL_ICONS.length];
    private final Map<View, PosterItem> tileItems = new HashMap<View, PosterItem>();
    private final ProgressBar progress;
    private final LinearLayout errorBox;
    private final TextView errorText;

    private final List<Category> vodCategories = new ArrayList<Category>();
    private final List<Category> seriesCategories = new ArrayList<Category>();
    private final List<Stream> movies = new ArrayList<Stream>();
    private final List<Series> series = new ArrayList<Series>();
    private final List<PosterItem> featured = new ArrayList<PosterItem>();
    private final List<PosterItem>[] rowItems = new List[]{new ArrayList<PosterItem>(),
            new ArrayList<PosterItem>()};
    private final Map<String, String> categoryNames = new HashMap<String, String>();
    private final Map<String, Integer> categoryCounts = new HashMap<String, Integer>();

    private Favorites favorites;
    private String profileId = "";
    private boolean loaded;
    private boolean loading;
    private boolean visible;
    private boolean expanded;
    private int pending;
    private String error;
    private int heroIndex;
    private PosterItem current;

    private final Runnable rotate = new Runnable() {
        public void run() {
            if (!visible) {
                return;
            }
            if (featured.size() > 1 && !expanded && !playButton.isFocused() && !favButton.isFocused()) {
                heroIndex = (heroIndex + 1) % featured.size();
                bindHero(featured.get(heroIndex));
            }
            handler.postDelayed(this, ROTATE_MS);
        }
    };

    @SuppressWarnings("unchecked")
    public HomePage(HomeActivity home) {
        super(home);
        body = new FrameLayout(home);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));

        // hero backdrop with the black fades
        heroImage = new ImageView(home);
        heroImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroImage.setBackgroundColor(Color.BLACK);
        body.addView(heroImage, new FrameLayout.LayoutParams(MATCH, Ui.px(HERO_HEIGHT)));

        heroLeft = new View(home);
        heroLeft.setBackground(Backdrop.fadeLeft(250, 255));
        body.addView(heroLeft, new FrameLayout.LayoutParams(Ui.px(250), Ui.px(HERO_HEIGHT)));

        heroBottom = new View(home);
        heroBottom.setBackground(Backdrop.fadeBottom(255));
        FrameLayout.LayoutParams bottomParams = new FrameLayout.LayoutParams(MATCH, Ui.px(74));
        bottomParams.gravity = Gravity.BOTTOM;
        body.addView(heroBottom, bottomParams);

        // content column
        column = Ui.column(home);
        column.setPadding(0, Ui.px(40), 0, 0);
        FrameLayout.LayoutParams columnParams = new FrameLayout.LayoutParams(MATCH, MATCH);
        columnParams.leftMargin = Ui.px(CONTENT_LEFT);
        columnParams.rightMargin = Ui.px(8);
        body.addView(column, columnParams);

        LinearLayout tag = Ui.row(home);
        TextView tagMark = Ui.label(home, "P", 9.5f, Ui.BRAND, true);
        tag.addView(tagMark, Ui.lp(WRAP, Ui.px(8)));
        tagLabel = Ui.caps(home, "FILME", 6.5f, Color.WHITE, true, 0.32f);
        LinearLayout.LayoutParams tagLabelParams = Ui.lp(WRAP, WRAP);
        tagLabelParams.leftMargin = Ui.px(3);
        tag.addView(tagLabel, tagLabelParams);
        LinearLayout.LayoutParams tagParams = Ui.lp(WRAP, Ui.px(8));
        tagParams.bottomMargin = Ui.px(4.5f);
        column.addView(tag, tagParams);

        // title logo: white words + last word in the red box, "PART 4" line centred below
        LinearLayout titleBox = Ui.column(home);
        LinearLayout titleRow = Ui.row(home);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleHead = Ui.display(home, "", TITLE_MAX_SIZE, Color.WHITE);
        titleRow.addView(titleHead, Ui.lp(WRAP, WRAP));
        titleTail = Ui.display(home, "", TITLE_MAX_SIZE, Color.BLACK);
        titleTail.setBackgroundColor(Ui.BRAND);
        titleTail.setPadding(Ui.px(3), Ui.px(1.5f), Ui.px(3), Ui.px(1.5f));
        LinearLayout.LayoutParams tailParams = Ui.lp(WRAP, WRAP);
        tailParams.leftMargin = Ui.px(4);
        titleRow.addView(titleTail, tailParams);
        titleBox.addView(titleRow, Ui.lp(WRAP, Ui.px(30)));
        subTitle = Ui.caps(home, "", 5.8f, Color.WHITE, true, 0.38f);
        subTitle.setGravity(Gravity.CENTER_HORIZONTAL);
        subTitle.setSingleLine(true);
        LinearLayout.LayoutParams subParams = Ui.lp(MATCH, WRAP);
        subParams.topMargin = Ui.px(4);
        titleBox.addView(subTitle, subParams);
        LinearLayout.LayoutParams titleBoxParams = Ui.lp(WRAP, WRAP);
        titleBoxParams.bottomMargin = Ui.px(9);
        column.addView(titleBox, titleBoxParams);

        ratingRow = Ui.row(home);
        TextView imdb = Ui.label(home, "IMDb", 4.6f, Color.BLACK, true);
        imdb.setBackground(Ui.shape(0xFFF5C518, 1, 0, 0));
        imdb.setPadding(Ui.px(2.5f), Ui.px(1), Ui.px(2.5f), Ui.px(1));
        ratingRow.addView(imdb, Ui.lp(WRAP, Ui.px(7)));
        ratingText = Ui.label(home, "", 8, Color.WHITE, false);
        LinearLayout.LayoutParams ratingTextParams = Ui.lp(WRAP, WRAP);
        ratingTextParams.leftMargin = Ui.px(5);
        ratingRow.addView(ratingText, ratingTextParams);
        LinearLayout.LayoutParams ratingParams = Ui.lp(WRAP, Ui.px(8));
        ratingParams.bottomMargin = Ui.px(8);
        column.addView(ratingRow, ratingParams);

        streamsRow = Ui.row(home);
        streamsCount = Ui.label(home, "", 7.6f, Ui.BRAND, true);
        streamsRow.addView(streamsCount, Ui.lp(WRAP, Ui.px(8)));
        streamsLabel = Ui.label(home, "", 7.6f, Color.WHITE, false);
        streamsRow.addView(streamsLabel, Ui.lp(WRAP, Ui.px(8)));
        LinearLayout.LayoutParams streamsParams = Ui.lp(WRAP, Ui.px(8));
        streamsParams.bottomMargin = Ui.px(9.5f);
        column.addView(streamsRow, streamsParams);

        LinearLayout buttons = Ui.row(home);
        playButton = pill("Play", Ui.BRAND, Color.WHITE, 50, 17);
        playButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                open(current);
            }
        });
        LinearLayout.LayoutParams playParams = Ui.lp(Ui.px(50), Ui.px(17));
        playParams.rightMargin = Ui.px(9);
        buttons.addView(playButton, playParams);
        favButton = pill("Favoritos", Color.WHITE, Color.BLACK, 52, 17);
        favButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (current != null) {
                    toggleFavorite(current);
                }
            }
        });
        buttons.addView(favButton, Ui.lp(Ui.px(52), Ui.px(17)));
        LinearLayout.LayoutParams buttonsParams = Ui.lp(WRAP, Ui.px(17));
        buttonsParams.bottomMargin = Ui.px(10);
        column.addView(buttons, buttonsParams);

        // rows
        rowsBox = Ui.column(home);
        column.addView(rowsBox, Ui.lp(MATCH, WRAP));
        String[] headings = {"Novidades da semana", "Em alta"};
        float[] tops = {175f, 277f};
        for (int i = 0; i < 2; i++) {
            TextView heading = Ui.label(home, headings[i], 10.5f, Color.WHITE, true);
            LinearLayout.LayoutParams headingParams = Ui.lp(WRAP, Ui.px(9));
            headingParams.bottomMargin = Ui.px(i == 0 ? 5 : 3.5f);
            rowsBox.addView(heading, headingParams);

            final int index = i;
            scrolls[i] = new HorizontalScrollView(home);
            scrolls[i].setHorizontalScrollBarEnabled(false);
            scrolls[i].setOverScrollMode(View.OVER_SCROLL_NEVER);
            scrolls[i].setFocusable(false);
            scrolls[i].setOnScrollChangeListener(new View.OnScrollChangeListener() {
                public void onScrollChange(View v, int x, int y, int oldX, int oldY) {
                    updateArrow(index);
                }
            });
            rowViews[i] = Ui.row(home);
            rowViews[i].setGravity(Gravity.TOP);
            scrolls[i].addView(rowViews[i], new FrameLayout.LayoutParams(WRAP, MATCH));
            rowsBox.addView(scrolls[i], Ui.lp(MATCH, Ui.px(TILE_H)));

            ImageView arrow = new ImageView(home);
            arrow.setImageDrawable(new IconDrawable(IconDrawable.CHEVRON_RIGHT, 0xFF111111,
                    Ui.px(1.8f)));
            arrow.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            arrow.setBackground(Ui.circle(0xF2FFFFFF));
            arrow.setClickable(true);
            arrow.setFocusable(false);
            arrow.setVisibility(View.GONE);
            arrow.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    scrolls[index].smoothScrollBy(Ui.px(380), 0);
                }
            });
            FrameLayout.LayoutParams arrowParams = new FrameLayout.LayoutParams(Ui.px(18), Ui.px(18));
            arrowParams.gravity = Gravity.END;
            arrowParams.rightMargin = Ui.px(4);
            arrowParams.topMargin = Ui.px(tops[i] + (TILE_H - 18f) / 2f);
            body.addView(arrow, arrowParams);
            arrows[i] = arrow;
        }

        // rail
        FrameLayout rail = new FrameLayout(home);
        body.addView(rail, new FrameLayout.LayoutParams(Ui.px(44), MATCH));
        for (int i = 0; i < RAIL_ICONS.length; i++) {
            final int index = i;
            FrameLayout item = new FrameLayout(home);
            item.setBackground(Ui.iconBackground());
            item.setFocusable(true);
            item.setFocusableInTouchMode(false);
            item.setClickable(true);
            Ui.hover(item);
            item.setId(View.generateViewId());
            railIds[i] = item.getId();
            ImageView glyph = new ImageView(home);
            glyph.setImageDrawable(new IconDrawable(RAIL_ICONS[i], Color.WHITE, Ui.px(1.5f)));
            glyph.setScaleType(ImageView.ScaleType.FIT_CENTER);
            FrameLayout.LayoutParams glyphParams = new FrameLayout.LayoutParams(Ui.px(11), Ui.px(11));
            glyphParams.gravity = Gravity.CENTER;
            item.addView(glyph, glyphParams);
            if (i == RAIL_HOME) {
                View underline = new View(home);
                underline.setBackgroundColor(Ui.BRAND);
                FrameLayout.LayoutParams underlineParams = new FrameLayout.LayoutParams(
                        Ui.px(12), Ui.px(1.2f));
                underlineParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
                item.addView(underline, underlineParams);
            }
            item.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    onRail(index);
                }
            });
            FrameLayout.LayoutParams itemParams = new FrameLayout.LayoutParams(Ui.px(22), Ui.px(22));
            itemParams.leftMargin = Ui.px(11);
            itemParams.topMargin = Ui.px(RAIL_Y[i] - 11f);
            rail.addView(item, itemParams);
        }
        playButton.setId(View.generateViewId());
        playButton.setNextFocusLeftId(railIds[RAIL_HOME]);
        railHomeView().setNextFocusRightId(playButton.getId());
        for (int i = 0; i < RAIL_ICONS.length; i++) {
            View item = body.findViewById(railIds[i]);
            if (i > 0) {
                item.setNextFocusUpId(railIds[i - 1]);
            }
            if (i < RAIL_ICONS.length - 1) {
                item.setNextFocusDownId(railIds[i + 1]);
            }
        }

        // loading / error
        progress = new ProgressBar(home);
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(Ui.px(34), Ui.px(34));
        progressParams.gravity = Gravity.CENTER_HORIZONTAL;
        progressParams.topMargin = Ui.px(70);
        body.addView(progress, progressParams);

        errorBox = Ui.column(home);
        errorBox.setGravity(Gravity.CENTER);
        errorBox.setVisibility(View.GONE);
        errorText = Ui.label(home, "", 11, Ui.TEXT_DIM, false);
        errorText.setGravity(Gravity.CENTER);
        Ui.ellipsize(errorText, 3);
        errorBox.addView(errorText, Ui.lp(MATCH, WRAP));
        TextView retry = Ui.button(home, "TENTAR NOVAMENTE", Ui.ACCENT, new View.OnClickListener() {
            public void onClick(View v) {
                load();
            }
        });
        LinearLayout.LayoutParams retryParams = Ui.lp(WRAP, WRAP);
        retryParams.topMargin = Ui.px(10);
        errorBox.addView(retry, retryParams);
        FrameLayout.LayoutParams errorParams = new FrameLayout.LayoutParams(Ui.px(300), WRAP);
        errorParams.gravity = Gravity.CENTER_HORIZONTAL;
        errorParams.topMargin = Ui.px(60);
        body.addView(errorBox, errorParams);
    }

    private View railHomeView() {
        return body.findViewById(railIds[RAIL_HOME]);
    }

    private TextView pill(String text, int color, int textColor, float width, float height) {
        TextView b = Ui.label(home, text, 8.5f, textColor, true);
        b.setGravity(Gravity.CENTER);
        StateListDrawable bg = new StateListDrawable();
        int stroke = color == Color.WHITE ? Ui.BRAND : Color.WHITE;
        bg.addState(new int[]{android.R.attr.state_focused}, Ui.shape(color, height / 2f, stroke, 1.6f));
        bg.addState(new int[]{android.R.attr.state_pressed}, Ui.shape(Ui.darken(color), height / 2f, 0, 0));
        bg.addState(new int[0], Ui.shape(color, height / 2f, 0, 0));
        b.setBackground(bg);
        b.setFocusable(true);
        b.setFocusableInTouchMode(false);
        b.setClickable(true);
        Ui.hover(b);
        return b;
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
        } else if (loaded) {
            refresh();
        }
        handler.removeCallbacks(rotate);
        handler.postDelayed(rotate, ROTATE_MS);
        if (loaded) {
            focusDefault();
        }
    }

    public void onHide() {
        visible = false;
        handler.removeCallbacks(rotate);
    }

    public void onProfileChanged() {
        loaded = false;
        loading = false;
        movies.clear();
        series.clear();
        vodCategories.clear();
        seriesCategories.clear();
        featured.clear();
        rowItems[0].clear();
        rowItems[1].clear();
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
            if (loaded) {
                loaded = false;
            }
        }
    }

    private void focusDefault() {
        playButton.post(new Runnable() {
            public void run() {
                if (playButton.getVisibility() == View.VISIBLE) {
                    playButton.requestFocus();
                }
            }
        });
    }

    private void load() {
        loading = true;
        error = null;
        progress.setVisibility(View.VISIBLE);
        errorBox.setVisibility(View.GONE);
        column.setVisibility(View.INVISIBLE);
        final Repository repo = Repository.get(home);
        pending = 4;

        repo.vodCategories(new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                vodCategories.clear();
                vodCategories.addAll(result);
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
        repo.seriesCategories(new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                seriesCategories.clear();
                seriesCategories.addAll(result);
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
            progress.setVisibility(View.GONE);
            errorText.setText(error);
            errorBox.setVisibility(View.VISIBLE);
            return;
        }
        new Thread(new Runnable() {
            public void run() {
                final List<PosterItem> all = collect();
                final List<PosterItem> recent = top(all, byAdded, ROW_LIMIT);
                final List<PosterItem> week = new ArrayList<PosterItem>();
                long weekAgo = System.currentTimeMillis() / 1000L - 7L * 24L * 3600L;
                for (PosterItem item : recent) {
                    if (addedOf(item) >= weekAgo) {
                        week.add(item);
                    }
                }
                final List<PosterItem> first = week.size() >= 12 ? week : recent;
                final List<PosterItem> second = top(all, byRating, ROW_LIMIT);
                final List<PosterItem> picks = new ArrayList<PosterItem>();
                for (PosterItem item : first) {
                    if (item.image.length() > 0 && picks.size() < FEATURED) {
                        picks.add(item);
                    }
                }
                handler.post(new Runnable() {
                    public void run() {
                        apply(first, second, picks);
                    }
                });
            }
        }, "primeon-home").start();
    }

    private List<PosterItem> collect() {
        categoryNames.clear();
        categoryCounts.clear();
        for (Category c : vodCategories) {
            categoryNames.put("m:" + c.id, c.name);
            categoryCounts.put("m:" + c.id, 0);
        }
        for (Category c : seriesCategories) {
            categoryNames.put("s:" + c.id, c.name);
            categoryCounts.put("s:" + c.id, 0);
        }
        boolean hideAdult = Settings.hideAdult(home);
        List<String> hidden = new ArrayList<String>();
        if (hideAdult) {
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
        List<PosterItem> all = new ArrayList<PosterItem>(movies.size() + series.size());
        for (Stream s : movies) {
            if (hidden.contains("m:" + s.categoryId)) {
                continue;
            }
            all.add(movieItem(s));
            count("m:" + s.categoryId);
        }
        for (Series s : series) {
            if (hidden.contains("s:" + s.categoryId)) {
                continue;
            }
            all.add(seriesItem(s));
            count("s:" + s.categoryId);
        }
        return all;
    }

    private void count(String key) {
        Integer n = categoryCounts.get(key);
        if (n != null) {
            categoryCounts.put(key, n + 1);
        }
    }

    private PosterItem movieItem(Stream s) {
        PosterItem item = new PosterItem(PosterItem.KIND_MOVIE, s.name, s.icon, s.rating, s);
        item.year = s.year;
        item.categoryId = "m:" + s.categoryId;
        item.favorite = favorites.has(Favorites.key("m", s.id));
        return item;
    }

    private PosterItem seriesItem(Series s) {
        PosterItem item = new PosterItem(PosterItem.KIND_SERIES, s.name, s.cover, s.rating, s);
        item.year = s.year;
        item.categoryId = "s:" + s.categoryId;
        item.favorite = favorites.has(Favorites.key("s", s.id));
        return item;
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
            return Texts.fold(a.title).compareTo(Texts.fold(b.title));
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

    private void apply(List<PosterItem> first, List<PosterItem> second, List<PosterItem> picks) {
        loaded = true;
        progress.setVisibility(View.GONE);
        errorBox.setVisibility(View.GONE);
        column.setVisibility(View.VISIBLE);
        rowItems[0].clear();
        rowItems[0].addAll(first);
        rowItems[1].clear();
        rowItems[1].addAll(second);
        featured.clear();
        featured.addAll(picks);
        heroIndex = 0;
        refresh();
        focusDefault();
    }

    /** Re-binds the rows and the hero (favourites may have changed in the player). */
    private void refresh() {
        tileItems.clear();
        fillRow(0);
        fillRow(1);
        if (!featured.isEmpty()) {
            if (current == null || !featured.contains(current)) {
                current = featured.get(Math.min(heroIndex, featured.size() - 1));
            }
            bindHero(current);
        } else if (!rowItems[0].isEmpty()) {
            current = rowItems[0].get(0);
            bindHero(current);
        }
    }

    private void fillRow(int index) {
        LinearLayout row = rowViews[index];
        row.removeAllViews();
        List<PosterItem> items = rowItems[index];
        for (int i = 0; i < items.size(); i++) {
            final PosterItem item = items.get(i);
            Cards.Card card = Cards.tile(home, Ui.px(TILE_W), Ui.px(TILE_H));
            Cards.bind(card, item, Ui.px(TILE_W));
            card.root.setTag(card);
            tileItems.put(card.root, item);
            Cards.clickable(card, new View.OnClickListener() {
                public void onClick(View v) {
                    open(item);
                }
            }, new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    toggleFavorite(item);
                    return true;
                }
            });
            if (i == 0) {
                card.root.setNextFocusLeftId(railIds[RAIL_HOME]);
            }
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) card.root.getLayoutParams();
            lp.rightMargin = Ui.px(5.3f);
            card.root.setLayoutParams(lp);
            row.addView(card.root);
        }
        scrolls[index].scrollTo(0, 0);
        updateArrow(index);
    }

    private void updateArrow(int index) {
        arrows[index].setVisibility(scrolls[index].canScrollHorizontally(1)
                ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------------------------ hero

    private void bindHero(PosterItem item) {
        current = item;
        if (item == null) {
            return;
        }
        boolean isSeries = item.kind == PosterItem.KIND_SERIES;
        tagLabel.setText(isSeries ? "SÉRIE" : "FILME");

        String name = item.title.toUpperCase(Ui.PT_BR);
        int cut = name.lastIndexOf(' ');
        String head = cut > 0 ? name.substring(0, cut) : "";
        String tail = cut > 0 ? name.substring(cut + 1) : name;
        titleHead.setText(head);
        titleTail.setText(tail);
        float maxPx = Ui.px(TITLE_MAX_WIDTH);
        float size = TITLE_MAX_SIZE;
        titleHead.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(size));
        titleTail.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(size));
        float total = titleHead.getPaint().measureText(head)
                + titleTail.getPaint().measureText(tail) + Ui.px(10);
        if (total > maxPx) {
            size = Math.max(TITLE_MIN_SIZE, TITLE_MAX_SIZE * maxPx / total);
            titleHead.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(size));
            titleTail.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(size));
        }

        String sub = item.year;
        if (sub == null || sub.length() == 0) {
            sub = categoryNames.get(item.categoryId);
        }
        subTitle.setText(sub == null ? "" : sub);
        subTitle.setVisibility(sub == null || sub.length() == 0 ? View.GONE : View.VISIBLE);

        if (item.rating != null && item.rating.length() > 0) {
            ratingText.setText(item.rating + "/10");
            ratingRow.setVisibility(View.VISIBLE);
        } else {
            ratingRow.setVisibility(View.GONE);
        }

        Integer count = categoryCounts.get(item.categoryId);
        if (count != null && count > 0) {
            streamsCount.setText(count + "+");
            streamsLabel.setText(isSeries ? " Séries" : " Filmes");
            streamsRow.setVisibility(View.VISIBLE);
        } else {
            streamsRow.setVisibility(View.GONE);
        }

        ImageLoader.loadBackdrop(heroImage, item.image);
        updateFavoriteLabel();
    }

    private void updateFavoriteLabel() {
        favButton.setText(current != null && current.favorite ? "Favoritado" : "Favoritos");
    }

    private void open(PosterItem item) {
        if (item == null) {
            return;
        }
        if (item.kind == PosterItem.KIND_SERIES) {
            home.openSeries((Series) item.ref);
        } else {
            home.play(Collections.singletonList(home.movieMedia((Stream) item.ref)), 0);
        }
    }

    private void toggleFavorite(PosterItem item) {
        if (item == null || favorites == null) {
            return;
        }
        String type;
        int id;
        if (item.kind == PosterItem.KIND_SERIES) {
            type = "s";
            id = ((Series) item.ref).id;
        } else {
            type = "m";
            id = ((Stream) item.ref).id;
        }
        item.favorite = favorites.toggle(Favorites.key(type, id));
        toast(item.favorite ? "Adicionado aos favoritos" : "Removido dos favoritos");
        for (Map.Entry<View, PosterItem> entry : tileItems.entrySet()) {
            if (entry.getValue() == item) {
                Cards.Card card = (Cards.Card) entry.getKey().getTag();
                if (card.heart != null) {
                    card.heart.setVisibility(item.favorite ? View.VISIBLE : View.GONE);
                }
            }
        }
        updateFavoriteLabel();
    }

    // ------------------------------------------------------------------ rail

    private void onRail(int index) {
        switch (index) {
            case RAIL_SEARCH:
                home.openSearch();
                break;
            case RAIL_HOME:
                break;
            case RAIL_LIVE:
                home.openBrowse(BrowsePage.MODE_LIVE);
                break;
            case RAIL_MOVIES:
                home.openBrowse(BrowsePage.MODE_MOVIES);
                break;
            case RAIL_SERIES:
                home.openBrowse(BrowsePage.MODE_SERIES);
                break;
            case RAIL_CONFIG:
                home.openSettings();
                break;
            case RAIL_EXPAND:
                toggleExpanded();
                break;
            case RAIL_PLUS: {
                View focus = home.getCurrentFocus();
                PosterItem item = tileItems.get(focus);
                toggleFavorite(item == null ? current : item);
                break;
            }
            case RAIL_SHUFFLE:
                shuffle();
                break;
            default:
                break;
        }
    }

    /** "Expand" shows the hero alone, full height. */
    private void toggleExpanded() {
        expanded = !expanded;
        rowsBox.setVisibility(expanded ? View.GONE : View.VISIBLE);
        for (View arrow : arrows) {
            arrow.setVisibility(View.GONE);
        }
        int height = expanded ? MATCH : Ui.px(HERO_HEIGHT);
        heroImage.getLayoutParams().height = height;
        heroLeft.getLayoutParams().height = height;
        heroImage.requestLayout();
        heroLeft.requestLayout();
        if (!expanded) {
            updateArrow(0);
            updateArrow(1);
        }
    }

    /** "Shuffle" plays a random live channel. */
    private void shuffle() {
        Repository.get(home).liveStreams(new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                if (result.isEmpty()) {
                    toast("Nenhum canal disponível.");
                    return;
                }
                Stream s = result.get(new Random().nextInt(result.size()));
                home.play(Collections.singletonList(home.liveMedia(s)), 0);
            }

            public void onError(String message) {
                toast(message);
            }
        });
    }
}
