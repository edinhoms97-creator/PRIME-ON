package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Layout;
import android.text.TextUtils;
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
 * Builders for the grid cards, proportioned like the cards of the reference theme.
 * The artwork keeps its real colours; every other element (card background, pills, titles,
 * rings, progress bars) is black, white or gray.
 * <ul>
 * <li>{@link #STYLE_CHANNEL} (TV): square graphite card with a soft diagonal light, the
 * "AO VIVO" pill on the top-right corner, the logo in the middle and, at the bottom,
 * "001 | NAME", the programme that is on now and its progress bar;</li>
 * <li>{@link #STYLE_OVER} (Filmes): 2:3 poster with the "IMDb" chip above the title; the
 * focused card shows the title centred and larger (Montserrat ExtraBold), the year and the
 * rating on the bottom row and the rating on the top-right corner;</li>
 * <li>{@link #STYLE_UNDER} (Séries): 2:3 poster with the title over the artwork, the pill
 * on the top-right corner and the title under the card;</li>
 * <li>{@link #STYLE_HOME} (Home): 11:12 poster with the title over the artwork and a small
 * gray caption under it (white when the card has the focus);</li>
 * <li>{@link #STYLE_THUMB} (Histórico, Novos &amp; Recentes): 16:10 thumbnail with the
 * progress bar (or the "NOVO" badge) on top and the title at the bottom.</li>
 * </ul>
 * A focused card grows a little and gets a white outline with a soft glow, drawn outside
 * the picture.
 */
public final class Cards {

    public static final int STYLE_CHANNEL = 0;
    public static final int STYLE_OVER = 1;
    public static final int STYLE_UNDER = 2;
    public static final int STYLE_HOME = 3;
    public static final int STYLE_THUMB = 4;

    /** Height of the picture relative to the card width. */
    public static final float CHANNEL_RATIO = 1f;
    public static final float OVER_RATIO = 1.5f;
    public static final float UNDER_RATIO = 1.5f;
    public static final float HOME_RATIO = 12f / 11f;
    public static final float THUMB_RATIO = 0.625f;

    /** Height of the caption under a card (design units). */
    public static final float TITLE_HEIGHT = 13f;
    public static final float HOME_TITLE_HEIGHT = 12f;

    private static final float RADIUS = Ui.RADIUS;
    private static final float CHANNEL_RADIUS = 11f;
    /** Dark gap between the picture and the focus outline, and the width of the outline. */
    private static final float RING_GAP = 1f;
    private static final float RING_WIDTH = 1.5f;
    private static final float GLOW_EXTRA = 3.5f;
    private static final float FOCUS_SCALE = 1.045f;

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
        /** 16:10 card: title, subtitle, progress bar and "NOVO" badge. */
        public TextView lt;
        public TextView sub;
        public View barBack;
        public View bar;
        public TextView novo;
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
        boolean markSaved;
        int titleColor;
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
            case STYLE_THUMB:
                return THUMB_RATIO;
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

    /** Watch List button: a dark disc with a plus, white with a black check when saved. */
    private static ImageView mark(Context context) {
        ImageView v = new ImageView(context);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setPadding(Ui.px(3.5f), Ui.px(3.5f), Ui.px(3.5f), Ui.px(3.5f));
        v.setVisibility(View.GONE);
        return v;
    }

    private static void updateMark(Card card, boolean focused) {
        if (card.mark == null) {
            return;
        }
        if (card.tag != null && card.tag.getVisibility() == View.VISIBLE) {
            card.mark.setVisibility(View.GONE);
            return;
        }
        if (card.markSaved) {
            card.mark.setVisibility(View.VISIBLE);
            card.mark.setBackground(Ui.circle(Color.WHITE));
            card.mark.setImageDrawable(new IconDrawable(IconDrawable.CHECK, Color.BLACK, Ui.px(1.6f)));
        } else if (focused) {
            card.mark.setVisibility(View.VISIBLE);
            card.mark.setBackground(Ui.shape(0xCC000000, 7.5f, 0x55FFFFFF, 0.5f));
            card.mark.setImageDrawable(new IconDrawable(IconDrawable.PLUS, Color.WHITE, Ui.px(1.4f)));
        } else {
            card.mark.setVisibility(View.GONE);
        }
    }

    private static GradientDrawable channelBackground() {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF323235, 0xFF1F1F21, 0xFF1B1B1D});
        d.setCornerRadius(Ui.px(CHANNEL_RADIUS));
        d.setStroke(Math.max(1, Ui.px(0.5f)), 0x22FFFFFF);
        return d;
    }

    /** Dark gradient over the lower part of a poster, so the title stays readable. */
    private static android.graphics.drawable.Drawable bottomShade(float stop) {
        return Ui.overlay(new int[]{0xEE000000, 0x00000000}, new float[]{0f, stop}, false, true);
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

        card.placeholder = Ui.text(context, "", 14.7f, Color.WHITE, Ui.oswald());
        card.placeholder.setGravity(Gravity.CENTER);
        card.placeholder.setMaxLines(2);
        card.placeholder.setEllipsize(TextUtils.TruncateAt.END);
        card.root.addView(card.placeholder, frame(MATCH, MATCH, Gravity.CENTER));

        card.image = new ImageView(context);
        card.image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.root.addView(card.image, frame(MATCH, MATCH, Gravity.CENTER));

        card.live = Ui.text(context, "AO VIVO", 5.5f, Ui.TEXT, Ui.inter(600));
        card.live.setLetterSpacing(0.04f);
        card.live.setBackground(Ui.shape(0xBB000000, 20, 0, 0));
        card.live.setPadding(Ui.px(5), Ui.px(2), Ui.px(5), Ui.px(2));
        card.live.setSingleLine(true);
        card.live.setGravity(Gravity.CENTER);
        GradientDrawable dot = Ui.circle(Color.WHITE);
        int dotSize = Ui.px(3);
        dot.setBounds(0, 0, dotSize, dotSize);
        card.live.setCompoundDrawables(dot, null, null, null);
        card.live.setCompoundDrawablePadding(Ui.px(3));
        FrameLayout.LayoutParams liveParams = frame(WRAP, WRAP, Gravity.TOP | Gravity.END);
        liveParams.setMargins(0, Ui.px(5.5f), Ui.px(5.5f), 0);
        card.root.addView(card.live, liveParams);

        // name, programme and its progress bar
        LinearLayout info = Ui.column(context);
        card.title = Ui.text(context, "", 6.72f, Ui.TEXT, Ui.inter(700));
        card.title.setSingleLine(true);
        card.title.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(card.title, Ui.lp(MATCH, WRAP));
        card.programme = Ui.text(context, "", 6f, 0xFFA8A8AD, Ui.inter(400));
        card.programme.setSingleLine(true);
        card.programme.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams programmeParams = Ui.lp(MATCH, WRAP);
        programmeParams.topMargin = Ui.px(2);
        programmeParams.bottomMargin = Ui.px(3);
        info.addView(card.programme, programmeParams);
        FrameLayout barBox = new FrameLayout(context);
        card.progressBack = new View(context);
        card.progressBack.setBackground(Ui.shape(0x33FFFFFF, 1, 0, 0));
        barBox.addView(card.progressBack, new FrameLayout.LayoutParams(MATCH, MATCH));
        card.progress = new View(context);
        card.progress.setBackground(Ui.shape(Color.WHITE, 1, 0, 0));
        card.progress.setVisibility(View.GONE);
        barBox.addView(card.progress, new FrameLayout.LayoutParams(0, MATCH));
        info.addView(barBox, Ui.lp(MATCH, Ui.px(1.5f)));
        FrameLayout.LayoutParams infoParams = frame(MATCH, WRAP, Gravity.BOTTOM | Gravity.START);
        infoParams.setMargins(Ui.px(8), 0, Ui.px(8), Ui.px(7));
        card.root.addView(info, infoParams);

        card.mark = mark(context);
        FrameLayout.LayoutParams markParams = frame(Ui.px(15), Ui.px(15), Gravity.TOP | Gravity.START);
        markParams.setMargins(Ui.px(5.5f), Ui.px(5.5f), 0, 0);
        card.root.addView(card.mark, markParams);

        // glow outside the card, white outline on its edge
        int g = Ui.px(RING_GAP + RING_WIDTH / 2f + GLOW_EXTRA);
        card.glow = new View(context);
        card.glow.setBackground(Ui.shape(0x00000000, CHANNEL_RADIUS + RING_GAP + RING_WIDTH + GLOW_EXTRA,
                0x26FFFFFF, 6f));
        card.glow.setVisibility(View.GONE);
        FrameLayout.LayoutParams glowParams = frame(MATCH, MATCH, Gravity.CENTER);
        glowParams.setMargins(-g, -g, -g, -g);
        card.root.addView(card.glow, glowParams);
        card.border = new View(context);
        card.border.setBackground(Ui.ring(CHANNEL_RADIUS + RING_GAP + RING_WIDTH / 2f, RING_WIDTH));
        card.border.setVisibility(View.GONE);
        FrameLayout.LayoutParams borderParams = frame(MATCH, MATCH, Gravity.CENTER);
        int m = Ui.px(RING_GAP + RING_WIDTH / 2f);
        borderParams.setMargins(-m, -m, -m, -m);
        card.root.addView(card.border, borderParams);
        return card;
    }

    // ------------------------------------------------------------------ poster cards

    private static Card poster(Context context, int style) {
        Card card = new Card();
        card.style = style;
        boolean over = style == STYLE_OVER;
        boolean under = style == STYLE_UNDER;
        boolean home = style == STYLE_HOME;
        boolean thumb = style == STYLE_THUMB;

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
        card.shade.setBackground(bottomShade(thumb ? 0.7f : 0.55f));
        card.frame.addView(card.shade, frame(MATCH, MATCH, Gravity.BOTTOM));

        if (over) {
            // chip, year / rating row and title, stacked at the bottom of the poster
            LinearLayout info = Ui.column(context);
            card.badgeBottom = Ui.text(context, "", 6f, 0xFFEEEEEE, Ui.inter(500));
            card.badgeBottom.setBackground(Ui.shape(0xD93B3B3F, 3.5f, 0, 0));
            card.badgeBottom.setPadding(Ui.px(4.5f), Ui.px(1.5f), Ui.px(4.5f), Ui.px(1.5f));
            card.badgeBottom.setSingleLine(true);
            LinearLayout.LayoutParams chipParams = Ui.lp(WRAP, WRAP);
            chipParams.bottomMargin = Ui.px(4);
            info.addView(card.badgeBottom, chipParams);

            card.metaRow = Ui.row(context);
            card.metaRow.setVisibility(View.GONE);
            card.metaYear = Ui.text(context, "", 7f, 0xFFC9C9CD, Ui.inter(400));
            card.metaRow.addView(card.metaYear, Ui.lp(0, WRAP, 1f));
            card.metaRating = Ui.text(context, "", 7f, Ui.TEXT, Ui.inter(600));
            card.metaRating.setGravity(Gravity.END);
            card.metaRating.setSingleLine(true);
            card.metaRow.addView(card.metaRating, Ui.lp(WRAP, WRAP));
            LinearLayout.LayoutParams metaParams = Ui.lp(MATCH, WRAP);
            metaParams.bottomMargin = Ui.px(4);
            info.addView(card.metaRow, metaParams);

            card.over = Ui.text(context, "", 8.64f, Ui.TEXT, Ui.inter(600));
            card.over.setMaxLines(2);
            card.over.setEllipsize(TextUtils.TruncateAt.END);
            info.addView(card.over, Ui.lp(MATCH, WRAP));
            FrameLayout.LayoutParams infoParams = frame(MATCH, WRAP, Gravity.BOTTOM | Gravity.START);
            infoParams.setMargins(Ui.px(7), 0, Ui.px(7), Ui.px(8));
            card.frame.addView(info, infoParams);
        } else if (thumb) {
            LinearLayout info = Ui.column(context);
            card.lt = Ui.text(context, "", 7.5f, Ui.TEXT, Ui.inter(600));
            card.lt.setSingleLine(true);
            card.lt.setEllipsize(TextUtils.TruncateAt.END);
            info.addView(card.lt, Ui.lp(MATCH, WRAP));
            card.sub = Ui.text(context, "", 6f, 0xFFC4C4C8, Ui.inter(400));
            card.sub.setSingleLine(true);
            card.sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams subParams = Ui.lp(MATCH, WRAP);
            subParams.topMargin = Ui.px(1.5f);
            info.addView(card.sub, subParams);
            FrameLayout.LayoutParams infoParams = frame(MATCH, WRAP, Gravity.BOTTOM | Gravity.START);
            infoParams.setMargins(Ui.px(6), 0, Ui.px(6), Ui.px(5.5f));
            card.frame.addView(info, infoParams);

            // progress bar (or the "NOVO" badge) on top
            card.barBack = new View(context);
            card.barBack.setBackground(Ui.shape(0x45FFFFFF, 1, 0, 0));
            FrameLayout.LayoutParams barBackParams = frame(MATCH, Ui.px(1.5f), Gravity.TOP | Gravity.START);
            barBackParams.setMargins(Ui.px(6), Ui.px(5), Ui.px(6), 0);
            card.frame.addView(card.barBack, barBackParams);
            card.bar = new View(context);
            card.bar.setBackground(Ui.shape(Color.WHITE, 1, 0, 0));
            FrameLayout.LayoutParams barParams = frame(0, Ui.px(1.5f), Gravity.TOP | Gravity.START);
            barParams.setMargins(Ui.px(6), Ui.px(5), Ui.px(6), 0);
            card.frame.addView(card.bar, barParams);
            card.novo = Ui.text(context, "", 5.5f, Color.BLACK, Ui.inter(800));
            card.novo.setLetterSpacing(0.06f);
            card.novo.setBackground(Ui.shape(Color.WHITE, 3f, 0, 0));
            card.novo.setPadding(Ui.px(4), Ui.px(1), Ui.px(4), Ui.px(1));
            card.novo.setSingleLine(true);
            card.novo.setVisibility(View.GONE);
            FrameLayout.LayoutParams novoParams = frame(WRAP, WRAP, Gravity.TOP | Gravity.START);
            novoParams.setMargins(Ui.px(6), Ui.px(5), 0, 0);
            card.frame.addView(card.novo, novoParams);
        } else {
            // title over the artwork, at 56% of its height
            card.over = Ui.text(context, "", 9f, Ui.TEXT, Ui.inter(300));
            card.over.setGravity(Gravity.CENTER_HORIZONTAL);
            card.over.setMaxLines(2);
            card.over.setEllipsize(TextUtils.TruncateAt.END);
            card.over.setLineSpacing(0f, 1.05f);
            card.over.setShadowLayer(Ui.px(7), 0, Ui.px(1), Color.BLACK);
            card.frame.addView(card.over, frame(MATCH, WRAP, Gravity.TOP | Gravity.START));

            // caption under the card
            card.titleColor = home ? 0xFFB4B4B9 : 0xFFEEEEEE;
            card.title = Ui.text(context, "", home ? 6.25f : 7.25f, card.titleColor,
                    Ui.inter(home ? 400 : 500));
            card.title.setSingleLine(true);
            card.title.setEllipsize(TextUtils.TruncateAt.END);
            card.title.setGravity(home ? Gravity.TOP | Gravity.START : Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            card.title.setLetterSpacing(home ? 0.07f : 0.02f);
            card.title.setPadding(Ui.px(1.5f), Ui.px(4.5f), Ui.px(1.5f), 0);
            card.root.addView(card.title, frame(MATCH, 0, Gravity.BOTTOM));
        }

        // pill on the top-right corner: rating (Filmes, only when focused) or tag
        card.badgeTop = Ui.text(context, "", over ? 6.5f : 5.5f, over ? Ui.TEXT : 0xFFDDDDDD,
                Ui.inter(600));
        card.badgeTop.setBackground(Ui.shape(0xBB000000, over ? 4f : 3.5f, over ? 0 : 0x22FFFFFF,
                over ? 0f : 0.5f));
        card.badgeTop.setPadding(Ui.px(4.5f), Ui.px(over ? 2f : 1.5f), Ui.px(4.5f),
                Ui.px(over ? 2f : 1.5f));
        card.badgeTop.setSingleLine(true);
        card.badgeTop.setGravity(Gravity.CENTER);
        card.badgeTop.setVisibility(View.GONE);
        FrameLayout.LayoutParams topParams = frame(WRAP, WRAP, Gravity.TOP | Gravity.END);
        topParams.setMargins(0, Ui.px(4.5f), Ui.px(4.5f), 0);
        card.frame.addView(card.badgeTop, topParams);

        // type tag on the top-left corner (mixed grids)
        card.tag = Ui.text(context, "", 5.5f, 0xFFDDDDDD, Ui.inter(600));
        card.tag.setBackground(Ui.shape(0xBB000000, 3.5f, 0x22FFFFFF, 0.5f));
        card.tag.setPadding(Ui.px(4), Ui.px(1.5f), Ui.px(4), Ui.px(1.5f));
        card.tag.setSingleLine(true);
        card.tag.setGravity(Gravity.CENTER);
        card.tag.setVisibility(View.GONE);
        FrameLayout.LayoutParams tagParams = frame(WRAP, WRAP, Gravity.TOP | Gravity.START);
        tagParams.setMargins(Ui.px(4.5f), Ui.px(4.5f), 0, 0);
        card.frame.addView(card.tag, tagParams);

        card.mark = mark(context);
        FrameLayout.LayoutParams markParams = frame(Ui.px(15), Ui.px(15),
                thumb ? Gravity.TOP | Gravity.END : Gravity.TOP | Gravity.START);
        markParams.setMargins(Ui.px(4.5f), Ui.px(4.5f), Ui.px(4.5f), 0);
        card.frame.addView(card.mark, markParams);

        // hairline of the card, drawn over the picture
        card.frame.setForeground(Ui.ring(RADIUS, 0.5f));

        // focus outline and glow: drawn outside the picture (negative margins)
        int m = Ui.px(RING_GAP + RING_WIDTH / 2f);
        int g = Ui.px(RING_GAP + RING_WIDTH / 2f + GLOW_EXTRA);
        card.glow = new View(context);
        card.glow.setBackground(Ui.shape(0x00000000, RADIUS + RING_GAP + RING_WIDTH + GLOW_EXTRA,
                0x26FFFFFF, 6f));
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
        if (style == STYLE_CHANNEL) {
            // the channel cards of the home rows are smaller and use the 12px padding
            View info = (View) card.title.getParent();
            FrameLayout.LayoutParams infoParams = (FrameLayout.LayoutParams) info.getLayoutParams();
            infoParams.setMargins(Ui.px(6), 0, Ui.px(6), Ui.px(6));
            info.setLayoutParams(infoParams);
        }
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
            int m = Ui.px(RING_GAP + RING_WIDTH / 2f);
            int g = Ui.px(RING_GAP + RING_WIDTH / 2f + GLOW_EXTRA);
            setHeight(card.frame, imageHeight);
            setHeight(card.border, imageHeight + 2 * m);
            setHeight(card.glow, imageHeight + 2 * g);
            if (card.title != null) {
                setHeight(card.title, total - imageHeight);
            }
            if (card.over != null && card.style != STYLE_OVER) {
                FrameLayout.LayoutParams overParams = (FrameLayout.LayoutParams) card.over.getLayoutParams();
                overParams.topMargin = Math.round(imageHeight * 0.56f);
                card.over.setLayoutParams(overParams);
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
            // the logo sits in the area the reference leaves between the pill and the name
            boolean compact = !card.grid;
            card.image.setPadding(channelItem ? Ui.px(compact ? 6 : 8) : 0,
                    channelItem ? Ui.px(compact ? 6 : 7) : 0,
                    channelItem ? Ui.px(compact ? 6 : 8) : 0,
                    channelItem ? Ui.px(compact ? 32 : 34) : 0);
            card.frame.setBackground(channelItem ? channelBackground()
                    : Ui.shape(Ui.CARD, RADIUS, 0, 0));
            ImageLoader.load(card.image, item.image);
        }
        if (card.placeholder != null) {
            card.placeholder.setVisibility(card.style == STYLE_CHANNEL || !channelItem
                    ? View.VISIBLE : View.GONE);
        }
        card.markSaved = item.favorite;

        if (card.style == STYLE_CHANNEL) {
            bindChannel(card, item, name, w);
        } else {
            bindPoster(card, item, name, w);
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
        Ui.fitText(card.title, label.toUpperCase(Ui.PT_BR), w - Ui.px(16), 6.72f, 4.6f);
        String programme = item.subtitle == null ? "" : item.subtitle;
        card.programme.setText(programme);
        card.programme.setVisibility(programme.length() > 0 ? View.VISIBLE : View.GONE);
        card.live.setVisibility(View.VISIBLE);
        if (item.fraction > 0f) {
            card.progress.setVisibility(View.VISIBLE);
            setWidth(card.progress, Math.round((w - Ui.px(16)) * Math.min(1f, item.fraction)));
        } else {
            card.progress.setVisibility(View.GONE);
        }
    }

    /** Star drawn before a rating. */
    private static void star(TextView view, float size, int color) {
        IconDrawable icon = new IconDrawable(IconDrawable.STAR, color, 0);
        int px = Ui.px(size);
        icon.setBounds(0, 0, px, px);
        view.setCompoundDrawables(icon, null, null, null);
        view.setCompoundDrawablePadding(Ui.px(1.5f));
    }

    private static void bindPoster(Card card, PosterItem item, String name, int w) {
        boolean over = card.style == STYLE_OVER;
        boolean home = card.style == STYLE_HOME;
        boolean thumb = card.style == STYLE_THUMB;
        String rating = item.rating == null ? "" : item.rating;
        String year = item.year == null ? "" : item.year;
        String caps = name.toUpperCase(Ui.PT_BR);
        float widthUnits = w / Ui.scale();

        if (over) {
            card.bottomBadgeText = rating.length() > 0 ? "IMDb " + rating
                    : (year.length() > 0 ? year : "");
            card.badgeBottom.setText(card.bottomBadgeText);
            card.topBadgeText = rating.length() > 0 ? rating : "";
            card.badgeTop.setText(card.topBadgeText);
            star(card.badgeTop, 6f, Color.WHITE);
            card.metaYear.setText(year);
            card.metaRating.setText(rating);
            star(card.metaRating, 6f, Color.WHITE);
            card.hasMeta = year.length() > 0 || rating.length() > 0;
        } else if (thumb) {
            card.lt.setText(caps);
            String sub = item.sub == null ? "" : item.sub;
            card.sub.setText(sub);
            card.sub.setVisibility(sub.length() > 0 ? View.VISIBLE : View.GONE);
            String badge = item.badge == null ? "" : item.badge;
            boolean hasBadge = badge.length() > 0;
            boolean progress = item.progress > 0f && !hasBadge;
            card.novo.setText(badge);
            card.novo.setVisibility(hasBadge ? View.VISIBLE : View.GONE);
            card.barBack.setVisibility(progress ? View.VISIBLE : View.GONE);
            card.bar.setVisibility(progress ? View.VISIBLE : View.GONE);
            if (progress) {
                setWidth(card.bar, Math.round((w - Ui.px(12)) * Math.min(1f, item.progress)));
            }
        } else {
            // the title over the artwork: one of the three type treatments of the theme
            int variant = Math.abs(name.hashCode()) % 3;
            float size = (variant == 1 ? 15f : 10.5f) * widthUnits / 100f;
            card.over.setTypeface(variant == 1 ? Ui.oswald() : (variant == 2 ? Ui.cinzel()
                    : Ui.inter(300)));
            card.over.setLetterSpacing(variant == 0 ? 0.14f : (variant == 1 ? 0.01f : 0.05f));
            // line-height: 1.05 of the reference; the line box of each font is taller
            float natural = variant == 1 ? 1.482f : (variant == 2 ? 1.348f : 1.21f);
            card.over.setLineSpacing(0f, 1.05f / natural);
            card.over.setPadding(0, Math.round((natural - 1.05f) / 2f * size * Ui.scale()), 0, 0);
            Ui.fitLines(card.over, caps, Math.round(w * 0.86f), size, size * 0.62f, 2,
                    Layout.Alignment.ALIGN_CENTER);
            Ui.fitText(card.title, caps, w - Ui.px(3), home ? 6.25f : 7.25f, home ? 5f : 5.6f);
            card.topBadgeText = rating.length() > 0 ? rating : year;
            card.badgeTop.setText(card.topBadgeText);
            if (rating.length() > 0) {
                star(card.badgeTop, 5f, 0xFFDDDDDD);
            } else {
                card.badgeTop.setCompoundDrawables(null, null, null, null);
            }
            card.badgeTop.setVisibility(card.topBadgeText.length() > 0 ? View.VISIBLE : View.GONE);
        }

        // type tag (mixed grids); the bookmark moves next to it when the item is saved
        String tag = item.tag == null ? "" : item.tag;
        card.tag.setText(tag);
        card.tag.setVisibility(tag.length() > 0 ? View.VISIBLE : View.GONE);
        if (tag.length() > 0) {
            IconDrawable saved = null;
            if (item.favorite) {
                saved = new IconDrawable(IconDrawable.CHECK, Color.WHITE, Ui.px(1.3f));
                saved.setBounds(0, 0, Ui.px(5), Ui.px(5));
            }
            card.tag.setCompoundDrawables(saved, null, null, null);
            card.tag.setCompoundDrawablePadding(Ui.px(1.5f));
        }
    }

    private static void setWidth(View view, int width) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params != null && params.width != width) {
            params.width = width;
            view.setLayoutParams(params);
        }
    }

    /** Outline, glow, scale and the extra lines of the focused card. */
    private static void applyFocus(Card card, boolean hasFocus) {
        if (card.border == null) {
            return;
        }
        card.border.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
        card.glow.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
        card.root.setScaleX(hasFocus ? FOCUS_SCALE : 1f);
        card.root.setScaleY(hasFocus ? FOCUS_SCALE : 1f);
        updateMark(card, hasFocus);
        if (card.style == STYLE_OVER) {
            // focused: bigger centred title, year and rating on the bottom row, rating pill
            // on the top-right corner; otherwise the "IMDb" chip above the title
            boolean extras = hasFocus && card.hasMeta;
            card.metaRow.setVisibility(extras ? View.VISIBLE : View.GONE);
            card.badgeBottom.setVisibility(!hasFocus && card.bottomBadgeText.length() > 0
                    ? View.VISIBLE : View.GONE);
            card.badgeTop.setVisibility(hasFocus && card.topBadgeText.length() > 0
                    ? View.VISIBLE : View.GONE);
            int textWidth = card.widthPx - Ui.px(14);
            if (hasFocus) {
                card.over.setTypeface(Ui.montserrat(800));
                card.over.setLetterSpacing(0.02f);
                card.over.setGravity(Gravity.CENTER_HORIZONTAL);
                Ui.fitLines(card.over, card.name.toUpperCase(Ui.PT_BR), textWidth, 11.5f, 7f, 2,
                        Layout.Alignment.ALIGN_CENTER);
            } else {
                card.over.setTypeface(Ui.inter(600));
                card.over.setLetterSpacing(0f);
                card.over.setGravity(Gravity.START);
                Ui.fitLines(card.over, card.name.toUpperCase(Ui.PT_BR), textWidth, 8.64f, 6f, 2,
                        Layout.Alignment.ALIGN_NORMAL);
            }
        } else if (card.title != null) {
            card.title.setTextColor(hasFocus ? Color.WHITE : card.titleColor);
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
                    // the outline of the focused card is drawn over its neighbours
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
