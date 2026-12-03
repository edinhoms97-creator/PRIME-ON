package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.primeon.app.net.ImageLoader;

/** Builders for the grid cards (channel logo card, poster card and the big section button). */
public final class Cards {

    public static final int CHANNEL_HEIGHT = 104;
    public static final int POSTER_HEIGHT = 168;

    public static final class Card {
        public FrameLayout root;
        public ImageView image;
        public TextView placeholder;
        public TextView title;
        public TextView badge;
        public TextView tag;
        public View border;
    }

    private Cards() {
    }

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private static View border(Context context) {
        View v = new View(context);
        v.setBackground(Ui.shape(0x00000000, 6, Color.WHITE, 2));
        v.setVisibility(View.GONE);
        return v;
    }

    /** Card used for live channels: logo on top, name below (like the reference screenshot). */
    public static Card channel(Context context) {
        Card card = new Card();
        card.root = new FrameLayout(context);
        card.root.setBackground(Ui.shape(Ui.CARD, 6, 0, 0));

        LinearLayout col = Ui.column(context);
        col.setGravity(Gravity.CENTER);

        FrameLayout imageWrap = new FrameLayout(context);
        card.placeholder = Ui.label(context, "", 22, Ui.TEXT_FAINT, true);
        card.placeholder.setGravity(Gravity.CENTER);
        imageWrap.addView(card.placeholder, new FrameLayout.LayoutParams(MATCH, MATCH));
        card.image = new ImageView(context);
        card.image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imageWrap.addView(card.image, new FrameLayout.LayoutParams(MATCH, MATCH));
        imageWrap.setLayoutParams(Ui.lp(MATCH, Ui.px(58)));

        card.title = Ui.label(context, "", 11, Ui.TEXT, false);
        card.title.setGravity(Gravity.CENTER);
        Ui.ellipsize(card.title, 2);
        LinearLayout.LayoutParams titleParams = Ui.lp(MATCH, WRAP);
        titleParams.topMargin = Ui.px(4);
        card.title.setLayoutParams(titleParams);

        col.addView(imageWrap);
        col.addView(card.title);

        FrameLayout.LayoutParams contentParams = new FrameLayout.LayoutParams(MATCH, MATCH);
        Ui.margins(contentParams, 6, 6, 6, 4);
        card.root.addView(col, contentParams);

        card.border = border(context);
        card.root.addView(card.border, new FrameLayout.LayoutParams(MATCH, MATCH));
        card.root.setLayoutParams(new AbsListView.LayoutParams(MATCH, Ui.px(CHANNEL_HEIGHT)));
        return card;
    }

    /** Poster card used for movies and series: poster, rating badge and title. */
    public static Card poster(Context context) {
        Card card = new Card();
        card.root = new FrameLayout(context);
        card.root.setBackground(Ui.shape(Ui.CARD, 6, 0, 0));

        LinearLayout col = Ui.column(context);

        FrameLayout imageWrap = new FrameLayout(context);
        card.placeholder = Ui.label(context, "", 16, Ui.TEXT_FAINT, true);
        card.placeholder.setGravity(Gravity.CENTER);
        imageWrap.addView(card.placeholder, new FrameLayout.LayoutParams(MATCH, MATCH));
        card.image = new ImageView(context);
        card.image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        card.image.setBackgroundColor(0xFF111118);
        imageWrap.addView(card.image, new FrameLayout.LayoutParams(MATCH, MATCH));
        imageWrap.setLayoutParams(Ui.lp(MATCH, Ui.px(124)));

        card.title = Ui.label(context, "", 11, Ui.TEXT, false);
        card.title.setGravity(Gravity.CENTER_HORIZONTAL);
        Ui.ellipsize(card.title, 2);
        LinearLayout.LayoutParams titleParams = Ui.lp(MATCH, WRAP);
        titleParams.topMargin = Ui.px(4);
        card.title.setLayoutParams(titleParams);

        col.addView(imageWrap);
        col.addView(card.title);

        FrameLayout.LayoutParams contentParams = new FrameLayout.LayoutParams(MATCH, MATCH);
        Ui.margins(contentParams, 4, 4, 4, 4);
        card.root.addView(col, contentParams);

        card.badge = Ui.label(context, "", 10, Color.WHITE, true);
        card.badge.setBackground(Ui.shape(Ui.RATING, 4, 0, 0));
        card.badge.setPadding(Ui.px(5), Ui.px(2), Ui.px(5), Ui.px(2));
        FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        badgeParams.gravity = Gravity.TOP | Gravity.START;
        badgeParams.setMargins(Ui.px(8), Ui.px(8), 0, 0);
        card.root.addView(card.badge, badgeParams);

        card.tag = Ui.label(context, "", 9, Ui.TEXT_DIM, true);
        card.tag.setBackground(Ui.shape(0xCC000000, 4, 0, 0));
        card.tag.setPadding(Ui.px(4), Ui.px(1), Ui.px(4), Ui.px(1));
        FrameLayout.LayoutParams tagParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        tagParams.gravity = Gravity.TOP | Gravity.END;
        tagParams.setMargins(0, Ui.px(8), Ui.px(8), 0);
        card.root.addView(card.tag, tagParams);

        card.border = border(context);
        card.root.addView(card.border, new FrameLayout.LayoutParams(MATCH, MATCH));
        card.root.setLayoutParams(new AbsListView.LayoutParams(MATCH, Ui.px(POSTER_HEIGHT)));
        return card;
    }

    /** First item of the Movies/Series grid: the button that opens the folder browser. */
    public static Card button(Context context, String label) {
        Card card = new Card();
        card.root = new FrameLayout(context);
        card.root.setBackground(Ui.shape(Ui.ACCENT, 6, 0, 0));

        LinearLayout col = Ui.column(context);
        col.setGravity(Gravity.CENTER);

        ImageView icon = new ImageView(context);
        icon.setImageDrawable(new IconDrawable(IconDrawable.FOLDER, Color.WHITE, Ui.px(2)));
        icon.setLayoutParams(Ui.lp(Ui.px(46), Ui.px(46)));

        card.title = Ui.label(context, label, 17, Color.WHITE, true);
        card.title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = Ui.lp(MATCH, WRAP);
        titleParams.topMargin = Ui.px(8);
        card.title.setLayoutParams(titleParams);

        col.addView(icon);
        col.addView(card.title);
        card.root.addView(col, new FrameLayout.LayoutParams(MATCH, MATCH));

        card.border = border(context);
        card.root.addView(card.border, new FrameLayout.LayoutParams(MATCH, MATCH));
        card.root.setLayoutParams(new AbsListView.LayoutParams(MATCH, Ui.px(POSTER_HEIGHT)));
        return card;
    }

    public static void bind(Card card, String title, String imageUrl, String rating, String tag) {
        String name = title == null ? "" : title;
        card.title.setText(name);
        if (card.placeholder != null) {
            card.placeholder.setText(initials(name));
        }
        if (card.badge != null) {
            if (rating == null || rating.length() == 0) {
                card.badge.setVisibility(View.GONE);
            } else {
                card.badge.setVisibility(View.VISIBLE);
                card.badge.setText(rating);
            }
        }
        if (card.tag != null) {
            if (tag == null || tag.length() == 0) {
                card.tag.setVisibility(View.GONE);
            } else {
                card.tag.setVisibility(View.VISIBLE);
                card.tag.setText(tag);
            }
        }
        if (card.image != null) {
            ImageLoader.load(card.image, imageUrl);
        }
        if (card.border != null) {
            card.border.setVisibility(View.GONE);
        }
    }

    private static String initials(String name) {
        String n = name == null ? "" : name.trim();
        if (n.length() == 0) {
            return "";
        }
        String[] parts = n.split("\\s+");
        if (parts.length >= 2) {
            return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
        }
        return n.substring(0, Math.min(3, n.length())).toUpperCase();
    }

    public static void clickable(Card card, View.OnClickListener listener) {
        Ui.focusable(card.root, card.border);
        card.root.setOnClickListener(listener);
    }
}
