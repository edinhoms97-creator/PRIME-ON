package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Top navigation bar of every screen (reference images): the PRIME ON logo, the six sections
 * (Home, TV, Filmes, Séries, Novos & Recentes, Watch List) and, on the right, the search
 * pill, the notifications bell and the profile avatar.
 * <p>
 * Two layouts, both 46 design units high:
 * <ul>
 * <li>{@link #STYLE_HOME}: the logo is aligned with the hero text (x = 36.5), the items are
 * 9.3 units and the active one is white, bold and underlined;</li>
 * <li>{@link #STYLE_INNER}: the logo sits at the left edge (x = 19), the items are 10 units
 * and the active one is a white pill with black text.</li>
 * </ul>
 * The focused item always gets a white outline.
 */
public class TopBar extends FrameLayout {

    public static final int HEIGHT = 46;

    public static final int STYLE_HOME = 0;
    public static final int STYLE_INNER = 1;

    public static final int SECTION_NONE = -1;
    public static final int SECTION_HOME = 0;
    public static final int SECTION_TV = 1;
    public static final int SECTION_MOVIES = 2;
    public static final int SECTION_SERIES = 3;
    public static final int SECTION_NEW = 4;
    public static final int SECTION_WATCHLIST = 5;

    public interface Listener {
        void onSection(int section);

        void onSearch();

        void onNotifications();

        void onProfile();
    }

    private static final String[] LABELS = {
            "Home", "TV", "Filmes", "Séries", "Novos & Recentes", "Watch List"
    };

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final View[] items = new View[LABELS.length];
    private final TextView[] labels = new TextView[LABELS.length];
    private final View[] fills = new View[LABELS.length];
    private final View[] markers = new View[LABELS.length];
    private final View[] rings = new View[LABELS.length];
    private final Listener listener;
    private final int style;

    public TopBar(Context context, Listener listener, int style) {
        super(context);
        this.listener = listener;
        this.style = style;
        boolean home = style == STYLE_HOME;

        // ---- logo
        LinearLayout logo = Ui.row(context);
        TextView prime = Ui.label(context, "PRIME", home ? 13.2f : 18.5f, Ui.TEXT,
                home ? Typeface.NORMAL : Typeface.BOLD);
        prime.setLetterSpacing(0.02f);
        logo.addView(prime, Ui.lp(WRAP, WRAP));
        TextView on = Ui.label(context, "ON", home ? 13.2f : 18.5f, Ui.TEXT, true);
        on.setLetterSpacing(0.02f);
        LinearLayout.LayoutParams onParams = Ui.lp(WRAP, WRAP);
        onParams.leftMargin = Ui.px(home ? 2.6f : 3.4f);
        logo.addView(on, onParams);
        logo.setPadding(Ui.px(3), Ui.px(3), Ui.px(3), Ui.px(3));
        logo.setBackground(Ui.navBackground());
        logo.setFocusable(true);
        logo.setFocusableInTouchMode(false);
        logo.setClickable(true);
        Ui.hover(logo);
        logo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onSection(SECTION_HOME);
                }
            }
        });
        FrameLayout.LayoutParams logoParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        logoParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        logoParams.leftMargin = Ui.px(home ? 33.5f : 16f);
        addView(logo, logoParams);

        // ---- sections
        LinearLayout nav = Ui.row(context);
        FrameLayout.LayoutParams navParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        navParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        navParams.leftMargin = Ui.px(home ? 114f : 130f);
        addView(nav, navParams);

        for (int i = 0; i < LABELS.length; i++) {
            final int index = i;
            FrameLayout item = new FrameLayout(context);
            item.setFocusable(true);
            item.setFocusableInTouchMode(false);
            item.setClickable(true);
            Ui.hover(item);

            View fill = new View(context);
            fill.setVisibility(View.GONE);
            item.addView(fill, new FrameLayout.LayoutParams(MATCH, MATCH));

            TextView label = Ui.label(context, LABELS[i], home ? 9.3f : 10f, Ui.TEXT_DIM, false);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            FrameLayout.LayoutParams labelParams = new FrameLayout.LayoutParams(WRAP, WRAP);
            labelParams.gravity = Gravity.CENTER;
            item.addView(label, labelParams);

            View marker = new View(context);
            marker.setBackgroundColor(Color.WHITE);
            marker.setVisibility(View.GONE);
            FrameLayout.LayoutParams markerParams = new FrameLayout.LayoutParams(MATCH,
                    Math.max(1, Ui.px(0.9f)));
            markerParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            markerParams.bottomMargin = Ui.px(home ? 0f : 2f);
            item.addView(marker, markerParams);

            View ring = new View(context);
            ring.setBackground(Ui.ring(4, 0.8f));
            ring.setVisibility(View.GONE);
            item.addView(ring, new FrameLayout.LayoutParams(MATCH, MATCH));

            item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                public void onFocusChange(View v, boolean hasFocus) {
                    rings[index].setVisibility(hasFocus ? View.VISIBLE : View.GONE);
                    applyItem(index, index == active, hasFocus);
                }
            });
            item.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (TopBar.this.listener != null) {
                        TopBar.this.listener.onSection(index);
                    }
                }
            });

            // the pill of the inner layout adds 9 units on each side of the label
            int padX = home ? 4 : 9;
            item.setPadding(Ui.px(padX), Ui.px(home ? 3 : 4), Ui.px(padX), Ui.px(home ? 3 : 4));
            LinearLayout.LayoutParams itemParams = Ui.lp(WRAP, home ? Ui.px(19) : Ui.px(21));
            itemParams.leftMargin = Ui.px(i == 0 ? 0 : (home ? 10.5f : 4f));
            nav.addView(item, itemParams);
            items[i] = item;
            labels[i] = label;
            fills[i] = fill;
            markers[i] = marker;
            rings[i] = ring;
        }

        // ---- search pill
        FrameLayout search = new FrameLayout(context);
        search.setFocusable(true);
        search.setFocusableInTouchMode(false);
        search.setClickable(true);
        Ui.hover(search);
        search.setBackground(Ui.shape(home ? 0x59000000 : 0xB31A1C1F, 9, 0x4DFFFFFF, 0.5f));
        ImageView searchIcon = new ImageView(context);
        searchIcon.setImageDrawable(new IconDrawable(IconDrawable.SEARCH, Ui.TEXT_DIM, Ui.px(1.3f)));
        searchIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        TextView searchLabel = Ui.label(context, "Buscar", 8.4f, Ui.TEXT_DIM, false);
        searchLabel.setSingleLine(true);
        if (home) {
            FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(Ui.px(8), Ui.px(8));
            iconParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
            iconParams.leftMargin = Ui.px(8);
            search.addView(searchIcon, iconParams);
            FrameLayout.LayoutParams textParams = new FrameLayout.LayoutParams(WRAP, WRAP);
            textParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
            textParams.leftMargin = Ui.px(20);
            search.addView(searchLabel, textParams);
        } else {
            FrameLayout.LayoutParams textParams = new FrameLayout.LayoutParams(WRAP, WRAP);
            textParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
            textParams.leftMargin = Ui.px(9);
            search.addView(searchLabel, textParams);
            FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(Ui.px(8), Ui.px(8));
            iconParams.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
            iconParams.rightMargin = Ui.px(9);
            search.addView(searchIcon, iconParams);
        }
        View searchRing = new View(context);
        searchRing.setBackground(Ui.ring(9, 0.9f));
        searchRing.setVisibility(View.GONE);
        search.addView(searchRing, new FrameLayout.LayoutParams(MATCH, MATCH));
        search.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                searchRing.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
            }
        });
        search.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onSearch();
                }
            }
        });
        FrameLayout.LayoutParams searchParams = new FrameLayout.LayoutParams(Ui.px(home ? 84 : 89),
                Ui.px(17.8f));
        searchParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        searchParams.leftMargin = Ui.px(home ? 478 : 484);
        addView(search, searchParams);

        // ---- bell and profile
        ImageView bell = roundButton(context, IconDrawable.BELL, home);
        bell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onNotifications();
                }
            }
        });
        FrameLayout.LayoutParams bellParams = new FrameLayout.LayoutParams(Ui.px(home ? 16 : 18),
                Ui.px(home ? 16 : 18));
        bellParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        bellParams.leftMargin = Ui.px(home ? 568 : 580);
        addView(bell, bellParams);

        ImageView profile = roundButton(context, IconDrawable.PROFILE, home);
        profile.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onProfile();
                }
            }
        });
        FrameLayout.LayoutParams profileParams = new FrameLayout.LayoutParams(Ui.px(home ? 16 : 18),
                Ui.px(home ? 16 : 18));
        profileParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        profileParams.leftMargin = Ui.px(home ? 592 : 606);
        addView(profile, profileParams);

        setActive(SECTION_NONE);
    }

    private int active = SECTION_NONE;

    /** Round icon button: a dark disc on the inner screens, a plain glyph on the home screen. */
    private static ImageView roundButton(Context context, int icon, boolean plain) {
        ImageView b = new ImageView(context);
        b.setImageDrawable(new IconDrawable(icon, Color.WHITE, Ui.px(plain ? 1.2f : 1.5f)));
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        b.setPadding(Ui.px(plain ? 3 : 4), Ui.px(plain ? 3 : 4), Ui.px(plain ? 3 : 4),
                Ui.px(plain ? 3 : 4));
        b.setBackground(plain ? Ui.shape(0x00000000, 9, 0x59FFFFFF, 0.5f)
                : Ui.shape(0xFF2A2C30, 9, 0, 0));
        b.setFocusable(true);
        b.setFocusableInTouchMode(false);
        b.setClickable(true);
        Ui.hover(b);
        return b;
    }

    private void applyItem(int index, boolean on, boolean focused) {
        labels[index].setTextColor(on && style == STYLE_INNER ? Ui.TEXT_INVERSE
                : (on || focused ? Ui.TEXT : Ui.TEXT_DIM));
        labels[index].setTypeface(Typeface.create("sans-serif",
                on ? Typeface.BOLD : Typeface.NORMAL));
        if (style == STYLE_INNER) {
            fills[index].setVisibility(on ? View.VISIBLE : View.GONE);
            fills[index].setBackground(Ui.shape(Ui.ACCENT, 10.5f, 0, 0));
            markers[index].setVisibility(View.GONE);
        } else {
            fills[index].setVisibility(focused ? View.VISIBLE : View.GONE);
            fills[index].setBackground(Ui.shape(0x26FFFFFF, 4, 0, 0));
            markers[index].setVisibility(on ? View.VISIBLE : View.GONE);
        }
    }

    /** Highlights the section the current screen belongs to. */
    public void setActive(int section) {
        active = section;
        for (int i = 0; i < items.length; i++) {
            applyItem(i, i == section, items[i].isFocused());
        }
    }

    /** Moves the D-pad focus to a section. */
    public void focusSection(int section) {
        if (section >= 0 && section < items.length) {
            items[section].requestFocus();
        }
    }
}
