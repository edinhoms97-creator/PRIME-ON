package com.primeon.app.ui;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.media3.common.MimeTypes;

import com.primeon.app.App;
import com.primeon.app.model.Category;
import com.primeon.app.model.Episode;
import com.primeon.app.model.Series;
import com.primeon.app.model.SeriesInfo;
import com.primeon.app.net.Repository;

import java.util.ArrayList;
import java.util.List;

/** Seasons ("pastas") on the left, episodes of the chosen season on the right. */
public class SeriesDetailPage extends Page implements CategoryPanel.Listener, EpisodeAdapter.OnClick {

    private static final int SIDEBAR_WIDTH = 168;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final FrameLayout body;
    private final Series series;
    private final CategoryPanel sidebar;
    private final TextView title;
    private final TextView meta;
    private final TextView plot;
    private final ListView list;
    private final EpisodeAdapter adapter;
    private final String profileId;

    private SeriesInfo info;
    private boolean loading;
    private int selected;

    public SeriesDetailPage(HomeActivity home, Series series) {
        super(home);
        this.series = series;
        com.primeon.app.model.Profile p = Repository.get(home).profile();
        profileId = p == null ? "" : p.id;

        body = new FrameLayout(home);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout row = Ui.row(home);
        row.setGravity(Gravity.TOP);
        body.addView(row, new FrameLayout.LayoutParams(MATCH, MATCH));

        sidebar = new CategoryPanel(home, "TEMPORADAS", false, this);
        row.addView(sidebar, Ui.lp(Ui.px(SIDEBAR_WIDTH), MATCH));

        LinearLayout content = Ui.column(home);
        content.setPadding(Ui.px(12), 0, Ui.px(12), Ui.px(10));
        row.addView(content, Ui.lp(0, MATCH, 1f));

        title = Ui.label(home, series.name, 15, Ui.TEXT, true);
        Ui.ellipsize(title, 1);
        content.addView(title, Ui.lp(MATCH, WRAP));

        meta = Ui.label(home, "", 11, Ui.TEXT_DIM, false);
        Ui.ellipsize(meta, 1);
        content.addView(meta, Ui.lp(MATCH, WRAP));

        plot = Ui.label(home, "", 11, Ui.TEXT_DIM, false);
        plot.setLineSpacing(Ui.px(2), 1f);
        Ui.ellipsize(plot, 3);
        LinearLayout.LayoutParams plotParams = Ui.lp(MATCH, WRAP);
        plotParams.bottomMargin = Ui.px(8);
        content.addView(plot, plotParams);

        adapter = new EpisodeAdapter(home, this);
        list = new ListView(home);
        list.setAdapter(adapter);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setSelector(new android.graphics.drawable.ColorDrawable(0x00000000));
        list.setItemsCanFocus(true);
        list.setFocusable(false);
        list.setFocusableInTouchMode(false);
        list.setVerticalScrollBarEnabled(false);
        content.addView(list, Ui.lp(MATCH, 0, 1f));
    }

    protected FrameLayout body() {
        return body;
    }

    public void onShow() {
        if (info == null && !loading) {
            load();
        } else if (info != null) {
            Ui.focusFirst(list);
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
        title.setText(name);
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
        String description = info.plot.length() > 0 ? info.plot : series.plot;
        plot.setText(description);
        plot.setVisibility(description.length() > 0 ? View.VISIBLE : View.GONE);

        List<Category> seasons = new ArrayList<Category>();
        for (com.primeon.app.model.Season s : info.seasons) {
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
        adapter.setItems(info == null ? null : info.episodesOf(seasonNumber));
        Ui.focusFirst(list);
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

    public void onClick(Episode episode) {
        String ext = episode.extension.length() == 0 ? "mp4" : episode.extension.toLowerCase();
        String mime = "m3u8".equals(ext) ? MimeTypes.APPLICATION_M3U8 : null;
        String key = App.KEY_RESUME_PREFIX + profileId + ":e:" + episode.id;
        String label = series.name + "  •  " + episode.title;
        Repository repo = Repository.get(home);
        home.play(repo.api().episodeUrl(episode.id, ext), label, mime, key, false);
    }
}
