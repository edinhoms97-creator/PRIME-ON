package com.primeon.app.ui;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.primeon.app.model.Episode;
import com.primeon.app.model.History;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Season;
import com.primeon.app.model.Series;
import com.primeon.app.model.SeriesInfo;
import com.primeon.app.model.WatchList;
import com.primeon.app.net.Repository;
import com.primeon.app.util.Texts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Series details, laid out like the dialog of the reference theme: the backdrop with the
 * title, the meta line and the buttons, the synopsis and the genre pills, then the season
 * chips and the episodes of the selected season as rows (number, title, "T1:E2 • 45 min",
 * a play button and the progress of the saved position). The whole page scrolls.
 */
public class SeriesDetailPage extends ShellPage {

    private static final float ROW_PAD_Y = 7f;
    private static final float ROW_PAD_X = 8f;
    private static final float ROW_RADIUS = 7f;
    private static final float PLAY_SIZE = 19f;
    private static final float NUMBER_WIDTH = 15f;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Series series;
    private final DetailHeader detail;
    private final LinearLayout seasonChips;
    private final LinearLayout rows;
    private final List<Episode> episodes = new ArrayList<Episode>();
    private final Map<Integer, History.Entry> history = new HashMap<Integer, History.Entry>();

    private WatchList watchList;
    private String profileId = "";
    private SeriesInfo info;
    private boolean loading;
    private int selected;
    private int focusIndex;
    private String query = "";

    public SeriesDetailPage(HomeActivity home, Series series) {
        super(home, TopBar.SECTION_SERIES, STYLE_SERIES, false);
        this.series = series;
        // full-width page that scrolls as a whole, like the dialog of the reference
        useFullWidth();
        header.setVisibility(View.GONE);

        ScrollView scroll = new ScrollView(home);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFocusable(false);
        LinearLayout column = Ui.column(home);
        scroll.addView(column, new FrameLayout.LayoutParams(MATCH, WRAP));
        content.addView(scroll, Ui.lp(MATCH, 0, 1f));

        detail = new DetailHeader(home, "SÉRIE", series.cover, new DetailHeader.Listener() {
            public void onPlay() {
                SeriesDetailPage.this.home.playSeries(SeriesDetailPage.this.series);
            }

            public void onWatchList() {
                toggleWatchList();
            }

            public void onClose() {
                SeriesDetailPage.this.home.closeDetail();
            }
        });
        column.addView(detail, Ui.lp(MATCH, WRAP));

        // season chips
        HorizontalScrollView seasons = new HorizontalScrollView(home);
        seasons.setHorizontalScrollBarEnabled(false);
        seasons.setOverScrollMode(View.OVER_SCROLL_NEVER);
        seasons.setFocusable(false);
        seasons.setClipToPadding(false);
        seasons.setClipChildren(false);
        seasonChips = Ui.row(home);
        seasonChips.setGravity(Gravity.CENTER_VERTICAL);
        seasons.addView(seasonChips, new FrameLayout.LayoutParams(WRAP, MATCH));
        LinearLayout.LayoutParams seasonsParams = Ui.lp(MATCH, Ui.px(Ui.CHIP_HEIGHT));
        seasonsParams.topMargin = Ui.px(11);
        seasonsParams.bottomMargin = Ui.px(7);
        column.addView(seasons, seasonsParams);

        rows = Ui.column(home);
        LinearLayout.LayoutParams rowsParams = Ui.lp(MATCH, WRAP);
        rowsParams.bottomMargin = Ui.px(10);
        column.addView(rows, rowsParams);
    }

    // ------------------------------------------------------------------ lifecycle

    public void onShow() {
        Profile p = Repository.get(home).profile();
        profileId = p == null ? "" : p.id;
        watchList = new WatchList(home, profileId);
        detail.setTitle(series.name);
        detail.setWatchList(watchList.has(WatchList.TYPE_SERIES, series.id));
        bindDetail();
        if (info == null && !loading) {
            load();
        } else if (info != null) {
            // the player may have changed the saved positions
            reloadHistory();
            rebuild();
            focusRows();
        }
    }

    private void load() {
        loading = true;
        setLoading(true);
        Repository.get(home).seriesInfo(series.id, new Call<SeriesInfo>() {
            public void onResult(SeriesInfo result) {
                loading = false;
                info = result;
                clearStatus();
                selected = Math.min(selected, Math.max(0, info.seasons.size() - 1));
                buildSeasons();
                reloadHistory();
                bindDetail();
                rebuild();
                focusRows();
            }

            public void onError(String message) {
                loading = false;
                setError(message, new View.OnClickListener() {
                    public void onClick(View v) {
                        load();
                    }
                });
            }
        });
    }

    private void reloadHistory() {
        history.clear();
        for (History.Entry e : History.load(home, profileId)) {
            if ("e".equals(e.type)) {
                history.put(e.id, e);
            }
        }
    }

    private void bindDetail() {
        String rating = info != null && info.rating.length() > 0 ? info.rating : series.rating;
        String year = info != null && info.year.length() > 0 ? info.year : series.year;
        StringBuilder meta = new StringBuilder();
        if (rating != null && rating.length() > 0) {
            meta.append(rating).append("/10");
        }
        if (year != null && year.length() > 0) {
            append(meta, year);
        }
        if (info != null) {
            int episodesCount = 0;
            for (Season s : info.seasons) {
                episodesCount += info.episodesOf(s.number).size();
            }
            if (episodesCount > 0) {
                append(meta, episodesCount + " episódios");
            }
        }
        detail.setMeta(meta.toString());
        detail.setPlot(info != null && info.plot.length() > 0 ? info.plot : series.plot);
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

    // ------------------------------------------------------------------ seasons

    private void buildSeasons() {
        seasonChips.removeAllViews();
        if (info == null) {
            return;
        }
        for (int i = 0; i < info.seasons.size(); i++) {
            final int index = i;
            Season season = info.seasons.get(i);
            String label = season.name != null && season.name.length() > 0
                    ? season.name : "Temporada " + season.number;
            FrameLayout chip = new FrameLayout(home);
            final TextView text = Ui.text(home, label, 6.75f, 0xFFDDDDDD, Ui.inter(500));
            text.setGravity(Gravity.CENTER);
            text.setSingleLine(true);
            FrameLayout.LayoutParams textParams = new FrameLayout.LayoutParams(WRAP, MATCH);
            textParams.gravity = Gravity.CENTER;
            chip.addView(text, textParams);
            chip.setPadding(Ui.px(8), 0, Ui.px(8), 0);
            final View ring = new View(home);
            ring.setBackground(Ui.ring(Ui.CHIP_HEIGHT / 2f + 1.75f, 1.5f));
            ring.setVisibility(View.GONE);
            FrameLayout.LayoutParams ringParams = new FrameLayout.LayoutParams(MATCH, MATCH);
            int m = Ui.px(1.75f);
            ringParams.setMargins(-m, -m, -m, -m);
            chip.addView(ring, ringParams);
            final boolean on = i == selected;
            chip.setBackground(Ui.shape(on ? Ui.ACCENT : Ui.FILL_SOFT, Ui.CHIP_HEIGHT / 2f,
                    on ? Ui.ACCENT : Ui.BORDER_SOFT, 0.5f));
            if (on) {
                text.setTextColor(Ui.TEXT_INVERSE);
                text.setTypeface(Ui.inter(700));
            }
            chip.setFocusable(true);
            chip.setFocusableInTouchMode(false);
            chip.setClickable(true);
            Ui.hover(chip);
            chip.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                public void onFocusChange(View v, boolean hasFocus) {
                    ring.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
                    if (!on) {
                        chip.setBackground(Ui.shape(hasFocus ? Ui.FILL_HOVER : Ui.FILL_SOFT,
                                Ui.CHIP_HEIGHT / 2f, Ui.BORDER_SOFT, 0.5f));
                    }
                }
            });
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    onCategory(index);
                }
            });
            LinearLayout.LayoutParams params = Ui.lp(WRAP, Ui.px(Ui.CHIP_HEIGHT));
            params.rightMargin = Ui.px(4);
            seasonChips.addView(chip, params);
        }
    }

    // ------------------------------------------------------------------ episodes

    private void rebuild() {
        if (info == null) {
            return;
        }
        episodes.clear();
        rows.removeAllViews();
        String needle = Texts.fold(query);
        boolean search = needle.length() > 0;
        if (selected >= 0 && selected < info.seasons.size()) {
            Season season = info.seasons.get(selected);
            for (Episode e : info.episodesOf(season.number)) {
                if (search && !Texts.fold(e.title).contains(needle)) {
                    continue;
                }
                episodes.add(e);
                rows.addView(episodeRow(e), Ui.lp(MATCH, WRAP));
            }
        }
        if (episodes.isEmpty()) {
            TextView hint = Ui.text(home, search ? "Nenhum resultado para \"" + query + "\"."
                    : "Nenhum episódio nesta temporada.", 8f, Ui.TEXT_DIM, Ui.inter(400));
            hint.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams hintParams = Ui.lp(MATCH, Ui.px(40));
            rows.addView(hint, hintParams);
            showEmpty(null);
        }
    }

    /** One episode: number, title and details, play button and the saved progress. */
    private View episodeRow(final Episode episode) {
        final int index = episodes.size();
        final FrameLayout row = new FrameLayout(home);
        row.setPadding(Ui.px(ROW_PAD_X), Ui.px(ROW_PAD_Y), Ui.px(ROW_PAD_X), Ui.px(ROW_PAD_Y));
        final View ring = new View(home);
        ring.setBackground(Ui.ring(ROW_RADIUS + 1f, 1f));
        ring.setVisibility(View.GONE);
        FrameLayout.LayoutParams ringParams = new FrameLayout.LayoutParams(MATCH, MATCH);
        int m = Ui.px(1f);
        ringParams.setMargins(-m, -m, -m, -m);
        row.addView(ring, ringParams);

        LinearLayout line = Ui.row(home);
        line.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(line, new FrameLayout.LayoutParams(MATCH, WRAP));

        TextView number = Ui.text(home, episode.number > 0 ? String.valueOf(episode.number) : "",
                10f, Ui.TEXT_DIM, Ui.inter(300));
        number.setGravity(Gravity.CENTER);
        line.addView(number, Ui.lp(Ui.px(NUMBER_WIDTH), WRAP));

        LinearLayout texts = Ui.column(home);
        LinearLayout.LayoutParams textsParams = Ui.lp(0, WRAP, 1f);
        textsParams.leftMargin = Ui.px(8);
        line.addView(texts, textsParams);
        TextView title = Ui.text(home, episode.title == null ? "" : episode.title, 7.5f,
                Ui.TEXT, Ui.inter(600));
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(title, Ui.lp(MATCH, WRAP));
        StringBuilder sub = new StringBuilder();
        sub.append("T").append(episode.season).append(":E").append(episode.number);
        if (episode.duration != null && episode.duration.length() > 0) {
            sub.append(" • ").append(episode.duration);
        }
        TextView small = Ui.text(home, sub.toString(), 6.25f, Ui.TEXT_DIM, Ui.inter(400));
        small.setSingleLine(true);
        small.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(small, Ui.lp(MATCH, WRAP));

        FrameLayout play = new FrameLayout(home);
        ImageView glyph = new ImageView(home);
        glyph.setImageDrawable(new IconDrawable(IconDrawable.PLAY, Ui.TEXT, Ui.px(1.2f)));
        glyph.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        glyph.setPadding(Ui.px(5.5f), Ui.px(5.5f), Ui.px(5.5f), Ui.px(5.5f));
        play.addView(glyph, new FrameLayout.LayoutParams(MATCH, MATCH));
        play.setBackground(Ui.shape(0x00000000, PLAY_SIZE / 2f, 0x55FFFFFF, 0.5f));
        LinearLayout.LayoutParams playParams = Ui.lp(Ui.px(PLAY_SIZE), Ui.px(PLAY_SIZE));
        playParams.leftMargin = Ui.px(8);
        line.addView(play, playParams);

        // progress of the saved position, on the bottom edge of the row
        History.Entry entry = history.get(episode.id);
        float progress = Items.progressOf(entry);
        if (progress > 0f) {
            FrameLayout bar = new FrameLayout(home);
            bar.setBackground(Ui.shape(0x22FFFFFF, 1, 0, 0));
            View fill = new View(home);
            fill.setBackground(Ui.shape(Color.WHITE, 1, 0, 0));
            bar.addView(fill, new FrameLayout.LayoutParams(0, MATCH));
            FrameLayout.LayoutParams barParams = new FrameLayout.LayoutParams(MATCH, Ui.px(1),
                    Gravity.BOTTOM | Gravity.START);
            barParams.setMargins(Ui.px(ROW_PAD_X), 0, Ui.px(ROW_PAD_X), Ui.px(2.5f));
            row.addView(bar, barParams);
            bar.post(new Runnable() {
                public void run() {
                    View fillView = bar.getChildAt(0);
                    ViewGroup.LayoutParams params = fillView.getLayoutParams();
                    params.width = Math.round((bar.getWidth() - 2 * Ui.px(ROW_PAD_X))
                            * Math.min(1f, progress));
                    fillView.setLayoutParams(params);
                }
            });
        }

        row.setBackground(Ui.shape(0x00000000, ROW_RADIUS, 0, 0));
        row.setFocusable(true);
        row.setFocusableInTouchMode(false);
        row.setClickable(true);
        Ui.hover(row);
        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                ring.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
                row.setBackground(Ui.shape(hasFocus ? 0x14FFFFFF : 0x00000000, ROW_RADIUS, 0, 0));
                if (hasFocus) {
                    focusIndex = index;
                }
            }
        });
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                home.playEpisode(series, episode.id);
            }
        });
        return row;
    }

    /** Puts the focus back on the episode that had it (or on the first one). */
    private void focusRows() {
        rows.post(new Runnable() {
            public void run() {
                if (rows.getChildCount() == 0) {
                    return;
                }
                int index = Math.max(0, Math.min(focusIndex, rows.getChildCount() - 1));
                View child = rows.getChildAt(index);
                if (child != null && child.isFocusable() && !child.isFocused()) {
                    child.requestFocus();
                }
            }
        });
    }

    // ------------------------------------------------------------------ callbacks

    public void onCategory(int index) {
        if (info == null || index == selected || index < 0 || index >= info.seasons.size()) {
            return;
        }
        selected = index;
        focusIndex = 0;
        buildSeasons();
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
        focusIndex = 0;
        rebuild();
    }

    public void onClick(PosterItem item) {
        Episode episode = (Episode) item.ref;
        home.playEpisode(series, episode.id);
    }

    public void onLongClick(PosterItem item) {
        // episodes are not stored on their own: the whole series goes to the Watch List
        toggleWatchList();
    }

    private void toggleWatchList() {
        boolean added = watchList.toggle(WatchList.TYPE_SERIES, series.id);
        detail.setWatchList(added);
        toast(added ? "Série adicionada à Watch List" : "Série removida da Watch List");
    }
}
