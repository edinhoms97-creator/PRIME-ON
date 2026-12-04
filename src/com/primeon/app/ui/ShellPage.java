package com.primeon.app.ui;

import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.primeon.app.model.Category;

import java.util.ArrayList;
import java.util.List;

/**
 * Common shell of the catalogue screens: the top bar, the category column on the left and,
 * on the right, the content strip over the grid.
 * <p>
 * The layout is chosen by {@link #STYLE_TV}, {@link #STYLE_MOVIES} or {@link #STYLE_SERIES}:
 * the number of columns and the gaps between the cards follow the reference theme (5, 4 and
 * 5 columns; 8 and 9 design units).
 * <p>
 * Screens without categories (Novos &amp; Recentes, Watch List, Busca) call {@link #useTabs}
 * instead: the column is replaced by a row of tabs above a full-width grid, under the large
 * page title. The tabs mirror the rows of the hidden column, so the screens keep driving
 * the same selection.
 */
public abstract class ShellPage extends Page implements CategoryPanel.Listener,
        ContentHeader.Listener, TopBar.Listener, PosterAdapter.OnClick {

    public static final int STYLE_TV = 0;
    public static final int STYLE_MOVIES = 1;
    public static final int STYLE_SERIES = 2;

    /** Width of the grid beside the category column (design units). */
    public static final float CONTENT_WIDTH =
            640f - 2f * Ui.PAGE_PAD - Ui.SIDE_WIDTH - Ui.SIDE_GAP;
    /** Width of the grid of the full-width pages. */
    public static final float FULL_WIDTH = 640f - 2f * Ui.PAGE_PAD;

    private static final int[] COLUMNS = {5, 4, 5};
    private static final float[] GRID_GAP = {8f, 9f, 9f};

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    protected final FrameLayout body;
    protected final TopBar topBar;
    protected final CategoryPanel sidebar;
    protected ContentHeader header;
    protected final FrameLayout right;
    protected final LinearLayout content;
    protected final TextView empty;

    private final LinearLayout tabs = new LinearLayout(home);
    private final List<Tab> tabViews = new ArrayList<Tab>();
    private String tabsSignature = "";
    private boolean tabsMode;
    private boolean tabCounts;

    private int style;
    private View statusView;
    private GridView grid;
    private PosterAdapter adapter;
    private boolean sidebarVisible = true;

    public ShellPage(HomeActivity home, int section, int style, boolean categorySearch) {
        super(home);
        this.style = style;
        body = new FrameLayout(home);
        body.setBackgroundColor(Ui.BG);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout column = Ui.column(home);
        body.addView(column, new FrameLayout.LayoutParams(MATCH, MATCH));

        topBar = new TopBar(home, this, TopBar.STYLE_INNER);
        topBar.setActive(section);
        column.addView(topBar, Ui.lp(MATCH, Ui.px(TopBar.HEIGHT)));

        LinearLayout row = Ui.row(home);
        row.setGravity(Gravity.TOP);
        LinearLayout.LayoutParams rowParams = Ui.lp(MATCH, 0, 1f);
        rowParams.topMargin = Ui.px(Ui.PAGE_TOP - Ui.HEADER_HEIGHT);
        column.addView(row, rowParams);

        sidebar = new CategoryPanel(home, panelStyle(style), categorySearch, this);
        sidebar.setOnChanged(new Runnable() {
            public void run() {
                refreshTabs();
            }
        });
        row.addView(sidebar, Ui.lp(Ui.px(CategoryPanel.MARGIN_LEFT + CategoryPanel.WIDTH), WRAP));

        right = new FrameLayout(home);
        right.setClipChildren(false);
        right.setBackgroundColor(Ui.BG);
        row.addView(right, Ui.lp(0, MATCH, 1f));

        content = Ui.column(home);
        content.setClipChildren(false);
        // gap between the category column and the grid, page padding on the right
        content.setPadding(Ui.px(Ui.SIDE_GAP), 0, Ui.px(Ui.PAGE_PAD), 0);
        right.addView(content, new FrameLayout.LayoutParams(MATCH, MATCH));

        header = new ContentHeader(home, this, false);
        content.addView(header, Ui.lp(MATCH, Ui.px(ContentHeader.HEIGHT)));

        empty = Ui.label(home, "", 8f, Ui.TEXT_DIM, false);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(Ui.px(20), 0, Ui.px(20), 0);
        empty.setVisibility(View.GONE);
        right.addView(empty, new FrameLayout.LayoutParams(MATCH, MATCH));
    }

    private static int panelStyle(int style) {
        return style == STYLE_TV ? CategoryAdapter.STYLE_TV
                : (style == STYLE_MOVIES ? CategoryAdapter.STYLE_MOVIES : CategoryAdapter.STYLE_SERIES);
    }

    protected int style() {
        return style;
    }

    /**
     * Re-lays out the grid for another layout (Filmes: 4 columns, Séries: 5 columns). The
     * column keeps the layout the screen was created with.
     */
    protected void applyStyle(int newStyle) {
        if (newStyle == style || grid == null) {
            return;
        }
        style = newStyle;
        grid.setNumColumns(COLUMNS[style]);
        grid.setHorizontalSpacing(Ui.px(GRID_GAP[style]));
        grid.setVerticalSpacing(Ui.px(GRID_GAP[style]));
        applyColumns();
    }

    protected FrameLayout body() {
        return body;
    }

    // ------------------------------------------------------------------ tabs

    /**
     * Replaces the category column by a row of tabs under a large page title; the grid then
     * spans the whole page. Call before {@link #setupGrid()}.
     *
     * @param counts true to show the number of items in every tab ("Filmes (12)")
     */
    protected void useTabs(boolean counts) {
        useFullWidth();
        tabsMode = true;
        tabCounts = counts;

        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setGravity(Gravity.CENTER_VERTICAL);
        HorizontalScrollView scroll = new HorizontalScrollView(home);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFocusable(false);
        scroll.setClipToPadding(false);
        scroll.addView(tabs, new FrameLayout.LayoutParams(WRAP, WRAP));
        LinearLayout.LayoutParams tabsParams = Ui.lp(MATCH, Ui.px(Ui.CHIP_HEIGHT));
        tabsParams.bottomMargin = Ui.px(9);
        content.addView(scroll, tabsParams);
        applyColumns();
    }

    /**
     * Hides the category column: the content spans the whole page under the large page
     * title. Screens that lay out the content themselves (the series detail) use this
     * instead of {@link #useTabs}.
     */
    protected void useFullWidth() {
        sidebarVisible = false;
        sidebar.setVisibility(View.GONE);
        content.setPadding(Ui.px(Ui.PAGE_PAD), 0, Ui.px(Ui.PAGE_PAD), 0);
        content.removeView(header);
        header = new ContentHeader(home, this, true);
        content.addView(header, Ui.lp(MATCH, Ui.px(ContentHeader.PAGE_HEIGHT)));
        applyColumns();
    }

    /** Rebuilds the tabs when the categories change, otherwise only moves the selection. */
    private void refreshTabs() {
        if (!tabsMode) {
            return;
        }
        int n = sidebar.count();
        int selected = sidebar.selected();
        StringBuilder signature = new StringBuilder();
        for (int i = 0; i < n; i++) {
            Category c = sidebar.category(i);
            signature.append(c == null ? "" : c.name).append('|')
                    .append(tabCounts && c != null ? c.count : 0).append(';');
        }
        if (!signature.toString().equals(tabsSignature)) {
            tabsSignature = signature.toString();
            tabs.removeAllViews();
            tabViews.clear();
            for (int i = 0; i < n; i++) {
                final int index = i;
                Category c = sidebar.category(i);
                String label = sentence(c == null ? "" : c.name);
                if (tabCounts && c != null) {
                    label += " (" + c.count + ")";
                }
                Tab tab = new Tab(home, label, i == selected);
                tab.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        onCategory(index);
                    }
                });
                LinearLayout.LayoutParams params = Ui.lp(WRAP, Ui.px(Ui.CHIP_HEIGHT));
                params.rightMargin = Ui.px(4);
                tabs.addView(tab, params);
                tabViews.add(tab);
            }
        } else {
            for (int i = 0; i < tabViews.size(); i++) {
                tabViews.get(i).setOn(i == selected);
            }
        }
    }

    /** "ADICIONADOS RECENTEMENTE" -> "Adicionados recentemente". */
    private static String sentence(String text) {
        if (text == null || text.length() == 0) {
            return "";
        }
        String lower = text.toLowerCase(Ui.PT_BR);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    /** Tab of the full-width pages: a chip that is white when it is the selected one. */
    private static final class Tab extends FrameLayout {
        private final TextView label;
        private final View ring;
        private boolean on;

        Tab(android.content.Context context, String text, boolean on) {
            super(context);
            this.on = on;
            label = Ui.text(context, text, 6.75f, on ? Ui.TEXT_INVERSE : 0xFFDDDDDD,
                    Ui.inter(on ? 700 : 500));
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            FrameLayout.LayoutParams labelParams = new FrameLayout.LayoutParams(WRAP, MATCH);
            labelParams.gravity = Gravity.CENTER;
            addView(label, labelParams);
            setPadding(Ui.px(8), 0, Ui.px(8), 0);
            ring = new View(context);
            ring.setBackground(Ui.ring(Ui.CHIP_HEIGHT / 2f + 1.75f, 1.5f));
            ring.setVisibility(View.GONE);
            FrameLayout.LayoutParams ringParams = new FrameLayout.LayoutParams(MATCH, MATCH);
            int m = Ui.px(1.75f);
            ringParams.setMargins(-m, -m, -m, -m);
            addView(ring, ringParams);
            setFocusable(true);
            setFocusableInTouchMode(false);
            setClickable(true);
            Ui.hover(this);
            setOnFocusChangeListener(new View.OnFocusChangeListener() {
                public void onFocusChange(View v, boolean hasFocus) {
                    ring.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
                    paint();
                }
            });
            paint();
        }

        void setOn(boolean on) {
            this.on = on;
            label.setTextColor(on ? Ui.TEXT_INVERSE : 0xFFDDDDDD);
            label.setTypeface(Ui.inter(on ? 700 : 500));
            paint();
        }

        private void paint() {
            boolean hover = isFocused() && !on;
            setBackground(Ui.shape(on ? Ui.ACCENT : (hover ? Ui.FILL_HOVER : Ui.FILL_SOFT),
                    Ui.CHIP_HEIGHT / 2f, on ? Ui.ACCENT : Ui.BORDER_SOFT, 0.5f));
        }
    }

    // ------------------------------------------------------------------ status overlays

    /** Loading and error states cover the content area only (the column and the bar stay). */
    @Override
    protected void setLoading(boolean loading) {
        clearStatus();
        if (loading) {
            statusView = Status.loading(home);
            addStatus(statusView);
        }
    }

    @Override
    protected void setError(String message, View.OnClickListener retry) {
        clearStatus();
        statusView = Status.error(home, message, retry);
        addStatus(statusView);
        final View view = statusView;
        view.post(new Runnable() {
            public void run() {
                if (view == statusView) {
                    focusFirstFocusable((ViewGroup) view);
                }
            }
        });
    }

    @Override
    protected void clearStatus() {
        if (statusView != null) {
            right.removeView(statusView);
            statusView = null;
        }
    }

    private void addStatus(View view) {
        view.setBackgroundColor(0xE6000000);
        right.addView(view, new FrameLayout.LayoutParams(MATCH, MATCH));
    }

    private static boolean focusFirstFocusable(ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.isFocusable()) {
                child.requestFocus();
                return true;
            }
            if (child instanceof ViewGroup && focusFirstFocusable((ViewGroup) child)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ grid

    /** Creates the grid below the content strip. Call once, from the constructor. */
    protected void setupGrid() {
        adapter = new PosterAdapter(home, this);
        adapter.setStyle(style == STYLE_TV ? Cards.STYLE_CHANNEL
                : (style == STYLE_MOVIES ? Cards.STYLE_OVER : Cards.STYLE_UNDER));
        grid = new GridView(home);
        grid.setAdapter(adapter);
        grid.setNumColumns(COLUMNS[style]);
        grid.setStretchMode(GridView.NO_STRETCH);
        grid.setGravity(Gravity.TOP | Gravity.START);
        grid.setSelector(new ColorDrawable(0x00000000));
        grid.setHorizontalSpacing(Ui.px(GRID_GAP[style]));
        grid.setVerticalSpacing(Ui.px(GRID_GAP[style]));
        grid.setClipToPadding(false);
        grid.setClipChildren(false);
        grid.setFocusable(false);
        grid.setFocusableInTouchMode(false);
        grid.setVerticalScrollBarEnabled(false);
        content.addView(grid, Ui.lp(MATCH, 0, 1f));
        applyColumns();
    }

    protected GridView grid() {
        return grid;
    }

    protected PosterAdapter adapter() {
        return adapter;
    }

    private void applyColumns() {
        if (grid == null) {
            return;
        }
        float width = sidebarVisible ? CONTENT_WIDTH : FULL_WIDTH;
        float gaps = GRID_GAP[style] * (COLUMNS[style] - 1);
        int columnWidth = (int) ((width - gaps) * Ui.scale() / COLUMNS[style]);
        grid.setColumnWidth(columnWidth);
        grid.setPadding(0, 0, 0, Ui.px(8));
        adapter.setCardWidthPx(columnWidth);
    }

    /**
     * Puts the D-pad focus back on the card that had it (or on the first one). A card that
     * is already on screen is only focused, so the scroll position is left untouched.
     */
    protected void focusGrid() {
        if (grid == null || adapter == null || adapter.getCount() == 0) {
            return;
        }
        final int position = adapter.focusedPosition();
        if (position < 0 || position >= adapter.getCount()) {
            Ui.focusFirst(grid);
            return;
        }
        final int[] attempts = {0};
        grid.post(new Runnable() {
            public void run() {
                int index = position - grid.getFirstVisiblePosition();
                View child = index >= 0 && index < grid.getChildCount() ? grid.getChildAt(index) : null;
                if (child == null) {
                    // not laid out yet (or off screen): bring it into view, then focus it
                    if (attempts[0]++ < 5) {
                        grid.setSelection(position);
                        grid.postDelayed(this, 60L);
                    }
                    return;
                }
                if (!child.isFocused()) {
                    child.requestFocus();
                }
            }
        });
    }

    protected void showEmpty(String message) {
        if (message == null || message.length() == 0) {
            empty.setVisibility(View.GONE);
            return;
        }
        empty.setText(message);
        empty.setVisibility(View.VISIBLE);
    }

    // ------------------------------------------------------------------ panel / header

    public void onBackPressed() {
        home.goHome();
    }

    public void onClosePressed() {
        if (tabsMode) {
            return;
        }
        sidebarVisible = !sidebarVisible;
        applySidebar();
    }

    public void onList() {
        if (tabsMode || sidebarVisible) {
            return;
        }
        sidebarVisible = true;
        applySidebar();
    }

    protected boolean isSidebarVisible() {
        return sidebarVisible;
    }

    private void applySidebar() {
        sidebar.setVisibility(sidebarVisible ? View.VISIBLE : View.GONE);
        header.setListVisible(!sidebarVisible);
        // without the column the grid starts at the page padding
        content.setPadding(Ui.px(sidebarVisible ? Ui.SIDE_GAP : 0f), 0, Ui.px(Ui.PAGE_PAD), 0);
        applyColumns();
    }

    public boolean onBack() {
        if (header.isSearching()) {
            header.hideSearch();
            focusGrid();
            return true;
        }
        if (!tabsMode && !sidebarVisible) {
            sidebarVisible = true;
            applySidebar();
            return true;
        }
        return false;
    }

    public void onQueryChanged(String query) {
    }

    public void onMenu() {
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

    // ------------------------------------------------------------------ grid callbacks

    public abstract void onClick(PosterItem item);

    public abstract void onLongClick(PosterItem item);
}
