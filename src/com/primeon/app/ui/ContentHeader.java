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
 * Strip above the grid. Two layouts:
 * <ul>
 * <li>catalogue (TV, Filmes, Séries): the name of the category being browsed with its item
 * count on the left and, on the right, the "Ordenar" chip or the round buttons (search
 * inside the list, the options menu and, when the panel is hidden, the button that brings
 * it back);</li>
 * <li>page (Novos &amp; Recentes, Watch List, Busca): the large page title.</li>
 * </ul>
 * The search button opens an inline field that filters the grid.
 */
public class ContentHeader extends FrameLayout {

    public interface Listener {
        void onQueryChanged(String query);

        void onMenu();

        void onList();
    }

    /** Height of the strip: a 19-unit row and the 9-unit gap below it. */
    public static final float HEIGHT = 28f;
    /** Height of the strip with a page title: 15 units and the 11-unit gap below it. */
    public static final float PAGE_HEIGHT = 26f;

    private static final float BUTTON = Ui.CHIP_HEIGHT;
    private static final float RING = 1.75f;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final LinearLayout titleRow;
    private final TextView title;
    private final TextView count;
    private final FrameLayout searchButton;
    private final FrameLayout menuButton;
    private final FrameLayout menuChip;
    private final TextView menuChipLabel;
    private final FrameLayout listButton;
    private final LinearLayout searchBox;
    private final EditText searchField;
    private final Listener listener;
    private final boolean pageTitle;

    /**
     * @param pageTitle true for the large title of the full-width pages
     */
    public ContentHeader(Context context, Listener listener, boolean pageTitle) {
        super(context);
        this.listener = listener;
        this.pageTitle = pageTitle;
        float rowHeight = pageTitle ? 15f : BUTTON;

        // button that reopens the category panel when it is collapsed
        listButton = roundButton(context, IconDrawable.LIST);
        listButton.setVisibility(View.GONE);
        listButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (ContentHeader.this.listener != null) {
                    ContentHeader.this.listener.onList();
                }
            }
        });
        FrameLayout.LayoutParams listParams = new FrameLayout.LayoutParams(Ui.px(BUTTON),
                Ui.px(BUTTON));
        listParams.gravity = Gravity.START | Gravity.TOP;
        addView(listButton, listParams);

        // title and item count
        titleRow = new LinearLayout(context);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        title = pageTitle ? Ui.text(context, "", 15f, Ui.TEXT, Ui.inter(700))
                : Ui.caps(context, "", 7.5f, Ui.TEXT, true, 0.07f);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleRow.addView(title, Ui.lp(WRAP, WRAP));
        count = Ui.text(context, "", 7.5f, Ui.TEXT_DIM, Ui.inter(500));
        count.setSingleLine(true);
        count.setVisibility(pageTitle ? View.GONE : View.VISIBLE);
        LinearLayout.LayoutParams countParams = Ui.lp(WRAP, WRAP);
        countParams.leftMargin = Ui.px(4);
        titleRow.addView(count, countParams);
        FrameLayout.LayoutParams titleParams = new FrameLayout.LayoutParams(MATCH, Ui.px(rowHeight));
        titleParams.gravity = Gravity.START | Gravity.TOP;
        titleParams.rightMargin = Ui.px(BUTTON * 3 + 8f);
        addView(titleRow, titleParams);

        // search / options buttons (right)
        searchButton = roundButton(context, IconDrawable.SEARCH);
        searchButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                toggleSearch();
            }
        });
        FrameLayout.LayoutParams searchParams = new FrameLayout.LayoutParams(Ui.px(BUTTON),
                Ui.px(BUTTON));
        searchParams.gravity = Gravity.END | Gravity.TOP;
        searchParams.rightMargin = Ui.px(BUTTON + 4f);
        addView(searchButton, searchParams);

        menuButton = roundButton(context, IconDrawable.MORE);
        menuButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (ContentHeader.this.listener != null) {
                    ContentHeader.this.listener.onMenu();
                }
            }
        });
        FrameLayout.LayoutParams menuParams = new FrameLayout.LayoutParams(Ui.px(BUTTON),
                Ui.px(BUTTON));
        menuParams.gravity = Gravity.END | Gravity.TOP;
        addView(menuButton, menuParams);

        // "Ordenar" chip (replaces the options button when the screen has sorting)
        menuChipLabel = Ui.text(context, "", 6.75f, 0xFFDDDDDD, Ui.inter(500));
        menuChipLabel.setGravity(Gravity.CENTER);
        menuChipLabel.setSingleLine(true);
        menuChip = new FrameLayout(context);
        menuChip.addView(menuChipLabel, new FrameLayout.LayoutParams(WRAP, MATCH));
        menuChip.setPadding(Ui.px(8), 0, Ui.px(8), 0);
        final View chipRing = new View(context);
        chipRing.setBackground(Ui.ring(BUTTON / 2f + RING, 1.5f));
        chipRing.setVisibility(View.GONE);
        FrameLayout.LayoutParams chipRingParams = new FrameLayout.LayoutParams(MATCH, MATCH);
        int m = Ui.px(RING);
        chipRingParams.setMargins(-m, -m, -m, -m);
        menuChip.addView(chipRing, chipRingParams);
        menuChip.setBackground(Ui.shape(Ui.FILL_SOFT, BUTTON / 2f, Ui.BORDER_SOFT, 0.5f));
        menuChip.setVisibility(View.GONE);
        menuChip.setFocusable(true);
        menuChip.setFocusableInTouchMode(false);
        menuChip.setClickable(true);
        Ui.hover(menuChip);
        menuChip.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                chipRing.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
                menuChip.setBackground(Ui.shape(hasFocus ? Ui.FILL_HOVER : Ui.FILL_SOFT,
                        BUTTON / 2f, Ui.BORDER_SOFT, 0.5f));
            }
        });
        menuChip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (ContentHeader.this.listener != null) {
                    ContentHeader.this.listener.onMenu();
                }
            }
        });
        FrameLayout.LayoutParams chipParams = new FrameLayout.LayoutParams(WRAP, Ui.px(BUTTON));
        chipParams.gravity = Gravity.END | Gravity.TOP;
        addView(menuChip, chipParams);

        // inline search field
        searchBox = Ui.row(context);
        searchBox.setBackground(Ui.shape(Ui.FILL_SOFT, BUTTON / 2f, Ui.BORDER_SOFT, 0.5f));
        searchBox.setVisibility(View.GONE);
        ImageView fieldIcon = new ImageView(context);
        fieldIcon.setImageDrawable(new IconDrawable(IconDrawable.SEARCH, Ui.TEXT_DIM, Ui.px(1.1f)));
        fieldIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        LinearLayout.LayoutParams fieldIconParams = Ui.lp(Ui.px(7), Ui.px(7));
        fieldIconParams.leftMargin = Ui.px(6);
        searchBox.addView(fieldIcon, fieldIconParams);
        searchField = new EditText(context);
        searchField.setHint("Pesquisar nesta lista");
        Ui.styleInput(searchField);
        searchField.setTypeface(Ui.inter(400));
        searchField.setHintTextColor(Ui.TEXT_DIM);
        searchField.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(6.75f));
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
        FrameLayout.LayoutParams boxParams = new FrameLayout.LayoutParams(MATCH, Ui.px(BUTTON));
        boxParams.gravity = Gravity.START | Gravity.TOP;
        boxParams.rightMargin = Ui.px(BUTTON * 2 + 8f);
        addView(searchBox, boxParams);
    }

    /** Round icon button with a white outline when it has the focus. */
    private static FrameLayout roundButton(Context context, int icon) {
        FrameLayout box = new FrameLayout(context);
        ImageView glyph = new ImageView(context);
        glyph.setImageDrawable(new IconDrawable(icon, Color.WHITE, Ui.px(1.2f)));
        glyph.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        glyph.setPadding(Ui.px(4.5f), Ui.px(4.5f), Ui.px(4.5f), Ui.px(4.5f));
        box.addView(glyph, new FrameLayout.LayoutParams(MATCH, MATCH));
        final View ring = new View(context);
        ring.setBackground(Ui.ring(BUTTON / 2f + RING, 1.5f));
        ring.setVisibility(View.GONE);
        FrameLayout.LayoutParams ringParams = new FrameLayout.LayoutParams(MATCH, MATCH);
        int m = Ui.px(RING);
        ringParams.setMargins(-m, -m, -m, -m);
        box.addView(ring, ringParams);
        box.setBackground(Ui.circle(0x00000000));
        box.setFocusable(true);
        box.setFocusableInTouchMode(false);
        box.setClickable(true);
        Ui.hover(box);
        box.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                ring.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
                box.setBackground(Ui.circle(hasFocus ? Ui.FILL_HOVER : 0x00000000));
            }
        });
        return box;
    }

    public void setTitle(String text, boolean locked) {
        title.setText(text == null ? "" : text);
    }

    /** Number of items shown in the grid (catalogue layout). */
    public void setCount(int value) {
        count.setText(String.valueOf(value));
    }

    /** Shows the options as a chip with this text instead of the round button. */
    public void setMenuChip(String text) {
        boolean chip = text != null && text.length() > 0;
        menuChipLabel.setText(chip ? text : "");
        menuChip.setVisibility(chip ? View.VISIBLE : View.GONE);
        menuButton.setVisibility(chip ? View.GONE : View.VISIBLE);
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) searchButton.getLayoutParams();
        p.rightMargin = Ui.px(chip ? 0f : BUTTON + 4f);
        searchButton.setLayoutParams(p);
    }

    /** Shows or hides the options button (sorting and other options). */
    public void setMenuVisible(boolean visible) {
        menuButton.setVisibility(visible ? View.VISIBLE : View.GONE);
        menuChip.setVisibility(View.GONE);
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) searchButton.getLayoutParams();
        p.rightMargin = Ui.px(visible ? BUTTON + 4f : 0f);
        searchButton.setLayoutParams(p);
    }

    /** Shows or hides the search button (screens without a grid do not need it). */
    public void setSearchVisible(boolean visible) {
        searchButton.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    public void setListVisible(boolean visible) {
        listButton.setVisibility(visible ? View.VISIBLE : View.GONE);
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) titleRow.getLayoutParams();
        p.leftMargin = Ui.px(visible ? BUTTON + 4f : 0f);
        titleRow.setLayoutParams(p);
    }

    public boolean isSearching() {
        return searchBox.getVisibility() == View.VISIBLE;
    }

    public String query() {
        return searchField.getText().toString();
    }

    public void showSearch() {
        searchBox.setVisibility(View.VISIBLE);
        titleRow.setVisibility(View.GONE);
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
        titleRow.setVisibility(View.VISIBLE);
    }

    public void toggleSearch() {
        if (isSearching()) {
            hideSearch();
        } else {
            showSearch();
        }
    }
}
