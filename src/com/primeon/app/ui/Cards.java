package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.primeon.app.net.ImageLoader;

/**
 * Builders for the grid cards.
 * <p>
 * Channel / episode card (reference image 1): translucent rounded card, logo centred in the
 * upper area and the name in white below it.<br>
 * Poster card (reference image 2): full-bleed poster with rounded corners, blue rating badge
 * at the top-left and the title overlaid at the bottom.
 */
public final class Cards {

    /** Card height relative to the card width. */
    public static final float CHANNEL_RATIO = 0.956f;
    public static final float POSTER_RATIO = 1.481f;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    public static final class Card {
        public FrameLayout root;
        public ImageView image;
        public TextView placeholder;
        public TextView title;
        public TextView badge;
        public ImageView heart;
        public View progress;
        public View border;
        public int kind;
        /** True for cards laid out by a GridView (the height follows the column width). */
        public boolean grid;
    }

    private Cards() {
    }

    private static FrameLayout.LayoutParams frame(int width, int height, int gravity) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(width, height);
        p.gravity = gravity;
        return p;
    }

    private static View border(Context context, float radius) {
        View v = new View(context);
        v.setBackground(Ui.shape(0x00000000, radius, Color.WHITE, 1.6f));
        v.setVisibility(View.GONE);
        return v;
    }

    private static ImageView heart(Context context) {
        ImageView v = new ImageView(context);
        v.setImageDrawable(new IconDrawable(IconDrawable.HEART_FILLED, Color.WHITE, 0));
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setBackground(Ui.circle(0x99000000));
        v.setPadding(Ui.px(2), Ui.px(2), Ui.px(2), Ui.px(2));
        v.setVisibility(View.GONE);
        return v;
    }

    /** Card used for live channels and episodes: picture on top, name below. */
    public static Card channel(Context context) {
        Card card = new Card();
        card.root = new FrameLayout(context);
        card.root.setBackground(Ui.shape(Ui.GLASS, 3, 0, 0));

        card.placeholder = Ui.label(context, "", 15, 0x55FFFFFF, true);
        card.placeholder.setGravity(Gravity.CENTER);
        card.placeholder.setPadding(0, 0, 0, Ui.px(18));
        card.root.addView(card.placeholder, frame(MATCH, MATCH, Gravity.CENTER));

        card.image = new ImageView(context);
        card.image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.image.setPadding(Ui.px(6), Ui.px(6), Ui.px(6), Ui.px(23));
        card.root.addView(card.image, frame(MATCH, MATCH, Gravity.CENTER));

        card.title = Ui.label(context, "", 9.5f, Ui.TEXT, false);
        card.title.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        card.title.setLineSpacing(0f, 0.92f);
        Ui.ellipsize(card.title, 2);
        card.title.setPadding(Ui.px(3), 0, Ui.px(3), Ui.px(4));
        card.root.addView(card.title, frame(MATCH, Ui.px(25), Gravity.BOTTOM));

        card.heart = heart(context);
        FrameLayout.LayoutParams heartParams = frame(Ui.px(10), Ui.px(10),
                Gravity.TOP | Gravity.END);
        heartParams.setMargins(0, Ui.px(3), Ui.px(3), 0);
        card.root.addView(card.heart, heartParams);

        card.border = border(context, 3);
        card.root.addView(card.border, frame(MATCH, MATCH, Gravity.CENTER));
        card.kind = PosterItem.KIND_CHANNEL;
        card.grid = true;
        return card;
    }

    /** Poster card used for movies and series. */
    public static Card poster(Context context) {
        Card card = new Card();
        card.root = new FrameLayout(context);
        card.root.setBackground(Ui.shape(0xFF111118, 3, 0, 0));
        Ui.roundClip(card.root, 3);

        card.placeholder = Ui.label(context, "", 13, 0x55FFFFFF, true);
        card.placeholder.setGravity(Gravity.CENTER);
        card.root.addView(card.placeholder, frame(MATCH, MATCH, Gravity.CENTER));

        card.image = new ImageView(context);
        card.image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        card.root.addView(card.image, frame(MATCH, MATCH, Gravity.CENTER));

        View shade = new View(context);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, 0x00000000, 0xE6000000}));
        card.root.addView(shade, frame(MATCH, Ui.px(66), Gravity.BOTTOM));

        card.title = Ui.label(context, "", 10.5f, Ui.TEXT, false);
        card.title.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        card.title.setLineSpacing(0f, 0.94f);
        Ui.ellipsize(card.title, 2);
        card.title.setPadding(Ui.px(5), 0, Ui.px(5), Ui.px(6));
        card.root.addView(card.title, frame(MATCH, WRAP, Gravity.BOTTOM));

        card.badge = Ui.label(context, "", 8.5f, Color.WHITE, true);
        card.badge.setBackground(Ui.shape(Ui.RATING, 2.5f, 0, 0));
        card.badge.setPadding(Ui.px(4), Ui.px(2), Ui.px(4), Ui.px(2));
        FrameLayout.LayoutParams badgeParams = frame(WRAP, WRAP, Gravity.TOP | Gravity.START);
        badgeParams.setMargins(Ui.px(2), Ui.px(2), 0, 0);
        card.root.addView(card.badge, badgeParams);

        card.heart = heart(context);
        FrameLayout.LayoutParams heartParams = frame(Ui.px(11), Ui.px(11),
                Gravity.TOP | Gravity.END);
        heartParams.setMargins(0, Ui.px(3), Ui.px(3), 0);
        card.root.addView(card.heart, heartParams);

        card.progress = new View(context);
        card.progress.setBackgroundColor(Ui.BRAND);
        card.progress.setVisibility(View.GONE);
        card.root.addView(card.progress, frame(0, Ui.px(2.5f), Gravity.BOTTOM | Gravity.START));

        card.border = border(context, 3);
        card.root.addView(card.border, frame(MATCH, MATCH, Gravity.CENTER));
        card.kind = PosterItem.KIND_MOVIE;
        card.grid = true;
        return card;
    }

    /** Poster tile of the home rows: picture only (plus favourite / progress markers). */
    public static Card tile(Context context, int widthPx, int heightPx) {
        Card card = new Card();
        card.root = new FrameLayout(context);
        card.root.setBackground(Ui.shape(0xFF111118, 2.5f, 0, 0));
        Ui.roundClip(card.root, 2.5f);

        card.placeholder = Ui.label(context, "", 11, 0x55FFFFFF, true);
        card.placeholder.setGravity(Gravity.CENTER);
        card.root.addView(card.placeholder, frame(MATCH, MATCH, Gravity.CENTER));

        card.image = new ImageView(context);
        card.image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        card.root.addView(card.image, frame(MATCH, MATCH, Gravity.CENTER));

        card.heart = heart(context);
        FrameLayout.LayoutParams heartParams = frame(Ui.px(10), Ui.px(10),
                Gravity.TOP | Gravity.END);
        heartParams.setMargins(0, Ui.px(3), Ui.px(3), 0);
        card.root.addView(card.heart, heartParams);

        card.progress = new View(context);
        card.progress.setBackgroundColor(Ui.BRAND);
        card.progress.setVisibility(View.GONE);
        card.root.addView(card.progress, frame(0, Ui.px(2.5f), Gravity.BOTTOM | Gravity.START));

        card.border = border(context, 2.5f);
        card.root.addView(card.border, frame(MATCH, MATCH, Gravity.CENTER));
        card.root.setLayoutParams(new LinearLayout.LayoutParams(widthPx, heightPx));
        card.kind = PosterItem.KIND_MOVIE;
        return card;
    }

    /** Binds an item to a card and sizes it for the grid column width. */
    public static void bind(Card card, PosterItem item, int widthPx) {
        boolean channel = card.kind == PosterItem.KIND_CHANNEL;
        if (card.grid && widthPx > 0) {
            float ratio = channel ? CHANNEL_RATIO : POSTER_RATIO;
            card.root.setLayoutParams(new AbsListView.LayoutParams(MATCH,
                    Math.round(widthPx * ratio)));
        }
        String name = item.title == null ? "" : item.title;
        if (card.title != null) {
            card.title.setText(name);
        }
        if (card.placeholder != null) {
            card.placeholder.setText(initials(name));
        }
        if (card.badge != null) {
            if (item.rating == null || item.rating.length() == 0) {
                card.badge.setVisibility(View.GONE);
            } else {
                card.badge.setVisibility(View.VISIBLE);
                card.badge.setText(item.rating);
            }
        }
        if (card.heart != null) {
            card.heart.setVisibility(item.favorite ? View.VISIBLE : View.GONE);
        }
        if (card.progress != null) {
            if (item.progress > 0f) {
                card.progress.setVisibility(View.VISIBLE);
                FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) card.progress.getLayoutParams();
                p.width = Math.round(Math.max(1, widthPx) * Math.min(1f, item.progress));
                card.progress.setLayoutParams(p);
            } else {
                card.progress.setVisibility(View.GONE);
            }
        }
        if (card.image != null) {
            ImageLoader.load(card.image, item.image);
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

    public static void clickable(Card card, View.OnClickListener click,
                                 View.OnLongClickListener longClick) {
        Ui.focusable(card.root, card.border);
        card.root.setOnClickListener(click);
        card.root.setOnLongClickListener(longClick);
    }
}
