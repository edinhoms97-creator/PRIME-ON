package com.primeon.app.ui;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.primeon.app.model.Category;
import com.primeon.app.model.Episode;
import com.primeon.app.model.History;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Season;
import com.primeon.app.model.Series;
import com.primeon.app.model.SeriesInfo;
import com.primeon.app.net.Repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Series detail: seasons in the left panel (same shell as the catalogue) and the episodes
 * of the selected season as cards in the grid.
 */
public class SeriesDetailPage extends Page implements CategoryPanel.Listener, PosterAdapter.OnClick {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final FrameLayout body;
    private final Series series;
    private final CategoryPanel sidebar;
    private final ContentHeader header;
    private final TextView meta;
    private final TextView plot;
    private final GridView grid;
    private final PosterAdapter adapter;
    private final String profileId;
    private final List<History.Entry> history = new ArrayList<History.Entry>();

    private SeriesInfo info;
    private boolean loading;
    private int selected;

    public SeriesDetailPage(HomeActivity home, Series series) {
        super(home);
        this.series = series;
        Profile p = Repository.get(home).profile();
        profileId = p == null ? "" : p.id;

        body = new FrameLayout(home);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout row = Ui.row(home);
        row.setGravity(Gravity.TOP);
        body.addView(row, new FrameLayout.LayoutParams(MATCH, MATCH));

        sidebar = new CategoryPanel(home, "TEMPORADAS", false, this);
        row.addView(sidebar, Ui.lp(Ui.px(CategoryPanel.WIDTH), MATCH));

        FrameLayout right = new FrameLayout(home);
        row.addView(right, Ui.lp(0, MATCH, 1f));
        right.addView(Backdrop.view(home), new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout content = Ui.column(home);
        right.addView(content, new FrameLayout.LayoutParams(MATCH, MATCH));

        header = new ContentHeader(home, "Séries", IconDrawable.SERIES, null);
        header.setMenuVisible(false);
        header.setTitle(series.name, false);
        content.addView(header, Ui.lp(MATCH, Ui.px(ContentHeader.HEIGHT)));

        LinearLayout card = Ui.column(home);
        card.setBackground(Ui.shape(Ui.GLASS, 3, 0, 0));
        card.setPadding(Ui.px(9), Ui.px(6), Ui.px(9), Ui.px(6));
        meta = Ui.label(home, "", 9, Ui.TEXT, true);
        Ui.ellipsize(meta, 1);
        card.addView(meta, Ui.lp(MATCH, WRAP));
        plot = Ui.label(home, "", 8.4f, Ui.TEXT_DIM, false);
        plot.setLineSpacing(0f, 1.05f);
        Ui.ellipsize(plot, 3);
        LinearLayout.LayoutParams plotParams = Ui.lp(MATCH, WRAP);
        plotParams.topMargin = Ui.px(3);
        card.addView(plot, plotParams);
        LinearLayout.LayoutParams cardParams = Ui.lp(MATCH, WRAP);
        cardParams.leftMargin = Ui.px(8);
        cardParams.rightMargin = Ui.px(7.5f);
        cardParams.bottomMargin = Ui.px(7);
        content.addView(card, cardParams);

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
    }

    protected FrameLayout body() {
        return body;
    }

    public void onShow() {
        if (info == null && !loading) {
            load();
        } else if (info != null) {
            // refresh the progress bars after the player
            history.clear();
            history.addAll(History.load(home, profileId));
            onCategory(selected);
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
                bind();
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

    private void bind() {
        String name = info.name.length() > 0 ? info.name : series.name;
        header.setTitle(name, false);
        StringBuilder metaText = new StringBuilder();
        if (info.year.length() > 0) {
            metaText.append(info.year);
        }
        if (info.rating.length() > 0) {
            if (metaText.length() > 0) {
                metaText.append("  •  ");
            }
            metaText.append("Nota ").append(info.rating);
        }
        if (info.genre.length() > 0) {
            if (metaText.length() > 0) {
                metaText.append("  •  ");
            }
            metaText.append(info.genre);
        }
        meta.setText(metaText.toString());
        meta.setVisibility(metaText.length() > 0 ? View.VISIBLE : View.GONE);
        String description = info.plot.length() > 0 ? info.plot : series.plot;
        plot.setText(description);
        plot.setVisibility(description.length() > 0 ? View.VISIBLE : View.GONE);

        history.clear();
        history.addAll(History.load(home, profileId));

        List<Category> seasons = new ArrayList<Category>();
        for (Season s : info.seasons) {
            Category c = new Category(String.valueOf(s.number),
                    s.name.length() > 0 ? s.name : "Temporada " + s.number);
            c.count = info.episodesOf(s.number).size();
            seasons.add(c);
        }
        sidebar.setCategories(seasons);
    }

    public void onCategory(int index) {
        selected = index;
        sidebar.setSelected(index);
        Category c = sidebar.category(index);
        int seasonNumber = 0;
        if (c != null) {
            try {
                seasonNumber = Integer.parseInt(c.id);
            } catch (NumberFormatException ignored) {
                seasonNumber = 0;
            }
        }
        List<PosterItem> items = new ArrayList<PosterItem>();
        if (info != null) {
            for (Episode e : info.episodesOf(seasonNumber)) {
                String label = e.number > 0
                        ? String.format(Locale.US, "S%02dE%02d", e.season, e.number) + " • " + e.title
                        : e.title;
                PosterItem item = new PosterItem(PosterItem.KIND_EPISODE, label, e.cover, "", e);
                History.Entry entry = History.find(history, "e", e.id);
                item.progress = entry == null ? -1f : entry.progress();
                items.add(item);
            }
        }
        adapter.setItems(items);
        Ui.focusFirst(grid);
    }

    public void onBackPressed() {
        home.closeDetail();
    }

    public void onClosePressed() {
        home.closeDetail();
    }

    public boolean onBack() {
        home.closeDetail();
        return true;
    }

    public void onClick(PosterItem item) {
        Episode e = (Episode) item.ref;
        home.play(Collections.singletonList(home.episodeMedia(series, e)), 0);
    }

    public void onLongClick(PosterItem item) {
    }
}
