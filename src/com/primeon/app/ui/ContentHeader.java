package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Strip above the grid, on the right of the category panel. It shows the name of the
 * category being browsed (Séries, Watch List, Novos & Recentes, Busca) and three small
 * buttons: search inside the list, the options menu and, when the panel is hidden, the
 * button that brings it back. The search button opens an inline field that filters the grid.
 */
public class ContentHeader extends FrameLayout {

    public interface Listener {
        void onQueryChanged(String query);

        void onMenu();

        void onList();
    }

    /** Height of the strip in each layout (design units). */
    public static final float HEIGHT_TV = 12.6f;
    public static final float HEIGHT_MOVIES = 16.8f;
    public static final float HEIGHT_SERIES = 37f;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    private final TextView title;
    private final ImageView searchButton;
    private final ImageView menuButton;
    private final ImageView listButton;
    private final LinearLayout searchBox;
    private final EditText searchField;
    private final Listener listener;
    private final float titleLeft;

    /**
     * @param height      height of the strip in design units
     * @param titleLeft   left inset of the title (same as the grid's)
     * @param titleTop    top inset of the title
     * @param fieldHeight height of the inline search field
     */
    public ContentHeader(Context context, Listener listener, float height, float titleLeft,
                         float titleTop, float fieldHeight) {
        super(context);
        this.listener = listener;
        this.titleLeft = titleLeft;
        float iconSize = height < 20f ? 11f : 14f;
        float iconTop = titleTop - (iconSize - 10f) / 2f;
        if (iconTop < 0f) {
            iconTop = 0f;
        }

        // button that reopens the category panel when it is collapsed
        listButton = Ui.iconButton(context, IconDrawable.LIST, iconSize * 0.6f, iconSize,
                Color.WHITE);
        listButton.setVisibility(View.GONE);
        listButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (ContentHeader.this.listener != null) {
                    ContentHeader.this.listener.onList();
                }
            }
        });
        FrameLayout.LayoutParams listParams = new FrameLayout.LayoutParams(Ui.px(iconSize),
                Ui.px(iconSize));
        listParams.gravity = Gravity.START | Gravity.TOP;
        listParams.leftMargin = Ui.px(titleLeft);
        listParams.topMargin = Ui.px(iconTop);
        addView(listButton, listParams);

        // category title
        title = Ui.caps(context, "", 9f, Ui.TEXT, true, 0.04f);
        title.setGravity(Gravity.CENTER_VERTICAL);
        Ui.ellipsize(title, 1);
        FrameLayout.LayoutParams titleParams = new FrameLayout.LayoutParams(MATCH, Ui.px(10));
        titleParams.gravity = Gravity.START | Gravity.TOP;
        titleParams.leftMargin = Ui.px(titleLeft);
        titleParams.rightMargin = Ui.px(iconSize * 3 + 30f);
        titleParams.topMargin = Ui.px(titleTop);
        addView(title, titleParams);

        // search / options icons (right)
        searchButton = Ui.iconButton(context, IconDrawable.SEARCH, iconSize * 0.6f, iconSize,
                Color.WHITE);
        searchButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                toggleSearch();
            }
        });
        FrameLayout.LayoutParams searchParams = new FrameLayout.LayoutParams(Ui.px(iconSize),
                Ui.px(iconSize));
        searchParams.gravity = Gravity.END | Gravity.TOP;
        searchParams.rightMargin = Ui.px(16f + iconSize + 4f);
        searchParams.topMargin = Ui.px(iconTop);
        addView(searchButton, searchParams);

        menuButton = Ui.iconButton(context, IconDrawable.MORE, iconSize * 0.6f, iconSize,
                Color.WHITE);
        menuButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (ContentHeader.this.listener != null) {
                    ContentHeader.this.listener.onMenu();
                }
            }
        });
        FrameLayout.LayoutParams menuParams = new FrameLayout.LayoutParams(Ui.px(iconSize),
                Ui.px(iconSize));
        menuParams.gravity = Gravity.END | Gravity.TOP;
        menuParams.rightMargin = Ui.px(16f);
        menuParams.topMargin = Ui.px(iconTop);
        addView(menuButton, menuParams);

        // inline search field
        searchBox = Ui.row(context);
        searchBox.setBackground(Ui.shape(Ui.FIELD, 4, 0x40FFFFFF, 0.5f));
        searchBox.setVisibility(View.GONE);
        float inner = fieldHeight >= 20f ? 9f : 7f;
        ImageView fieldIcon = new ImageView(context);
        fieldIcon.setImageDrawable(new IconDrawable(IconDrawable.SEARCH, Ui.TEXT_DIM, Ui.px(1.2f)));
        fieldIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        LinearLayout.LayoutParams fieldIconParams = Ui.lp(Ui.px(inner), Ui.px(inner));
        fieldIconParams.leftMargin = Ui.px(fieldHeight >= 20f ? 5f : 3f);
        searchBox.addView(fieldIcon, fieldIconParams);
        searchField = new EditText(context);
        searchField.setHint("Pesquisar nesta lista");
        Ui.styleInput(searchField);
        searchField.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                Ui.textSize(fieldHeight >= 20f ? 8.6f : 7.4f));
        searchField.setSingleLine(true);
        searchField.setBackgroundColor(0x00000000);
        searchField.setPadding(0, 0, Ui.px(4), 0);
        searchField.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchField.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            public void afterTextChanged(Editable s) {
                if (ContentHeader.this.listener != null) {
                    ContentHeader.this.listener.onQueryChanged(s == null ? "" : s.toString());
                }
            }
        });
        LinearLayout.LayoutParams inputParams = Ui.lp(0, MATCH, 1f);
        inputParams.leftMargin = Ui.px(3);
        searchBox.addView(searchField, inputParams);
        FrameLayout.LayoutParams boxParams = new FrameLayout.LayoutParams(MATCH, Ui.px(fieldHeight));
        boxParams.gravity = Gravity.START | Gravity.TOP;
        boxParams.leftMargin = Ui.px(titleLeft);
        boxParams.rightMargin = Ui.px(16f + iconSize * 2 + 8f);
        boxParams.topMargin = Ui.px(Math.max(0f, (height - fieldHeight) / 2f));
        addView(searchBox, boxParams);
    }

    public void setTitle(String text, boolean locked) {
        title.setText(text == null ? "" : text);
    }

    /** Shows or hides the options button (sorting and other options). */
    public void setMenuVisible(boolean visible) {
        menuButton.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    /** Shows or hides the search button (screens without a grid do not need it). */
    public void setSearchVisible(boolean visible) {
        searchButton.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    public void setListVisible(boolean visible) {
        listButton.setVisibility(visible ? View.VISIBLE : View.GONE);
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) title.getLayoutParams();
        p.leftMargin = Ui.px(visible ? titleLeft + 15f : titleLeft);
        title.setLayoutParams(p);
    }

    public boolean isSearching() {
        return searchBox.getVisibility() == View.VISIBLE;
    }

    public String query() {
        return searchField.getText().toString();
    }

    public void showSearch() {
        searchBox.setVisibility(View.VISIBLE);
        title.setVisibility(View.GONE);
        searchField.requestFocus();
        // the page may not be attached yet: ask again once it is
        searchField.post(new Runnable() {
            public void run() {
                if (isSearching() && !searchField.isFocused()) {
                    searchField.requestFocus();
                }
            }
        });
    }

    public void hideSearch() {
        if (!isSearching()) {
            return;
        }
        searchField.setText("");
        // a hidden view keeps the focus and would swallow the D-pad keys
        searchField.clearFocus();
        searchBox.setVisibility(View.GONE);
        title.setVisibility(View.VISIBLE);
    }

    public void toggleSearch() {
        if (isSearching()) {
            hideSearch();
        } else {
            showSearch();
        }
    }
}
