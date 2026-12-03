package com.primeon.app.ui;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.media3.common.MimeTypes;

import com.primeon.app.App;
import com.primeon.app.model.Category;
import com.primeon.app.model.Favorites;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Series;
import com.primeon.app.model.Stream;
import com.primeon.app.net.Repository;
import com.primeon.app.util.Texts;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Live TV (sidebar with categories + channel grid, always visible), Movies and Series
 * (full grid with the "Filmes; Séries" button first; the button opens the folder view with
 * the categories on the left and the titles on the right).
 */
public class BrowsePage extends Page implements CategoryPanel.Listener, PosterAdapter.OnClick {

    public static final int MODE_LIVE = 0;
    public static final int MODE_MOVIES = 1;
    public static final int MODE_SERIES = 2;

    private static final int SIDEBAR_WIDTH = 168;
    private static final String CAT_ALL = "";
    private static final String CAT_FAV = "fav";
    private static final String FOLDER_BUTTON_LABEL = "Filmes; Séries";

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final int mode;
    private final FrameLayout body;
    private final CategoryPanel sidebar;
    private final TextView title;
    private final TextView count;
    private final TextView folderButton;
    private final EditText filter;
    private final GridView grid;
    private final PosterAdapter adapter;

    private final List<Category> categories = new ArrayList<Category>();
    private final List<Category> serverCategoryCache = new ArrayList<Category>();
    private final List<Stream> streams = new ArrayList<Stream>();
    private final List<Series> series = new ArrayList<Series>();

    private Favorites favorites;
    private String profileId = "";
    private boolean loaded;
    private boolean loading;
    private boolean sidebarVisible;
    private int pending;
    private String itemError;
    private String categoryError;
    private int selected;
    private String query = "";

    public BrowsePage(HomeActivity home, int mode) {
        super(home);
        this.mode = mode;
        this.sidebarVisible = mode == MODE_LIVE;

        body = new FrameLayout(home);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout row = Ui.row(home);
        row.setGravity(Gravity.TOP);
        body.addView(row, new FrameLayout.LayoutParams(MATCH, MATCH));

        String sidebarTitle = mode == MODE_LIVE ? "TV AO VIVO"
                : (mode == MODE_MOVIES ? "FILMES" : "SÉRIES");
        sidebar = new CategoryPanel(home, sidebarTitle, true, this);
        row.addView(sidebar, Ui.lp(Ui.px(SIDEBAR_WIDTH), MATCH));

        LinearLayout content = Ui.column(home);
        row.addView(content, Ui.lp(0, MATCH, 1f));

        LinearLayout header = Ui.row(home);
        header.setLayoutParams(Ui.lp(MATCH, Ui.px(40)));
        header.setPadding(Ui.px(12), 0, Ui.px(12), 0);
        title = Ui.label(home, "", 14, Ui.TEXT, true);
        Ui.ellipsize(title, 1);
        header.addView(title, Ui.lp(0, WRAP, 1f));
        count = Ui.label(home, "", 12, Ui.TEXT_DIM, false);
        LinearLayout.LayoutParams countParams = Ui.lp(WRAP, WRAP);
        countParams.rightMargin = Ui.px(8);
        header.addView(count, countParams);
        folderButton = Ui.button(home, "PASTAS", Ui.ACCENT, new View.OnClickListener() {
            public void onClick(View v) {
                openFolders();
            }
        });
        header.addView(folderButton, Ui.lp(WRAP, WRAP));
        content.addView(header);

        LinearLayout searchRow = Ui.row(home);
        searchRow.setBackground(Ui.shape(Ui.FIELD, 6, 0, 0));
        LinearLayout.LayoutParams searchParams = Ui.lp(MATCH, Ui.px(34));
        Ui.margins(searchParams, 12, 0, 12, 6);
        searchRow.setLayoutParams(searchParams);
        ImageView searchIcon = new ImageView(home);
        searchIcon.setImageDrawable(new IconDrawable(IconDrawable.SEARCH, Ui.TEXT_DIM, Ui.px(1.6f)));
        LinearLayout.LayoutParams iconParams = Ui.lp(Ui.px(30), Ui.px(30));
        iconParams.leftMargin = Ui.px(4);
        searchRow.addView(searchIcon, iconParams);
        filter = new EditText(home);
        filter.setHint("Pesquisar título");
        filter.setHintTextColor(Ui.TEXT_FAINT);
        filter.setTextColor(Ui.TEXT);
        filter.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(12));
        filter.setSingleLine(true);
        filter.setBackgroundColor(0x00000000);
        filter.setPadding(0, 0, Ui.px(8), 0);
        filter.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            public void afterTextChanged(Editable s) {
                query = s == null ? "" : s.toString();
                rebuild();
            }
        });
        searchRow.addView(filter, Ui.lp(0, MATCH, 1f));
        content.addView(searchRow);

        adapter = new PosterAdapter(home, this);
        grid = new GridView(home);
        grid.setAdapter(adapter);
        grid.setSelector(new ColorDrawable(0x00000000));
        grid.setVerticalSpacing(Ui.px(8));
        grid.setHorizontalSpacing(Ui.px(8));
        grid.setPadding(Ui.px(12), 0, Ui.px(12), Ui.px(12));
        grid.setClipToPadding(false);
        grid.setFocusable(false);
        grid.setFocusableInTouchMode(false);
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= adapter.getCount()) {
                    return false;
                }
                PosterItem item = adapter.items().get(position);
                if (item.kind == PosterItem.KIND_BUTTON) {
                    return false;
                }
                toggleFavorite(item);
                return true;
            }
        });
        content.addView(grid, Ui.lp(MATCH, 0, 1f));

        applySidebar();
    }

    protected FrameLayout body() {
        return body;
    }

    private void applySidebar() {
        sidebar.setVisibility(sidebarVisible ? View.VISIBLE : View.GONE);
        folderButton.setVisibility(!sidebarVisible && mode != MODE_LIVE ? View.VISIBLE : View.GONE);
        int width = 640 - (sidebarVisible ? SIDEBAR_WIDTH : 0) - 24;
        int minCard = mode == MODE_LIVE ? 92 : 76;
        grid.setNumColumns(Math.max(2, width / minCard));
    }

    // ------------------------------------------------------------------ lifecycle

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
        streams.clear();
        series.clear();
        categories.clear();
        adapter.setItems(null);
        bindProfile();
    }

    private void bindProfile() {
        Profile p = Repository.get(home).profile();
        String id = p == null ? "" : p.id;
        if (!id.equals(profileId) || favorites == null) {
            profileId = id;
            favorites = new Favorites(home, id);
            loaded = false;
            streams.clear();
            series.clear();
            categories.clear();
            adapter.setItems(null);
        }
    }

    private void load() {
        loading = true;
        setLoading(true);
        final Repository repo = Repository.get(home);
        pending = 2;
        itemError = null;
        categoryError = null;

        Call<List<Category>> categoryCall = new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                serverCategoryCache.clear();
                serverCategoryCache.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                categoryError = message;
                pending--;
                done();
            }
        };
        Call<List<Stream>> streamCall = new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                streams.clear();
                streams.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                itemError = message;
                pending--;
                done();
            }
        };
        Call<List<Series>> seriesCall = new Call<List<Series>>() {
            public void onResult(List<Series> result) {
                series.clear();
                series.addAll(result);
                pending--;
                done();
            }

            public void onError(String message) {
                itemError = message;
                pending--;
                done();
            }
        };

        if (mode == MODE_LIVE) {
            repo.liveCategories(categoryCall);
            repo.liveStreams(streamCall);
        } else if (mode == MODE_MOVIES) {
            repo.vodCategories(categoryCall);
            repo.vodStreams(streamCall);
        } else {
            repo.seriesCategories(categoryCall);
            repo.series(seriesCall);
        }
    }

    private void done() {
        if (pending > 0) {
            return;
        }
        loading = false;
        if (itemError != null) {
            setError(itemError, new View.OnClickListener() {
                public void onClick(View v) {
                    load();
                }
            });
            return;
        }
        loaded = true;
        clearStatus();
        buildCategories();
    }

    private void buildCategories() {
        Map<String, Integer> counts = new HashMap<String, Integer>();
        if (mode == MODE_SERIES) {
            for (Series s : series) {
                increment(counts, s.categoryId);
            }
        } else {
            for (Stream s : streams) {
                increment(counts, s.categoryId);
            }
        }

        categories.clear();
        Category all = new Category(CAT_ALL, mode == MODE_LIVE ? "TODOS OS CANAIS"
                : (mode == MODE_MOVIES ? "TODOS OS FILMES" : "TODAS AS SÉRIES"));
        all.count = mode == MODE_SERIES ? series.size() : streams.size();
        categories.add(all);
        Category fav = new Category(CAT_FAV, "FAVORITOS");
        fav.count = countFavorites();
        categories.add(fav);

        List<Category> rest = new ArrayList<Category>();
        for (Category c : serverCategories()) {
            Integer n = counts.get(c.id);
            c.count = n == null ? 0 : n;
            rest.add(c);
        }
        Collections.sort(rest, new Comparator<Category>() {
            public int compare(Category a, Category b) {
                return Texts.fold(a.name).compareTo(Texts.fold(b.name));
            }
        });
        categories.addAll(rest);
        sidebar.setCategories(categories);
    }

    private List<Category> serverCategories() {
        return serverCategoryCache;
    }

    private static void increment(Map<String, Integer> counts, String key) {
        Integer current = counts.get(key);
        counts.put(key, current == null ? 1 : current + 1);
    }

    private int countFavorites() {
        int n = 0;
        if (mode == MODE_SERIES) {
            for (Series s : series) {
                if (favorites.has(Favorites.key("s", s.id))) {
                    n++;
                }
            }
        } else {
            String type = mode == MODE_LIVE ? "l" : "m";
            for (Stream s : streams) {
                if (favorites.has(Favorites.key(type, s.id))) {
                    n++;
                }
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ sidebar

    public void onCategory(int index) {
        selected = index;
        sidebar.setSelected(index);
        rebuild();
    }

    public void onBackPressed() {
        closeFolders();
    }

    public void onClosePressed() {
        if (mode == MODE_LIVE) {
            Ui.focusFirst(grid);
        } else {
            closeFolders();
        }
    }

    public boolean onBack() {
        if (sidebarVisible && mode != MODE_LIVE) {
            closeFolders();
            return true;
        }
        return false;
    }

    private void openFolders() {
        sidebarVisible = true;
        applySidebar();
        rebuild();
        sidebar.focusList();
    }

    private void closeFolders() {
        if (mode == MODE_LIVE || !sidebarVisible) {
            return;
        }
        sidebarVisible = false;
        sidebar.clearSearch();
        applySidebar();
        rebuild();
        Ui.focusFirst(grid);
    }

    // ------------------------------------------------------------------ grid

    private boolean matches(String categoryId, String type, int id, String wanted) {
        if (CAT_ALL.equals(wanted)) {
            return true;
        }
        if (CAT_FAV.equals(wanted)) {
            return favorites.has(Favorites.key(type, id));
        }
        return wanted.equals(categoryId);
    }

    private void rebuild() {
        if (!loaded) {
            return;
        }
        Category category = sidebar.category(selected);
        String wanted = category == null ? CAT_ALL : category.id;
        List<PosterItem> items = new ArrayList<PosterItem>();
        if (mode == MODE_SERIES) {
            for (Series s : series) {
                if (!matches(s.categoryId, "s", s.id, wanted) || !Texts.contains(s.name, query)) {
                    continue;
                }
                items.add(new PosterItem(PosterItem.KIND_SERIES, s.name, s.cover, s.rating,
                        tagOf("s", s.id), s));
            }
        } else {
            String type = mode == MODE_LIVE ? "l" : "m";
            int kind = mode == MODE_LIVE ? PosterItem.KIND_CHANNEL : PosterItem.KIND_MOVIE;
            for (Stream s : streams) {
                if (!matches(s.categoryId, type, s.id, wanted) || !Texts.contains(s.name, query)) {
                    continue;
                }
                items.add(new PosterItem(kind, s.name, s.icon, s.rating, tagOf(type, s.id), s));
            }
        }
        if (mode != MODE_LIVE && !sidebarVisible) {
            items.add(0, new PosterItem(PosterItem.KIND_BUTTON, FOLDER_BUTTON_LABEL, "", "", "", null));
        }
        adapter.setItems(items);
        title.setText(category == null ? "" : category.name);
        count.setText(String.valueOf(items.size()));
        Ui.focusFirst(grid);
    }

    private String tagOf(String type, int id) {
        return favorites.has(Favorites.key(type, id)) ? "FAV" : "";
    }

    private void toggleFavorite(PosterItem item) {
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
        boolean added = favorites.toggle(Favorites.key(type, id));
        toast(added ? "Adicionado aos favoritos" : "Removido dos favoritos");
        if (categories.size() > 1) {
            categories.get(1).count = countFavorites();
            sidebar.updateCategories(categories);
            sidebar.setSelected(selected);
        }
        rebuild();
    }

    public void onClick(PosterItem item) {
        if (item.kind == PosterItem.KIND_BUTTON) {
            openFolders();
            return;
        }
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
