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
 * Common shell of the catalogue screens (reference images 2, 4 and 5): the top bar of
 * image 1, the category panel on the left (back arrow, title, close button, category search,
 * rows with counters) and, on the right, the content header over the smoky backdrop with a
 * grid below it.
 * <p>
 * Subclasses add their own grid ({@link #setupGrid(int)}) or content and decide what the
 * category rows, the search field and the menu do.
 */
public abstract class ShellPage extends Page implements CategoryPanel.Listener,
        ContentHeader.Listener, TopBar.Listener, PosterAdapter.OnClick {

    /** Width of the content area when the panel is visible (design units). */
    public static final int CONTENT_WIDTH = 640 - CategoryPanel.WIDTH;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    protected final FrameLayout body;
    protected final TopBar topBar;
    protected final CategoryPanel sidebar;
    protected final ContentHeader header;
    protected final FrameLayout right;
    protected final LinearLayout content;
    protected final TextView empty;

    private View statusView;
    private GridView grid;
    private PosterAdapter adapter;
    private int columns = 5;
    private boolean sidebarVisible = true;

    public ShellPage(HomeActivity home, int section, String sectionTitle, boolean categorySearch) {
        super(home);
        body = new FrameLayout(home);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout column = Ui.column(home);
        body.addView(column, new FrameLayout.LayoutParams(MATCH, MATCH));

        topBar = new TopBar(home, this);
        topBar.setActive(section);
        column.addView(topBar, Ui.lp(MATCH, Ui.px(TopBar.HEIGHT)));

        LinearLayout row = Ui.row(home);
        row.setGravity(Gravity.TOP);
        column.addView(row, Ui.lp(MATCH, 0, 1f));

        sidebar = new CategoryPanel(home, sectionTitle, categorySearch, this);
        row.addView(sidebar, Ui.lp(Ui.px(CategoryPanel.WIDTH), MATCH));

        right = new FrameLayout(home);
        row.addView(right, Ui.lp(0, MATCH, 1f));
        right.addView(Backdrop.view(home), new FrameLayout.LayoutParams(MATCH, MATCH));

        content = Ui.column(home);
        right.addView(content, new FrameLayout.LayoutParams(MATCH, MATCH));

        header = new ContentHeader(home, this);
        content.addView(header, Ui.lp(MATCH, Ui.px(ContentHeader.HEIGHT)));

        empty = Ui.label(home, "", 10, Ui.TEXT_DIM, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        FrameLayout.LayoutParams emptyParams = new FrameLayout.LayoutParams(MATCH, MATCH);
        emptyParams.topMargin = Ui.px(ContentHeader.HEIGHT);
        right.addView(empty, emptyParams);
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
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(MATCH, MATCH);
        params.topMargin = Ui.px(ContentHeader.HEIGHT);
        right.addView(view, params);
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

    /** Creates the grid below the header. Call once, from the constructor. */
    protected void setupGrid(int columns) {
        this.columns = columns;
        adapter = new PosterAdapter(home, this);
        grid = new GridView(home);
        grid.setAdapter(adapter);
        grid.setNumColumns(columns);
        grid.setStretchMode(GridView.NO_STRETCH);
        grid.setSelector(new ColorDrawable(0x00000000));
        grid.setVerticalSpacing(Ui.px(6.9f));
        grid.setHorizontalSpacing(Ui.px(6.9f));
        grid.setPadding(Ui.px(3), 0, Ui.px(5.4f), Ui.px(7));
        grid.setClipToPadding(false);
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
        int spacing = Ui.px(6.9f);
        int columnWidth = (Ui.px(width) - Ui.px(8.4f) - (columns - 1) * spacing) / columns;
        grid.setColumnWidth(columnWidth);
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
