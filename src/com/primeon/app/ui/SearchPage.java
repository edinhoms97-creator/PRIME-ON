package com.primeon.app.ui;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.media3.common.MimeTypes;

import com.primeon.app.App;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Series;
import com.primeon.app.model.Stream;
import com.primeon.app.net.Repository;
import com.primeon.app.util.Texts;

import java.util.ArrayList;
import java.util.List;

/** Global search across movies, series and live channels. */
public class SearchPage extends Page implements PosterAdapter.OnClick {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int MAX_RESULTS = 400;

    private static final int FILTER_ALL = 0;
    private static final int FILTER_MOVIES = 1;
    private static final int FILTER_SERIES = 2;
    private static final int FILTER_CHANNELS = 3;
    private static final String[] FILTER_LABELS = {"TODOS", "FILMES", "SÉRIES", "CANAIS"};

    private final FrameLayout body;
    private final FrameLayout gridFrame;
    private final EditText input;
    private final TextView[] chips = new TextView[FILTER_LABELS.length];
    private final TextView summary;
    private final GridView grid;
    private final PosterAdapter adapter;

    private final List<Stream> live = new ArrayList<Stream>();
    private final List<Stream> movies = new ArrayList<Stream>();
    private final List<Series> series = new ArrayList<Series>();

    private String profileId = "";
    private boolean loaded;
    private boolean loading;
    private int filter = FILTER_ALL;
    private String query = "";

    public SearchPage(HomeActivity home) {
        super(home);

        body = new FrameLayout(home);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout column = Ui.column(home);
        body.addView(column, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout searchRow = Ui.row(home);
        searchRow.setBackground(Ui.shape(Ui.FIELD, 6, 0, 0));
        LinearLayout.LayoutParams searchParams = Ui.lp(MATCH, Ui.px(38));
        Ui.margins(searchParams, 12, 6, 12, 6);
        searchRow.setLayoutParams(searchParams);
        ImageView icon = new ImageView(home);
        icon.setImageDrawable(new IconDrawable(IconDrawable.SEARCH, Ui.TEXT_DIM, Ui.px(1.8f)));
        LinearLayout.LayoutParams iconParams = Ui.lp(Ui.px(34), Ui.px(34));
        iconParams.leftMargin = Ui.px(4);
        searchRow.addView(icon, iconParams);
        input = new EditText(home);
        input.setHint("Buscar em tudo: filmes, séries e canais");
        input.setHintTextColor(Ui.TEXT_FAINT);
        input.setTextColor(Ui.TEXT);
        input.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(13));
        input.setSingleLine(true);
        input.setBackgroundColor(0x00000000);
        input.setPadding(0, 0, Ui.px(8), 0);
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            public void afterTextChanged(Editable s) {
                query = s == null ? "" : s.toString();
                rebuild();
            }
        });
        searchRow.addView(input, Ui.lp(0, MATCH, 1f));
        column.addView(searchRow);

        LinearLayout chipRow = Ui.row(home);
        LinearLayout.LayoutParams chipRowParams = Ui.lp(MATCH, Ui.px(34));
        Ui.margins(chipRowParams, 12, 0, 12, 6);
        chipRow.setLayoutParams(chipRowParams);
        for (int i = 0; i < FILTER_LABELS.length; i++) {
            final int index = i;
            TextView chip = Ui.label(home, FILTER_LABELS[i], 11, Ui.TEXT, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(Ui.px(12), Ui.px(6), Ui.px(12), Ui.px(6));
            chip.setBackground(Ui.navBackground());
            chip.setFocusable(true);
            chip.setFocusableInTouchMode(false);
            chip.setClickable(true);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    filter = index;
                    updateChips();
                    rebuild();
                }
            });
            LinearLayout.LayoutParams chipParams = Ui.lp(WRAP, WRAP);
            chipParams.rightMargin = Ui.px(6);
            chipRow.addView(chip, chipParams);
            chips[i] = chip;
        }
        summary = Ui.label(home, "", 11, Ui.TEXT_DIM, false);
        Ui.ellipsize(summary, 1);
        LinearLayout.LayoutParams summaryParams = Ui.lp(0, WRAP, 1f);
        summaryParams.leftMargin = Ui.px(6);
        chipRow.addView(summary, summaryParams);
        column.addView(chipRow);
        updateChips();

        adapter = new PosterAdapter(home, this);
        grid = new GridView(home);
        grid.setAdapter(adapter);
        grid.setNumColumns(8);
        grid.setSelector(new ColorDrawable(0x00000000));
        grid.setVerticalSpacing(Ui.px(8));
        grid.setHorizontalSpacing(Ui.px(8));
        grid.setPadding(Ui.px(12), 0, Ui.px(12), Ui.px(12));
        grid.setClipToPadding(false);
        grid.setFocusable(false);
        grid.setFocusableInTouchMode(false);
        gridFrame = new FrameLayout(home);
        column.addView(gridFrame, Ui.lp(MATCH, 0, 1f));
        gridFrame.addView(grid, new FrameLayout.LayoutParams(MATCH, MATCH));
    }

    /** The status overlay only covers the results, so the search field stays usable. */
    protected FrameLayout body() {
        return gridFrame;
    }

    private void updateChips() {
        for (int i = 0; i < chips.length; i++) {
            chips[i].setSelected(i == filter);
            chips[i].setTextColor(i == filter ? Color.WHITE : Ui.TEXT_DIM);
        }
    }

    public void onShow() {
        bindProfile();
        if (!loaded && !loading) {
            load();
        } else if (loaded) {
            rebuild();
        }
    }

    public void onProfileChanged() {
        loaded = false;
        loading = false;
        live.clear();
        movies.clear();
        series.clear();
        adapter.setItems(null);
        bindProfile();
    }

    private void bindProfile() {
        Profile p = Repository.get(home).profile();
        String id = p == null ? "" : p.id;
        if (!id.equals(profileId)) {
            profileId = id;
            loaded = false;
            live.clear();
            movies.clear();
            series.clear();
            adapter.setItems(null);
        }
    }

    private void load() {
        loading = true;
        setLoading(true);
        final Repository repo = Repository.get(home);
        final int[] pending = new int[]{3};
        final String[] firstError = new String[1];

        Call<List<Stream>> liveCall = new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                live.clear();
                live.addAll(result);
                done(pending, firstError);
            }

            public void onError(String message) {
                note(firstError, message);
                done(pending, firstError);
            }
        };
        Call<List<Stream>> movieCall = new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                movies.clear();
                movies.addAll(result);
                done(pending, firstError);
            }

            public void onError(String message) {
                note(firstError, message);
                done(pending, firstError);
            }
        };
        Call<List<Series>> seriesCall = new Call<List<Series>>() {
            public void onResult(List<Series> result) {
                series.clear();
                series.addAll(result);
                done(pending, firstError);
            }

            public void onError(String message) {
                note(firstError, message);
                done(pending, firstError);
            }
        };

        repo.liveStreams(liveCall);
        repo.vodStreams(movieCall);
        repo.series(seriesCall);
    }

    private static void note(String[] firstError, String message) {
        if (firstError[0] == null) {
            firstError[0] = message;
        }
    }

    private void done(int[] pending, String[] firstError) {
        pending[0]--;
        if (pending[0] > 0) {
            return;
        }
        loading = false;
        loaded = true;
        clearStatus();
        if (firstError[0] != null) {
            toast(firstError[0]);
        }
        rebuild();
    }

    private void rebuild() {
        if (!loaded) {
            return;
        }
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.length() == 0) {
            adapter.setItems(null);
            summary.setText("");
            setMessage("Digite o nome de um filme, série ou canal para pesquisar.");
            return;
        }
        clearStatus();
        List<PosterItem> items = new ArrayList<PosterItem>();
        if (filter == FILTER_ALL || filter == FILTER_MOVIES) {
            for (Stream s : movies) {
                if (items.size() >= MAX_RESULTS) {
                    break;
                }
                if (Texts.contains(s.name, trimmed)) {
                    items.add(new PosterItem(PosterItem.KIND_MOVIE, s.name, s.icon, s.rating, "FILME", s));
                }
            }
        }
        if (filter == FILTER_ALL || filter == FILTER_SERIES) {
            for (Series s : series) {
                if (items.size() >= MAX_RESULTS) {
                    break;
                }
                if (Texts.contains(s.name, trimmed)) {
                    items.add(new PosterItem(PosterItem.KIND_SERIES, s.name, s.cover, s.rating, "SÉRIE", s));
                }
            }
        }
        if (filter == FILTER_ALL || filter == FILTER_CHANNELS) {
            for (Stream s : live) {
                if (items.size() >= MAX_RESULTS) {
                    break;
                }
                if (Texts.contains(s.name, trimmed)) {
                    items.add(new PosterItem(PosterItem.KIND_CHANNEL, s.name, s.icon, "", "CANAL", s));
                }
            }
        }
        adapter.setItems(items);
        summary.setText(items.size() + (items.size() == 1 ? " resultado" : " resultados"));
        if (items.isEmpty()) {
            setMessage("Nenhum resultado para \"" + trimmed + "\".");
        }
        Ui.focusFirst(grid);
    }

    public void onClick(PosterItem item) {
        Repository repo = Repository.get(home);
        if (item.kind == PosterItem.KIND_SERIES) {
            home.openSeries((Series) item.ref);
        } else if (item.kind == PosterItem.KIND_CHANNEL) {
            Stream s = (Stream) item.ref;
            home.play(repo.api().liveUrl(s.id, s.extension), s.name, MimeTypes.VIDEO_MP2T, null, true);
        } else {
            Stream s = (Stream) item.ref;
            String ext = s.extension.length() == 0 ? "mp4" : s.extension.toLowerCase();
            String mime = "m3u8".equals(ext) ? MimeTypes.APPLICATION_M3U8 : null;
            String key = App.KEY_RESUME_PREFIX + profileId + ":m:" + s.id;
            home.play(repo.api().vodUrl(s.id, ext), s.name, mime, key, false);
        }
    }
}
