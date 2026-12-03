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
 * small section label on the left, [key + category title] centred, search and "more"
 * icons on the right. The search icon toggles an inline field that filters the grid.
 */
public class ContentHeader extends FrameLayout {

    public interface Listener {
        void onQueryChanged(String query);

        void onMenu();

        void onList();
    }

    public static final int HEIGHT = 44;

    private final LinearLayout center;
    private final ImageView keyIcon;
    private final TextView title;
    private final LinearLayout section;
    private final TextView sectionLabel;
    private final ImageView sectionIcon;
    private final ImageView searchButton;
    private final ImageView menuButton;
    private final ImageView listButton;
    private final LinearLayout searchBox;
    private final EditText searchField;
    private final Listener listener;

    public ContentHeader(Context context, String sectionText, int sectionIconKind, Listener listener) {
        super(context);
        this.listener = listener;

        // section label (left)
        section = Ui.row(context);
        sectionIcon = new ImageView(context);
        sectionIcon.setImageDrawable(new IconDrawable(sectionIconKind, Ui.TEXT_DIM, Ui.px(1.5f)));
        sectionIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        section.addView(sectionIcon, Ui.lp(Ui.px(10), Ui.px(10)));
        sectionLabel = Ui.caps(context, sectionText, 8.5f, Ui.TEXT_DIM, true, 0.12f);
        LinearLayout.LayoutParams labelParams = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.leftMargin = Ui.px(4);
        section.addView(sectionLabel, labelParams);
        FrameLayout.LayoutParams sectionParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sectionParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        sectionParams.leftMargin = Ui.px(10);
        addView(section, sectionParams);

        // button that reopens the category panel when it is collapsed
        listButton = Ui.iconButton(context, IconDrawable.LIST, 12, 22, Color.WHITE);
        listButton.setVisibility(View.GONE);
        listButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (ContentHeader.this.listener != null) {
                    ContentHeader.this.listener.onList();
                }
            }
        });
        FrameLayout.LayoutParams listParams = new FrameLayout.LayoutParams(Ui.px(22), Ui.px(22));
        listParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        listParams.leftMargin = Ui.px(6);
        addView(listButton, listParams);

        // centred [key + title]
        center = Ui.row(context);
        center.setGravity(Gravity.CENTER);
        keyIcon = new ImageView(context);
        keyIcon.setImageDrawable(new IconDrawable(IconDrawable.KEY, Ui.KEY, Ui.px(2.4f)));
        keyIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        keyIcon.setVisibility(View.GONE);
        center.addView(keyIcon, Ui.lp(Ui.px(13), Ui.px(13)));
        title = Ui.caps(context, "", 15.5f, Ui.TEXT, true, 0.02f);
        Ui.ellipsize(title, 1);
        LinearLayout.LayoutParams titleParams = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.leftMargin = Ui.px(4);
        center.addView(title, titleParams);
        FrameLayout.LayoutParams centerParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        centerParams.gravity = Gravity.CENTER;
        addView(center, centerParams);

        // search / more icons (right)
        searchButton = Ui.iconButton(context, IconDrawable.SEARCH, 14, 22, Color.WHITE);
        searchButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                toggleSearch();
            }
        });
        FrameLayout.LayoutParams searchParams = new FrameLayout.LayoutParams(Ui.px(22), Ui.px(22));
        searchParams.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        searchParams.rightMargin = Ui.px(43);
        addView(searchButton, searchParams);

        menuButton = Ui.iconButton(context, IconDrawable.MORE, 14, 22, Color.WHITE);
        menuButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (ContentHeader.this.listener != null) {
                    ContentHeader.this.listener.onMenu();
                }
            }
        });
        FrameLayout.LayoutParams menuParams = new FrameLayout.LayoutParams(Ui.px(22), Ui.px(22));
        menuParams.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        menuParams.rightMargin = Ui.px(9);
        addView(menuButton, menuParams);

        // inline search field
        searchBox = Ui.row(context);
        searchBox.setBackground(Ui.shape(Ui.FIELD, 4, 0, 0));
        searchBox.setVisibility(View.GONE);
        ImageView fieldIcon = new ImageView(context);
        fieldIcon.setImageDrawable(new IconDrawable(IconDrawable.SEARCH, Ui.TEXT_DIM, Ui.px(1.5f)));
        fieldIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        LinearLayout.LayoutParams fieldIconParams = Ui.lp(Ui.px(26), Ui.px(26));
        fieldIconParams.leftMargin = Ui.px(2);
        searchBox.addView(fieldIcon, fieldIconParams);
        searchField = new EditText(context);
        searchField.setHint("Pesquisar nesta lista");
        searchField.setHintTextColor(Ui.TEXT_FAINT);
        searchField.setTextColor(Ui.TEXT);
        searchField.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(10f));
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
        searchBox.addView(searchField, Ui.lp(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        FrameLayout.LayoutParams boxParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(26));
        boxParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        boxParams.leftMargin = Ui.px(88);
        boxParams.rightMargin = Ui.px(70);
        addView(searchBox, boxParams);
    }

    public void setTitle(String text, boolean locked) {
        title.setText(text == null ? "" : text);
        keyIcon.setVisibility(locked ? View.VISIBLE : View.GONE);
    }

    public void setSection(String text, int iconKind) {
        sectionLabel.setText(text == null ? "" : text.toUpperCase(Ui.PT_BR));
        sectionIcon.setImageDrawable(new IconDrawable(iconKind, Ui.TEXT_DIM, Ui.px(1.5f)));
    }

    public void setMenuVisible(boolean visible) {
        menuButton.setVisibility(visible ? View.VISIBLE : View.GONE);
        searchButton.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    public void setListVisible(boolean visible) {
        listButton.setVisibility(visible ? View.VISIBLE : View.GONE);
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) section.getLayoutParams();
        p.leftMargin = Ui.px(visible ? 32 : 10);
        section.setLayoutParams(p);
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
