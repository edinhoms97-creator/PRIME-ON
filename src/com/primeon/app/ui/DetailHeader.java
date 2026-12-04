package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.primeon.app.net.ImageLoader;

/**
 * Header of the movie and series detail screens, laid out like the detail dialog of the
 * reference theme: the backdrop with its two dark fades, the close button, the type pill,
 * the Cinzel title, the meta line and the "Assistir" / "Minha lista" buttons over it, then
 * the synopsis, the genre pills and the credits. Both screens use this block, so they look
 * and behave the same.
 */
public class DetailHeader extends LinearLayout {

    public interface Listener {
        void onPlay();

        void onWatchList();

        /** The close button of the hero. */
        void onClose();
    }

    /** Height of the picture; the text block sits on its lower part. */
    private static final float HERO_HEIGHT = 150f;
    private static final float TEXT_SIDE = 16f;
    private static final float TEXT_BOTTOM = 11f;
    private static final float CLOSE = 21f;
    private static final float CLOSE_MARGIN = 8f;
    /** Line box of Cinzel (ascent + descent) and the line-height of the reference (1.05). */
    private static final float CINZEL_NATURAL = 1.348f;
    private static final float CINZEL_LINE = 1.05f;
    /** Line box of Inter (1.21) and the line-height of the synopsis (1.6). */
    private static final float INTER_NATURAL = 1.21f;
    private static final float PLOT_LINE = 1.6f;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final ImageView backdrop;
    private final TextView title;
    private final TextView meta;
    private final TextView plot;
    private final TextView credits;
    private final LinearLayout genres;
    private final ImageView playIcon;
    private final TextView playLabel;
    private final ImageView watchIcon;
    private final TextView watchLabel;
    private final String posterUrl;

    /**
     * @param kind     "FILME" or "SÉRIE" (the pill over the title)
     * @param imageUrl poster of the item, used until (or instead of) the backdrop loads
     */
    public DetailHeader(Context context, String kind, String imageUrl, final Listener listener) {
        super(context);
        setOrientation(LinearLayout.VERTICAL);
        posterUrl = imageUrl;

        FrameLayout hero = new FrameLayout(context);
        hero.setBackgroundColor(Color.BLACK);
        addView(hero, Ui.lp(MATCH, Ui.px(HERO_HEIGHT)));

        backdrop = new ImageView(context);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        hero.addView(backdrop, new FrameLayout.LayoutParams(MATCH, MATCH));
        ImageLoader.loadHero(backdrop, "", imageUrl);

        View shadeBottom = new View(context);
        shadeBottom.setBackground(Ui.overlay(new int[]{0xFF121213, 0x00121213},
                new float[]{0f, 0.7f}, false, true));
        hero.addView(shadeBottom, new FrameLayout.LayoutParams(MATCH, MATCH));
        View shadeLeft = new View(context);
        shadeLeft.setBackground(Ui.overlay(new int[]{0xAA000000, 0x00000000},
                new float[]{0f, 0.6f}, true, false));
        hero.addView(shadeLeft, new FrameLayout.LayoutParams(MATCH, MATCH));

        // close button: round, dark, on the top-right corner of the picture
        final FrameLayout close = new FrameLayout(context);
        ImageView closeGlyph = new ImageView(context);
        closeGlyph.setImageDrawable(new IconDrawable(IconDrawable.CLOSE, Ui.TEXT, Ui.px(1.3f)));
        closeGlyph.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        closeGlyph.setPadding(Ui.px(4.5f), Ui.px(4.5f), Ui.px(4.5f), Ui.px(4.5f));
        close.addView(closeGlyph, new FrameLayout.LayoutParams(MATCH, MATCH));
        final View closeRing = new View(context);
        closeRing.setBackground(Ui.ring(CLOSE / 2f + 1.75f, 1.5f));
        closeRing.setVisibility(View.GONE);
        FrameLayout.LayoutParams closeRingParams = new FrameLayout.LayoutParams(MATCH, MATCH);
        int ringInset = Ui.px(1.75f);
        closeRingParams.setMargins(-ringInset, -ringInset, -ringInset, -ringInset);
        close.addView(closeRing, closeRingParams);
        close.setBackground(Ui.shape(0xAA000000, CLOSE / 2f, 0x44FFFFFF, 0.5f));
        close.setFocusable(true);
        close.setFocusableInTouchMode(false);
        close.setClickable(true);
        Ui.hover(close);
        close.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                closeRing.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
            }
        });
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (listener != null) {
                    listener.onClose();
                }
            }
        });
        FrameLayout.LayoutParams closeParams = new FrameLayout.LayoutParams(Ui.px(CLOSE),
                Ui.px(CLOSE), Gravity.TOP | Gravity.END);
        closeParams.setMargins(0, Ui.px(CLOSE_MARGIN), Ui.px(CLOSE_MARGIN), 0);
        hero.addView(close, closeParams);

        LinearLayout box = Ui.column(context);
        FrameLayout.LayoutParams boxParams = new FrameLayout.LayoutParams(MATCH, WRAP,
                Gravity.BOTTOM | Gravity.START);
        boxParams.setMargins(Ui.px(TEXT_SIDE), 0, Ui.px(TEXT_SIDE), Ui.px(TEXT_BOTTOM));
        hero.addView(box, boxParams);

        TextView pill = Ui.caps(context, kind, 6f, Ui.TEXT, true, 0.06f);
        pill.setBackground(Ui.shape(0x26FFFFFF, 20, 0x30FFFFFF, 0.5f));
        pill.setPadding(Ui.px(6), Ui.px(2.5f), Ui.px(6), Ui.px(2.5f));
        box.addView(pill, Ui.lp(WRAP, WRAP));

        title = Ui.text(context, "", 24f, Ui.TEXT, Ui.cinzel());
        title.setLetterSpacing(0.02f);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        // line-height: 1.05 of the reference; the block is pushed down by the half-leading
        title.setLineSpacing(0f, CINZEL_LINE / CINZEL_NATURAL);
        LinearLayout.LayoutParams titleParams = Ui.lp(MATCH, WRAP);
        titleParams.topMargin = Ui.px(5f + (CINZEL_NATURAL - CINZEL_LINE) / 2f * 24f);
        titleParams.bottomMargin = Ui.px(5f);
        box.addView(title, titleParams);

        meta = Ui.text(context, "", 7.5f, 0xFFC2C2C6, Ui.inter(400));
        meta.setSingleLine(true);
        meta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        box.addView(meta, Ui.lp(MATCH, WRAP));

        LinearLayout buttons = Ui.row(context);
        LinearLayout.LayoutParams buttonsParams = Ui.lp(MATCH, Ui.px(23));
        buttonsParams.topMargin = Ui.px(8);
        box.addView(buttons, buttonsParams);

        FrameLayout play = Ui.action(context, "Assistir", IconDrawable.PLAY, true,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (listener != null) {
                            listener.onPlay();
                        }
                    }
                }, null);
        playIcon = (ImageView) ((LinearLayout) play.getChildAt(0)).getChildAt(0);
        playLabel = (TextView) ((LinearLayout) play.getChildAt(0)).getChildAt(1);
        LinearLayout.LayoutParams playParams = Ui.lp(WRAP, Ui.px(23));
        playParams.rightMargin = Ui.px(6);
        buttons.addView(play, playParams);

        FrameLayout watch = Ui.action(context, "Minha lista", IconDrawable.PLUS, false,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (listener != null) {
                            listener.onWatchList();
                        }
                    }
                }, null);
        watchIcon = (ImageView) ((LinearLayout) watch.getChildAt(0)).getChildAt(0);
        watchLabel = (TextView) ((LinearLayout) watch.getChildAt(0)).getChildAt(1);
        buttons.addView(watch, Ui.lp(WRAP, Ui.px(23)));

        // ---- synopsis, genres, credits
        LinearLayout body = Ui.column(context);
        body.setPadding(Ui.px(TEXT_SIDE), Ui.px(4), Ui.px(TEXT_SIDE), Ui.px(6));
        addView(body, Ui.lp(MATCH, WRAP));

        plot = Ui.text(context, "", 8f, 0xFFCFCFD3, Ui.inter(400));
        plot.setLineSpacing(0f, PLOT_LINE / INTER_NATURAL);
        plot.setMaxLines(3);
        plot.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams plotParams = Ui.lp(MATCH, WRAP);
        plotParams.topMargin = Ui.px(7);
        plotParams.bottomMargin = Ui.px(7);
        body.addView(plot, plotParams);

        genres = Ui.row(context);
        LinearLayout.LayoutParams genresParams = Ui.lp(MATCH, WRAP);
        genresParams.bottomMargin = Ui.px(3);
        body.addView(genres, genresParams);

        credits = Ui.text(context, "", 6.5f, Ui.TEXT_FAINT, Ui.inter(400));
        credits.setSingleLine(true);
        credits.setEllipsize(android.text.TextUtils.TruncateAt.END);
        body.addView(credits, Ui.lp(MATCH, WRAP));

        setWatchList(false);
    }

    /** Landscape picture of the item (falls back to the poster). */
    public void setBackdrop(String url) {
        ImageLoader.loadHero(backdrop, url, posterUrl);
    }

    public void setTitle(String text) {
        title.setText(text == null ? "" : text.toUpperCase(Ui.PT_BR));
    }

    /** Rating, year, duration and genre, already formatted. Hidden when empty. */
    public void setMeta(String text) {
        meta.setText(text == null ? "" : text);
        meta.setVisibility(text == null || text.length() == 0 ? View.GONE : View.VISIBLE);
    }

    public void setPlot(String text) {
        plot.setText(text == null ? "" : text);
        plot.setVisibility(text == null || text.length() == 0 ? View.GONE : View.VISIBLE);
    }

    /**
     * Genre pills ("Ação / Suspense" or "Ação, Suspense") followed by the pills of
     * {@code extra} (age rating, "IMDb 8.1"), also separated by " / ".
     */
    public void setGenres(String text, String extra) {
        genres.removeAllViews();
        addPills(text);
        addPills(extra);
        genres.setVisibility(genres.getChildCount() > 0 ? View.VISIBLE : View.GONE);
    }

    private void addPills(String text) {
        if (text == null || text.length() == 0) {
            return;
        }
        for (String part : text.split("[/,]")) {
            String name = part.trim();
            if (name.length() == 0) {
                continue;
            }
            TextView pill = Ui.text(getContext(), name, 6.25f, 0xFFCCCCCC, Ui.inter(400));
            pill.setBackground(Ui.shape(0x00000000, 20, 0x2AFFFFFF, 0.5f));
            pill.setPadding(Ui.px(6), Ui.px(2.5f), Ui.px(6), Ui.px(2.5f));
            pill.setSingleLine(true);
            LinearLayout.LayoutParams params = Ui.lp(WRAP, WRAP);
            params.rightMargin = Ui.px(4);
            genres.addView(pill, params);
        }
    }

    /** Direction and cast. Hidden when empty. */
    public void setCredits(String text) {
        credits.setText(text == null ? "" : text);
        credits.setVisibility(text == null || text.length() == 0 ? View.GONE : View.VISIBLE);
    }

    /** Label of the primary button ("Assistir", "Continuar"). */
    public void setPlayLabel(String text) {
        playLabel.setText(text);
    }

    /** Switches the secondary button between "Minha lista" and "Na minha lista". */
    public void setWatchList(boolean inList) {
        watchIcon.setImageDrawable(new IconDrawable(
                inList ? IconDrawable.CHECK : IconDrawable.PLUS, Ui.TEXT, Ui.px(1.5f)));
        watchLabel.setText(inList ? "Na minha lista" : "Minha lista");
    }
}
