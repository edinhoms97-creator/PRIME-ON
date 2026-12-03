package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.primeon.app.net.ImageLoader;

import java.util.Locale;

/**
 * Builders for the grid cards. The artwork keeps its real colours; every other element
 * (card background, pills, titles, rings, progress bars) is black, white or gray.
 * <ul>
 * <li>{@link #STYLE_CHANNEL} (TV, reference image 2): graphite card with a soft diagonal
 * light, the "AO VIVO" pill on the top-right corner, the logo in the middle and, at the
 * bottom, "001 | NAME", the programme that is on now and its progress bar;</li>
 * <li>{@link #STYLE_OVER} (Filmes, image 3): full-bleed poster, "IMDb" pill above the
 * title; the focused card shows the title centred and larger, the year and the rating on
 * the bottom row and the rating on the top-right corner;</li>
 * <li>{@link #STYLE_UNDER} (Séries, image 4): poster with the title over the artwork, the
 * pill on the top-right corner and the title under the card;</li>
 * <li>{@link #STYLE_HOME} (Home, image 1): poster with the title over the artwork and a
 * small gray caption under it (white when the card has the focus).</li>
 * </ul>
 * The focus ring of the poster cards is drawn outside the picture, with a dark gap and a
 * soft glow, exactly like in the reference images; the picture itself does not change size.
 */
public final class Cards {

    public static final int STYLE_CHANNEL = 0;
    public static final int STYLE_OVER = 1;
    public static final int STYLE_UNDER = 2;
    public static final int STYLE_HOME = 3;

    /** Height of the picture relative to the card width. */
    public static final float CHANNEL_RATIO = 1.158f;
    public static final float OVER_RATIO = 1.447f;
    public static final float UNDER_RATIO = 1.394f;
    public static final float HOME_RATIO = 1.076f;

    public static final float TITLE_HEIGHT = 13f;
    public static final float HOME_TITLE_HEIGHT = 12f;

    private static final float RADIUS = 3.8f;
    private static final float CHANNEL_RADIUS = 6.5f;
    /** Dark gap between the picture and the focus ring, and the width of the ring. */
    private static final float RING_GAP = 1.4f;
    private static final float RING_WIDTH = 1.2f;
    private static final float GLOW_EXTRA = 1.6f;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    public static final class Card {
        public FrameLayout root;
        /** Picture box (rounded and clipped) with the badges and the title over it. */
        public FrameLayout frame;
        public ImageView image;
        public TextView placeholder;
        public View shade;
        /** Title over the artwork (all poster styles). */
        public TextView over;
        /** Title under the card (Séries, Home). */
        public TextView title;
        public TextView badgeTop;
        public TextView badgeBottom;
        public LinearLayout metaRow;
        public TextView metaYear;
        public TextView metaRating;
        public TextView tag;
        public ImageView mark;
        public View glow;
        public View border;
        /** Channel card: "AO VIVO" pill and the programme that is on now. */
        public TextView live;
        public TextView programme;
        public View progressBack;
        public View progress;
        public int style;
        /** True for cards laid out by a GridView (the height follows the column width). */
        public boolean grid = true;
        public int widthPx;
        public int heightPx;
        public String bottomBadgeText = "";
        public String topBadgeText = "";
        public boolean hasMeta;
        /** Text currently bound (the focus effect re-fits the title of the Filmes cards). */
        public String name = "";
    }

    private Cards() {
    }

    public static float ratio(int style) {
        switch (style) {
            case STYLE_CHANNEL:
                return CHANNEL_RATIO;
            case STYLE_OVER:
                return OVER_RATIO;
            case STYLE_HOME:
                return HOME_RATIO;
            default:
                return UNDER_RATIO;
        }
    }

    /** Total height of a card of {@code widthPx} (picture plus the title under it). */
    public static int heightFor(int style, int widthPx) {
        int image = Math.round(widthPx * ratio(style));
        if (style == STYLE_UNDER) {
            return image + Ui.px(TITLE_HEIGHT);
        }
        if (style == STYLE_HOME) {
            return image + Ui.px(HOME_TITLE_HEIGHT);
        }
        return image;
    }

    private static FrameLayout.LayoutParams frame(int width, int height, int gravity) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(width, height);
        p.gravity = gravity;
        return p;
    }

    /** Small rounded label; {@code padX} / {@code padY} are design units. */
    private static TextView pill(Context context, String text, float size, int color,
                                 int background, float radius, float padX, float padY) {
        TextView t = Ui.label(context, text, size, color, false);
        t.setBackground(Ui.shape(background, radius, 0, 0));
        t.setPadding(Ui.px(padX), Ui.px(padY), Ui.px(padX), Ui.px(padY));
        t.setSingleLine(true);
        return t;
    }

    /** White bookmark on a dark disc: the item is in the Watch List. */
    private static ImageView mark(Context context, float size) {
        ImageView v = new ImageView(context);
        v.setImageDrawable(new IconDrawable(IconDrawable.BOOKMARK_FILLED, Color.WHITE, 0));
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setBackground(Ui.circle(0xB0000000));
        v.setPadding(Ui.px(2), Ui.px(2), Ui.px(2), Ui.px(2));
        v.setVisibility(View.GONE);
        return v;
    }

    private static GradientDrawable channelBackground() {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF3E4146, 0xFF2A2C30});
        d.setCornerRadius(Ui.px(CHANNEL_RADIUS));
        d.setStroke(Math.max(1, Ui.px(0.4f)), 0x26FFFFFF);
        return d;
    }

    /** Dark gradient over the lower part of a poster, so the title stays readable. */
    private static android.graphics.drawable.Drawable bottomShade(final boolean strong) {
        // GradientDrawable only takes evenly spaced stops before API 29: draw it directly
        return new android.graphics.drawable.Drawable() {
            private final android.graphics.Paint paint = new android.graphics.Paint();

            @Override
            public void draw(android.graphics.Canvas canvas) {
                android.graphics.Rect b = getBounds();
                paint.setShader(new android.graphics.LinearGradient(0, b.top, 0, b.bottom,
                        strong ? new int[]{0x00000000, 0x00000000, 0xB3000000, 0xF0000000}
                                : new int[]{0x00000000, 0x00000000, 0x99000000},
                        strong ? new float[]{0f, 0.42f, 0.78f, 1f} : new float[]{0f, 0.5f, 1f},
                        android.graphics.Shader.TileMode.CLAMP));
                canvas.drawRect(b, paint);
            }

            @Override
            public void setAlpha(int alpha) {
                paint.setAlpha(alpha);
            }

            @Override
            public void setColorFilter(android.graphics.ColorFilter filter) {
                paint.setColorFilter(filter);
            }

            @Override
            public int getOpacity() {
                return android.graphics.PixelFormat.TRANSLUCENT;
            }
        };
    }

    // ------------------------------------------------------------------ channel card

    /** Card used for live channels (TV grid). */
    public static Card channel(Context context) {
        Card card = new Card();
        card.style = STYLE_CHANNEL;
        card.root = new FrameLayout(context);
        card.root.setClipChildren(false);
        card.root.setBackground(channelBackground());
        card.frame = card.root;

        card.placeholder = Ui.label(context, "", 13, 0x55FFFFFF, true);
        card.placeholder.setGravity(Gravity.CENTER);
        card.placeholder.setPadding(0, 0, 0, Ui.px(30));
        card.root.addView(card.placeholder, frame(MATCH, MATCH, Gravity.CENTER));

        card.image = new ImageView(context);
        card.image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.image.setPadding(Ui.px(14), Ui.px(16), Ui.px(14), Ui.px(34));
        card.root.addView(card.image, frame(MATCH, MATCH, Gravity.CENTER));

        card.live = pill(context, "AO VIVO", 7.3f, Ui.TEXT, 0xE6000000, 6f, 2.5f, 1.6f);
        GradientDrawable dot = Ui.circle(Color.WHITE);
        int dotSize = Ui.px(2.4f);
        dot.setBounds(0, 0, dotSize, dotSize);
        card.live.setCompoundDrawables(dot, null, null, null);
        card.live.setCompoundDrawablePadding(Ui.px(2));
        FrameLayout.LayoutParams liveParams = frame(WRAP, WRAP, Gravity.TOP | Gravity.END);
        liveParams.setMargins(0, Ui.px(4.7f), Ui.px(3.75f), 0);
        card.root.addView(card.live, liveParams);

        card.title = Ui.medium(context, "", 9.8f, Ui.TEXT);
        card.title.setSingleLine(true);
        card.title.setEllipsize(TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams titleParams = frame(MATCH, WRAP, Gravity.BOTTOM | Gravity.START);
        titleParams.setMargins(Ui.px(6), 0, Ui.px(6), Ui.px(20.5f));
        card.root.addView(card.title, titleParams);

        card.programme = Ui.label(context, "", 7f, Ui.TEXT_DIM, false);
        card.programme.setSingleLine(true);
        card.programme.setEllipsize(TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams programmeParams = frame(MATCH, WRAP,
                Gravity.BOTTOM | Gravity.START);
        programmeParams.setMargins(Ui.px(6), 0, Ui.px(6), Ui.px(10));
        card.root.addView(card.programme, programmeParams);

        card.mark = mark(context, 8);
        FrameLayout.LayoutParams markParams = frame(Ui.px(8), Ui.px(8), Gravity.TOP | Gravity.START);
        markParams.setMargins(Ui.px(4), Ui.px(4.7f), 0, 0);
        card.root.addView(card.mark, markParams);

        card.progressBack = new View(context);
        card.progressBack.setBackgroundColor(0x59FFFFFF);
        FrameLayout.LayoutParams trackParams = frame(MATCH, Ui.px(2.3f), Gravity.BOTTOM);
        trackParams.setMargins(Ui.px(6), 0, Ui.px(6), Ui.px(5.6f));
        card.root.addView(card.progressBack, trackParams);
        card.progress = new View(context);
        card.progress.setBackgroundColor(Color.WHITE);
        card.progress.setVisibility(View.GONE);
        FrameLayout.LayoutParams progressParams = frame(0, Ui.px(2.3f), Gravity.BOTTOM | Gravity.START);
        progressParams.setMargins(Ui.px(6), 0, Ui.px(6), Ui.px(5.6f));
        card.root.addView(card.progress, progressParams);

        // glow outside the card, white ring on its edge
        int g = Ui.px(GLOW_EXTRA);
        card.glow = new View(context);
        card.glow.setBackground(Ui.shape(0x00000000, CHANNEL_RADIUS + GLOW_EXTRA, 0x40FFFFFF, 3.2f));
        card.glow.setVisibility(View.GONE);
        FrameLayout.LayoutParams glowParams = frame(MATCH, MATCH, Gravity.CENTER);
        glowParams.setMargins(-g, -g, -g, -g);
        card.root.addView(card.glow, glowParams);
        card.border = new View(context);
        card.border.setBackground(Ui.ring(CHANNEL_RADIUS - 0.6f, RING_WIDTH));
        card.border.setVisibility(View.GONE);
        card.root.addView(card.border, frame(MATCH, MATCH, Gravity.CENTER));
        return card;
    }

    // ------------------------------------------------------------------ poster cards

    private static Card poster(Context context, int style) {
        Card card = new Card();
        card.style = style;
        boolean over = style == STYLE_OVER;
        boolean under = style == STYLE_UNDER;
        boolean home = style == STYLE_HOME;

        card.root = new FrameLayout(context);
        card.root.setClipChildren(false);
        card.frame = new FrameLayout(context);
        card.frame.setBackground(Ui.shape(Ui.CARD, RADIUS, 0, 0));
        Ui.roundClip(card.frame, RADIUS);
        card.root.addView(card.frame, frame(MATCH, 0, Gravity.TOP));

        card.placeholder = Ui.label(context, "", 12, 0x55FFFFFF, true);
        card.placeholder.setGravity(Gravity.CENTER);
        card.frame.addView(card.placeholder, frame(MATCH, MATCH, Gravity.CENTER));

        card.image = new ImageView(context);
        card.image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        card.frame.addView(card.image, frame(MATCH, MATCH, Gravity.CENTER));

        card.shade = new View(context);
        card.shade.setBackground(bottomShade(over));
        card.frame.addView(card.shade, frame(MATCH, MATCH, Gravity.BOTTOM));

        // title over the artwork
        card.over = Ui.label(context, "", over ? 9.8f : (home ? 9.8f : 8.5f), Ui.TEXT, over || home);
        card.over.setMaxLines(over ? 1 : 2);
        card.over.setEllipsize(TextUtils.TruncateAt.END);
        card.over.setGravity(over ? Gravity.START : Gravity.CENTER_HORIZONTAL);
        if (!over) {
            card.over.setLetterSpacing(home ? 0.01f : 0.06f);
        }
        FrameLayout.LayoutParams overParams = frame(MATCH, WRAP, Gravity.BOTTOM | Gravity.START);
        overParams.bottomMargin = Ui.px(over ? 3.2f : (home ? 3.6f : 12.5f));
        card.frame.addView(card.over, overParams);

        if (over) {
            card.badgeBottom = pill(context, "", 7.2f, Ui.TEXT, 0xE63A3D42, 2.8f, 3.7f, 2.4f);
            card.frame.addView(card.badgeBottom, frame(WRAP, WRAP, Gravity.BOTTOM | Gravity.START));

            card.metaRow = Ui.row(context);
            card.metaRow.setVisibility(View.GONE);
            card.metaYear = Ui.label(context, "", 8f, Ui.TEXT, false);
            card.metaRow.addView(card.metaYear, Ui.lp(0, WRAP, 1f));
            card.metaRating = Ui.label(context, "", 8f, Ui.TEXT, true);
            card.metaRating.setGravity(Gravity.END);
            card.metaRow.addView(card.metaRating, Ui.lp(WRAP, WRAP));
            card.frame.addView(card.metaRow, frame(MATCH, WRAP, Gravity.BOTTOM | Gravity.START));
        } else {
            // title under the card
            card.title = Ui.label(context, "", home ? 6.4f : 8f, home ? Ui.TEXT_FAINT : Ui.TEXT,
                    true);
            card.title.setSingleLine(true);
            card.title.setEllipsize(TextUtils.TruncateAt.END);
            card.title.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            card.title.setLetterSpacing(home ? 0.05f : 0.01f);
            card.title.setPadding(0, Ui.px(home ? 3.9f : 4.8f), 0, 0);
            card.root.addView(card.title, frame(MATCH, 0, Gravity.BOTTOM));
        }

        // pill on the top-right corner
        card.badgeTop = pill(context, "", over ? 7.2f : 6f, Ui.TEXT, 0xFF5C5F64, over ? 2.8f : 2.2f,
                over ? 3.7f : 3f, over ? 2.4f : 0.8f);
        card.badgeTop.setVisibility(View.GONE);
        FrameLayout.LayoutParams topParams = frame(WRAP, WRAP, Gravity.TOP | Gravity.END);
        topParams.setMargins(0, Ui.px(3.75f), Ui.px(over ? 4.7f : 4f), 0);
        card.frame.addView(card.badgeTop, topParams);

        // type tag on the top-left corner (mixed grids)
        card.tag = pill(context, "", 5.6f, Ui.TEXT, 0xB3000000, 2.6f, 3f, 1.2f);
        card.tag.setVisibility(View.GONE);
        FrameLayout.LayoutParams tagParams = frame(WRAP, WRAP, Gravity.TOP | Gravity.START);
        tagParams.setMargins(Ui.px(4), Ui.px(4), 0, 0);
        card.frame.addView(card.tag, tagParams);

        card.mark = mark(context, 8);
        FrameLayout.LayoutParams markParams = frame(Ui.px(8), Ui.px(8), Gravity.TOP | Gravity.START);
        markParams.setMargins(Ui.px(4), Ui.px(4), 0, 0);
        card.frame.addView(card.mark, markParams);

        // focus ring and glow: drawn outside the picture (negative margins)
        int m = Ui.px(RING_GAP + RING_WIDTH);
        int g = Ui.px(RING_GAP + RING_WIDTH + GLOW_EXTRA);
        card.glow = new View(context);
        card.glow.setBackground(Ui.shape(0x00000000, RADIUS + RING_GAP + RING_WIDTH + GLOW_EXTRA,
                0x38FFFFFF, 3.2f));
        card.glow.setVisibility(View.GONE);
        FrameLayout.LayoutParams glowParams = frame(MATCH, 0, Gravity.TOP);
        glowParams.setMargins(-g, -g, -g, -g);
        card.root.addView(card.glow, glowParams);
        card.border = new View(context);
        card.border.setBackground(Ui.ring(RADIUS + RING_GAP + RING_WIDTH / 2f, RING_WIDTH));
        card.border.setVisibility(View.GONE);
        FrameLayout.LayoutParams borderParams = frame(MATCH, 0, Gravity.TOP);
        borderParams.setMargins(-m, -m, -m, -m);
        card.root.addView(card.border, borderParams);
        return card;
    }

    public static Card create(Context context, int style) {
        return style == STYLE_CHANNEL ? channel(context) : poster(context, style);
    }

    /** Card of the home rows: the caller gives the width, the height follows. */
    public static Card tile(Context context, int style, int widthPx) {
        Card card = create(context, style);
        card.grid = false;
        card.root.setLayoutParams(new LinearLayout.LayoutParams(widthPx, heightFor(style, widthPx)));
        return card;
    }

    // ------------------------------------------------------------------ binding

    /** Binds an item to a card and sizes it for the grid column width. */
    public static void bind(Card card, PosterItem item, int widthPx) {
        int w = widthPx > 0 ? widthPx : card.widthPx;
        if (w <= 0) {
            w = Ui.px(80);
        }
        int imageHeight = Math.round(w * ratio(card.style));
        int total = heightFor(card.style, w);
        card.widthPx = w;
        card.heightPx = total;

        if (card.grid) {
            card.root.setLayoutParams(new AbsListView.LayoutParams(MATCH, total));
        } else if (card.root.getLayoutParams() != null) {
            ViewGroup.LayoutParams params = card.root.getLayoutParams();
            params.width = w;
            params.height = total;
            card.root.setLayoutParams(params);
        }
        if (card.style != STYLE_CHANNEL) {
            int m = Ui.px(RING_GAP + RING_WIDTH);
            int g = Ui.px(RING_GAP + RING_WIDTH + GLOW_EXTRA);
            setHeight(card.frame, imageHeight);
            setHeight(card.border, imageHeight + 2 * m);
            setHeight(card.glow, imageHeight + 2 * g);
            if (card.title != null) {
                setHeight(card.title, total - imageHeight);
            }
        }

        String name = item.title == null ? "" : item.title;
        card.name = name;
        if (card.placeholder != null) {
            card.placeholder.setText(initials(name));
        }
        boolean channelItem = item.kind == PosterItem.KIND_CHANNEL;
        if (card.image != null) {
            // a channel logo is wide: it is centred instead of cropped
            card.image.setScaleType(channelItem ? ImageView.ScaleType.FIT_CENTER
                    : ImageView.ScaleType.CENTER_CROP);
            card.image.setPadding(channelItem ? Ui.px(12) : 0, channelItem ? Ui.px(12) : 0,
                    channelItem ? Ui.px(12) : 0, channelItem ? Ui.px(12) : 0);
            card.frame.setBackground(channelItem ? channelBackground()
                    : Ui.shape(Ui.CARD, RADIUS, 0, 0));
            ImageLoader.load(card.image, item.image);
        }
        if (card.placeholder != null) {
            card.placeholder.setVisibility(card.style == STYLE_CHANNEL || !channelItem
                    ? View.VISIBLE : View.GONE);
        }

        if (card.style == STYLE_CHANNEL) {
            bindChannel(card, item, name, w);
        } else {
            bindPoster(card, item, name, w);
        }
        if (card.mark != null) {
            card.mark.setVisibility(item.favorite && item.tag.length() == 0
                    ? View.VISIBLE : View.GONE);
        }
        applyFocus(card, card.root.isFocused());
    }

    private static void setHeight(View view, int height) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params != null && params.height != height) {
            params.height = height;
            view.setLayoutParams(params);
        }
    }

    private static void bindChannel(Card card, PosterItem item, String name, int w) {
        String label = item.number > 0
                ? String.format(Locale.US, "%03d", item.number) + " | " + name : name;
        Ui.fitText(card.title, label, w - Ui.px(12), 9.8f, 6.6f);
        String programme = item.subtitle == null ? "" : item.subtitle;
        card.programme.setText(programme);
        card.programme.setVisibility(programme.length() > 0 ? View.VISIBLE : View.GONE);
        card.live.setVisibility(View.VISIBLE);
        if (item.fraction > 0f) {
            card.progress.setVisibility(View.VISIBLE);
            setWidth(card.progress, Math.round((w - Ui.px(12)) * Math.min(1f, item.fraction)));
        } else {
            card.progress.setVisibility(View.GONE);
        }
    }

    private static void bindPoster(Card card, PosterItem item, String name, int w) {
        boolean over = card.style == STYLE_OVER;
        boolean home = card.style == STYLE_HOME;
        String rating = item.rating == null ? "" : item.rating;
        String year = item.year == null ? "" : item.year;
        String caps = name.toUpperCase(Ui.PT_BR);

        if (over) {
            card.bottomBadgeText = rating.length() > 0 ? "IMDb " + rating
                    : (year.length() > 0 ? year : "");
            card.badgeBottom.setText(card.bottomBadgeText);
            card.topBadgeText = rating.length() > 0 ? "★ " + rating : "";
            card.badgeTop.setText(card.topBadgeText);
            card.metaYear.setText(year);
            card.metaRating.setText(rating.length() > 0 ? "★ " + rating : "");
            card.hasMeta = year.length() > 0 || rating.length() > 0;
        } else {
            fitLines(card.over, caps, w - Ui.px(8), home ? 9.8f : 8.5f, 5.6f);
            Ui.fitText(card.title, caps, w - Ui.px(4), home ? 6.4f : 8f, home ? 5f : 6f);
            card.topBadgeText = rating.length() > 0 ? "★ " + rating : year;
            card.badgeTop.setText(card.topBadgeText);
            card.badgeTop.setVisibility(card.topBadgeText.length() > 0 ? View.VISIBLE : View.GONE);
        }

        // type tag (mixed grids); the bookmark moves next to it when the item is saved
        String tag = item.tag == null ? "" : item.tag;
        card.tag.setText(tag);
        card.tag.setVisibility(tag.length() > 0 ? View.VISIBLE : View.GONE);
        if (tag.length() > 0) {
            IconDrawable saved = null;
            if (item.favorite) {
                saved = new IconDrawable(IconDrawable.BOOKMARK_FILLED, Color.WHITE, 0);
                saved.setBounds(0, 0, Ui.px(5), Ui.px(5));
            }
            card.tag.setCompoundDrawables(saved, null, null, null);
            card.tag.setCompoundDrawablePadding(Ui.px(2));
        }
    }

    /**
     * Fits a title of up to two lines: the size is reduced (down to {@code minUnits}) until
     * the text wraps without being cut.
     */
    private static void fitLines(TextView view, String text, int maxWidthPx, float maxUnits,
                                 float minUnits) {
        view.setText(text);
        TextPaint paint = view.getPaint();
        float size = maxUnits;
        for (; size > minUnits; size -= 0.5f) {
            paint.setTextSize(Ui.textSize(size));
            StaticLayout layout = StaticLayout.Builder
                    .obtain(text, 0, text.length(), paint, Math.max(1, maxWidthPx))
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setMaxLines(2)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .build();
            if (layout.getEllipsisCount(layout.getLineCount() - 1) == 0) {
                break;
            }
        }
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.textSize(size));
    }

    private static void setWidth(View view, int width) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params != null && params.width != width) {
            params.width = width;
            view.setLayoutParams(params);
        }
    }

    /** Ring, glow and the extra lines of the focused card. */
    private static void applyFocus(Card card, boolean hasFocus) {
        if (card.border == null) {
            return;
        }
        card.border.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
        card.glow.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
        if (card.style == STYLE_OVER) {
            // focused: bigger centred title, year and rating on the bottom row, rating pill
            // on the top-right corner; otherwise the "IMDb" pill above the title
            boolean extras = hasFocus && card.hasMeta;
            card.metaRow.setVisibility(extras ? View.VISIBLE : View.GONE);
            card.badgeBottom.setVisibility(!hasFocus && card.bottomBadgeText.length() > 0
                    ? View.VISIBLE : View.GONE);
            card.badgeTop.setVisibility(hasFocus && card.topBadgeText.length() > 0
                    ? View.VISIBLE : View.GONE);
            card.over.setGravity(hasFocus ? Gravity.CENTER_HORIZONTAL : Gravity.START);
            if (hasFocus) {
                Ui.fitText(card.over, card.name.toUpperCase(Ui.PT_BR), card.widthPx - Ui.px(8),
                        14.5f, 8f);
            } else {
                Ui.fitText(card.over, card.name.toUpperCase(Ui.PT_BR), card.widthPx - Ui.px(8),
                        9.8f, 6f);
            }
            FrameLayout.LayoutParams titleParams =
                    (FrameLayout.LayoutParams) card.over.getLayoutParams();
            titleParams.setMargins(Ui.px(4), 0, Ui.px(4), Ui.px(hasFocus ? 27.9f : 3.2f));
            card.over.setLayoutParams(titleParams);
            FrameLayout.LayoutParams badgeParams =
                    (FrameLayout.LayoutParams) card.badgeBottom.getLayoutParams();
            badgeParams.setMargins(Ui.px(4), 0, 0, Ui.px(19.7f));
            card.badgeBottom.setLayoutParams(badgeParams);
            FrameLayout.LayoutParams metaParams =
                    (FrameLayout.LayoutParams) card.metaRow.getLayoutParams();
            metaParams.setMargins(Ui.px(4), 0, Ui.px(4), Ui.px(8.4f));
            card.metaRow.setLayoutParams(metaParams);
        } else if (card.style == STYLE_HOME && card.title != null) {
            card.title.setTextColor(hasFocus ? Ui.TEXT : Ui.TEXT_FAINT);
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
        clickable(card, click, longClick, null);
    }

    public static void clickable(final Card card, View.OnClickListener click,
                                 View.OnLongClickListener longClick,
                                 final View.OnFocusChangeListener onFocus) {
        card.root.setFocusable(true);
        card.root.setFocusableInTouchMode(false);
        card.root.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                applyFocus(card, hasFocus);
                if (hasFocus) {
                    // the ring of the focused card is drawn over its neighbours
                    v.bringToFront();
                }
                if (onFocus != null) {
                    onFocus.onFocusChange(v, hasFocus);
                }
            }
        });
        Ui.hover(card.root);
        card.root.setOnClickListener(click);
        card.root.setOnLongClickListener(longClick);
    }
}
