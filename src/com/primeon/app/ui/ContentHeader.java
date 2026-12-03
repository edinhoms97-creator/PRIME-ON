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
 * Header of the content area (right of the category panel), as in the reference screens:
 * [key + category title] on the left, search and "more" icons on the right. The search icon
 * toggles an inline field that filters the grid.
 */
public class ContentHeader extends FrameLayout {

    public interface Listener {
        void onQueryChanged(String query);

        void onMenu();

        void onList();
    }

    public static final int HEIGHT = 32;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final LinearLayout center;
    private final ImageView keyIcon;
    private final TextView title;
    private final ImageView searchButton;
    private final ImageView menuButton;
    private final ImageView listButton;
    private final LinearLayout searchBox;
    private final EditText searchField;
    private final Listener listener;

    public ContentHeader(Context context, Listener listener) {
        super(context);
        this.listener = listener;

        // button that reopens the category panel when it is collapsed
        listButton = Ui.iconButton(context, IconDrawable.LIST, 11, 20, Color.WHITE);
        listButton.setVisibility(View.GONE);
        listButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (ContentHeader.this.listener != null) {
                    ContentHeader.this.listener.onList();
                }
            }
        });
        FrameLayout.LayoutParams listParams = new FrameLayout.LayoutParams(Ui.px(20), Ui.px(20));
        listParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        listParams.leftMargin = Ui.px(4);
        addView(listButton, listParams);

        // [key + title] on the left
        center = Ui.row(context);
        center.setGravity(Gravity.CENTER_VERTICAL);
        keyIcon = new ImageView(context);
        keyIcon.setImageDrawable(new IconDrawable(IconDrawable.KEY, Ui.KEY, Ui.px(2f)));
        keyIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        keyIcon.setVisibility(View.GONE);
        center.addView(keyIcon, Ui.lp(Ui.px(11), Ui.px(11)));
        title = Ui.caps(context, "", 10.5f, Ui.TEXT, true, 0.03f);
        Ui.ellipsize(title, 1);
        LinearLayout.LayoutParams titleParams = Ui.lp(WRAP, WRAP);
        titleParams.leftMargin = Ui.px(3);
        center.addView(title, titleParams);
        FrameLayout.LayoutParams centerParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        centerParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        centerParams.leftMargin = Ui.px(10);
        centerParams.rightMargin = Ui.px(62);
        addView(center, centerParams);

        // search / more icons (right)
        searchButton = Ui.iconButton(context, IconDrawable.SEARCH, 12, 20, Color.WHITE);
        searchButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                toggleSearch();
            }
        });
        FrameLayout.LayoutParams searchParams = new FrameLayout.LayoutParams(Ui.px(20), Ui.px(20));
        searchParams.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        searchParams.rightMargin = Ui.px(34);
        addView(searchButton, searchParams);

        menuButton = Ui.iconButton(context, IconDrawable.MORE, 12, 20, Color.WHITE);
        menuButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (ContentHeader.this.listener != null) {
                    ContentHeader.this.listener.onMenu();
                }
            }
        });
        FrameLayout.LayoutParams menuParams = new FrameLayout.LayoutParams(Ui.px(20), Ui.px(20));
        menuParams.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        menuParams.rightMargin = Ui.px(8);
        addView(menuButton, menuParams);

        // inline search field
        searchBox = Ui.row(context);
        searchBox.setBackground(Ui.shape(Ui.FIELD, 3, 0, 0));
        searchBox.setVisibility(View.GONE);
        ImageView fieldIcon = new ImageView(context);
        fieldIcon.setImageDrawable(new IconDrawable(IconDrawable.SEARCH, Ui.TEXT_DIM, Ui.px(1.4f)));
        fieldIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        LinearLayout.LayoutParams fieldIconParams = Ui.lp(Ui.px(22), Ui.px(22));
        fieldIconParams.leftMargin = Ui.px(2);
        searchBox.addView(fieldIcon, fieldIconParams);
        searchField = new EditText(context);
        searchField.setHint("Pesquisar nesta lista");
        Ui.styleInput(searchField);
        searchField.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(8.6f));
        searchField.setSingleLine(true);
        searchField.setBackgroundColor(0x00000000);
        searchField.setPadding(0, 0, Ui.px(6), 0);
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
        searchBox.addView(searchField, Ui.lp(0, MATCH, 1f));
        FrameLayout.LayoutParams boxParams = new FrameLayout.LayoutParams(MATCH, Ui.px(22));
        boxParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        boxParams.leftMargin = Ui.px(8);
        boxParams.rightMargin = Ui.px(58);
        addView(searchBox, boxParams);
    }

    public void setTitle(String text, boolean locked) {
        title.setText(text == null ? "" : text);
        keyIcon.setVisibility(locked ? View.VISIBLE : View.GONE);
    }

    /** Shows or hides the "more" button (sorting and other options). */
    public void setMenuVisible(boolean visible) {
        menuButton.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    /** Shows or hides the search button (screens without a grid do not need it). */
    public void setSearchVisible(boolean visible) {
        searchButton.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    public void setListVisible(boolean visible) {
        listButton.setVisibility(visible ? View.VISIBLE : View.GONE);
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) center.getLayoutParams();
        p.leftMargin = Ui.px(visible ? 28 : 10);
        center.setLayoutParams(p);
    }

    public boolean isSearching() {
        return searchBox.getVisibility() == View.VISIBLE;
    }

    public String query() {
        return searchField.getText().toString();
    }

    public void showSearch() {
        searchBox.setVisibility(View.VISIBLE);
        center.setVisibility(View.GONE);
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
        center.setVisibility(View.VISIBLE);
    }

    public void toggleSearch() {
        if (isSearching()) {
            hideSearch();
        } else {
            showSearch();
        }
    }
}
