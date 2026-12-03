package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Top navigation bar of every screen (reference image 1): the PRIME ON logo, the six
 * sections (Home, TV, Filmes, Series, Novos & Recentes, Watch List) and, on the right, the
 * search, notifications and profile buttons. The active section is white and bold with a
 * white marker under it; the focused item gets a white outline.
 */
public class TopBar extends LinearLayout {

    public static final int HEIGHT = 36;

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
            "Home", "TV", "Filmes", "Series", "Novos & Recentes", "Watch List"
    };

    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final View[] items = new View[LABELS.length];
    private final TextView[] labels = new TextView[LABELS.length];
    private final View[] markers = new View[LABELS.length];
    private final Listener listener;

    public TopBar(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        setOrientation(LinearLayout.HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(Ui.px(22), 0, Ui.px(10), 0);

        TextView logo = Ui.label(context, "PRIME ON", 11.5f, Ui.TEXT, true);
        logo.setLetterSpacing(0.03f);
        logo.setPadding(Ui.px(5), Ui.px(5), Ui.px(5), Ui.px(5));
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
        addView(logo, Ui.lp(WRAP, WRAP));

        for (int i = 0; i < LABELS.length; i++) {
            final int index = i;
            LinearLayout item = Ui.column(context);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setPadding(Ui.px(5), Ui.px(3), Ui.px(5), Ui.px(3));
            item.setBackground(Ui.navBackground());
            item.setFocusable(true);
            item.setFocusableInTouchMode(false);
            item.setClickable(true);
            Ui.hover(item);

            TextView label = Ui.label(context, LABELS[i], 7.3f, Ui.TEXT_DIM, false);
            item.addView(label, Ui.lp(WRAP, WRAP));

            View marker = new View(context);
            marker.setBackgroundColor(Ui.TEXT);
            marker.setVisibility(View.GONE);
            LinearLayout.LayoutParams markerParams = Ui.lp(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.px(1)));
            markerParams.topMargin = Ui.px(2.5f);
            item.addView(marker, markerParams);

            item.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (TopBar.this.listener != null) {
                        TopBar.this.listener.onSection(index);
                    }
                }
            });
            LinearLayout.LayoutParams itemParams = Ui.lp(WRAP, WRAP);
            itemParams.leftMargin = Ui.px(i == 0 ? 12 : 4);
            addView(item, itemParams);
            items[i] = item;
            labels[i] = label;
            markers[i] = marker;
        }

        addView(new View(context), Ui.lp(0, 1, 1f));

        LinearLayout search = Ui.row(context);
        search.setPadding(Ui.px(6), Ui.px(4), Ui.px(6), Ui.px(4));
        search.setBackground(Ui.navBackground());
        search.setFocusable(true);
        search.setFocusableInTouchMode(false);
        search.setClickable(true);
        Ui.hover(search);
        ImageView searchIcon = new ImageView(context);
        searchIcon.setImageDrawable(new IconDrawable(IconDrawable.SEARCH, Ui.TEXT_DIM, Ui.px(1.3f)));
        searchIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        search.addView(searchIcon, Ui.lp(Ui.px(9), Ui.px(9)));
        TextView searchLabel = Ui.label(context, "Buscar", 7f, Ui.TEXT_DIM, false);
        LinearLayout.LayoutParams searchLabelParams = Ui.lp(WRAP, WRAP);
        searchLabelParams.leftMargin = Ui.px(3);
        search.addView(searchLabel, searchLabelParams);
        search.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onSearch();
                }
            }
        });
        LinearLayout.LayoutParams searchParams = Ui.lp(WRAP, WRAP);
        searchParams.leftMargin = Ui.px(4);
        addView(search, searchParams);

        ImageView bell = Ui.iconButton(context, IconDrawable.BELL, 10, 20, Ui.TEXT);
        bell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onNotifications();
                }
            }
        });
        LinearLayout.LayoutParams bellParams = Ui.lp(Ui.px(20), Ui.px(20));
        bellParams.leftMargin = Ui.px(4);
        addView(bell, bellParams);

        ImageView profile = Ui.iconButton(context, IconDrawable.PROFILE, 10, 20, Ui.TEXT);
        profile.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onProfile();
                }
            }
        });
        LinearLayout.LayoutParams profileParams = Ui.lp(Ui.px(20), Ui.px(20));
        profileParams.leftMargin = Ui.px(2);
        addView(profile, profileParams);

        setActive(SECTION_NONE);
    }

    /** Highlights the section the current screen belongs to. */
    public void setActive(int section) {
        for (int i = 0; i < items.length; i++) {
            boolean on = i == section;
            labels[i].setTextColor(on ? Ui.TEXT : Ui.TEXT_DIM);
            labels[i].setTypeface(Typeface.create("sans-serif",
                    on ? Typeface.BOLD : Typeface.NORMAL));
            markers[i].setVisibility(on ? View.VISIBLE : View.GONE);
        }
    }

    /** Moves the D-pad focus to a section (used when a screen opens from the keyboard). */
    public void focusSection(int section) {
        if (section >= 0 && section < items.length) {
            items[section].requestFocus();
        }
    }
}
