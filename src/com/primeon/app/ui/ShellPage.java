package com.primeon.app.ui;

import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Common shell of the catalogue screens (reference images 2, 3 and 4): the top bar, the
 * category panel on the left and, on the right, the content strip over the graphite
 * background with the grid below it.
 * <p>
 * The layout is chosen by {@link #STYLE_TV}, {@link #STYLE_MOVIES} or {@link #STYLE_SERIES}:
 * the width of the panel, the number of columns and the gaps between the cards follow the
 * measurements of the reference images.
 */
public abstract class ShellPage extends Page implements CategoryPanel.Listener,
        ContentHeader.Listener, TopBar.Listener, PosterAdapter.OnClick {

    public static final int STYLE_TV = 0;
    public static final int STYLE_MOVIES = 1;
    public static final int STYLE_SERIES = 2;

    /** Width of the content area when the panel is visible (design units). */
    public static final int CONTENT_WIDTH = 640 - CategoryPanel.MARGIN_LEFT - CategoryPanel.WIDTH;

    private static final int[] COLUMNS = {5, 4, 5};
    /**
     * Left and right inset of the content (title and grid) inside the content area. The same
     * on every screen, so the title, the cards and the top bar line up on TV, Filmes, Séries,
     * Watch List, Novos &amp; Recentes, Busca and the detail screens.
     */
    public static final float GRID_INSET_LEFT = 17f;
    public static final float GRID_INSET_RIGHT = 16f;
    private static final float[] GRID_LEFT = {GRID_INSET_LEFT, GRID_INSET_LEFT, GRID_INSET_LEFT};
    private static final float[] GRID_RIGHT = {GRID_INSET_RIGHT, GRID_INSET_RIGHT, GRID_INSET_RIGHT};
    private static final float[] GRID_GAP = {8.4f, 13.7f, 11.9f};
    private static final float[] GRID_VGAP = {8.9f, 14.6f, 14.1f};
    private static final float[] TITLE_TOP = {0f, 2f, 15f};
    private static final float[] FIELD_HEIGHT = {11.5f, 14f, 22f};

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    protected final FrameLayout body;
    protected final TopBar topBar;
    protected final CategoryPanel sidebar;
    protected final ContentHeader header;
    protected final FrameLayout right;
    protected final LinearLayout content;
    protected final TextView empty;

    private int style;
    private View statusView;
    private GridView grid;
    private PosterAdapter adapter;
    private boolean sidebarVisible = true;

    public ShellPage(HomeActivity home, int section, int style, boolean categorySearch) {
        super(home);
        this.style = style;
        body = new FrameLayout(home);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout column = Ui.column(home);
        body.addView(column, new FrameLayout.LayoutParams(MATCH, MATCH));

        topBar = new TopBar(home, this, TopBar.STYLE_INNER);
        topBar.setActive(section);
        column.addView(topBar, Ui.lp(MATCH, Ui.px(TopBar.HEIGHT)));

        LinearLayout row = Ui.row(home);
        row.setGravity(Gravity.TOP);
        column.addView(row, Ui.lp(MATCH, 0, 1f));

        sidebar = new CategoryPanel(home, panelStyle(style), categorySearch, this);
        row.addView(sidebar, Ui.lp(Ui.px(CategoryPanel.MARGIN_LEFT + CategoryPanel.WIDTH), MATCH));

        right = new FrameLayout(home);
        row.addView(right, Ui.lp(0, MATCH, 1f));
        right.addView(Backdrop.view(home, style == STYLE_TV ? Backdrop.KIND_DARK
                : Backdrop.KIND_MATTE), new FrameLayout.LayoutParams(MATCH, MATCH));

        content = Ui.column(home);
        right.addView(content, new FrameLayout.LayoutParams(MATCH, MATCH));

        header = new ContentHeader(home, this, headerHeight(), GRID_LEFT[style], TITLE_TOP[style],
                FIELD_HEIGHT[style]);
        content.addView(header, Ui.lp(MATCH, Ui.px(headerHeight())));

        empty = Ui.label(home, "", 10, Ui.TEXT_DIM, false);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(Ui.px(20), 0, Ui.px(20), 0);
        empty.setVisibility(View.GONE);
        right.addView(empty, new FrameLayout.LayoutParams(MATCH, MATCH));
    }

    private static int panelStyle(int style) {
        return style == STYLE_TV ? CategoryAdapter.STYLE_TV
                : (style == STYLE_MOVIES ? CategoryAdapter.STYLE_MOVIES : CategoryAdapter.STYLE_SERIES);
    }

    protected float headerHeight() {
        return style == STYLE_TV ? ContentHeader.HEIGHT_TV
                : (style == STYLE_MOVIES ? ContentHeader.HEIGHT_MOVIES : ContentHeader.HEIGHT_SERIES);
    }

    protected int style() {
        return style;
    }

    /**
     * Re-lays out the grid for another layout (Filmes: 4 columns, Séries: 5 columns). The
     * background and the panel keep the layout the screen was created with.
     */
    protected void applyStyle(int newStyle) {
        if (newStyle == style || grid == null) {
            return;
        }
        style = newStyle;
        grid.setNumColumns(COLUMNS[style]);
        grid.setHorizontalSpacing(Ui.px(GRID_GAP[style]));
        grid.setVerticalSpacing(Ui.px(GRID_VGAP[style]));
        applyColumns();
    }

    protected FrameLayout body() {
        return body;
    }

    // ------------------------------------------------------------------ status overlays

    /** Loading and error states cover the content area only (the panel and the bar stay). */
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
        grid.setVerticalSpacing(Ui.px(GRID_VGAP[style]));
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
        int width = sidebarVisible ? CONTENT_WIDTH : 640;
        float gaps = GRID_GAP[style] * (COLUMNS[style] - 1);
        int columnWidth = (int) ((width - GRID_LEFT[style] - GRID_RIGHT[style] - gaps)
                * Ui.scale() / COLUMNS[style]);
        grid.setColumnWidth(columnWidth);
        grid.setPadding(Ui.px(GRID_LEFT[style]), 0, Ui.px(GRID_RIGHT[style]), Ui.px(8));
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
        sidebarVisible = !sidebarVisible;
        applySidebar();
    }

    public void onList() {
        if (!sidebarVisible) {
            sidebarVisible = true;
            applySidebar();
        }
    }

    protected boolean isSidebarVisible() {
        return sidebarVisible;
    }

    private void applySidebar() {
        sidebar.setVisibility(sidebarVisible ? View.VISIBLE : View.GONE);
        header.setListVisible(!sidebarVisible);
        applyColumns();
    }

    public boolean onBack() {
        if (header.isSearching()) {
            header.hideSearch();
            focusGrid();
            return true;
        }
        if (!sidebarVisible) {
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

    // ------------------------------------------------------------------ grid callbacks

    public abstract void onClick(PosterItem item);

    public abstract void onLongClick(PosterItem item);
}
