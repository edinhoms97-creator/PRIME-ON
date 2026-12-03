package com.primeon.app.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.primeon.app.net.ImageLoader;

/**
 * Header of the movie and series detail screens: poster, title, meta line, synopsis, credits
 * and the "Assistir" / "Watch List" pills. Both screens use this block, so they look and
 * behave the same.
 */
public class DetailHeader extends LinearLayout {

    public interface Listener {
        void onPlay();

        void onWatchList();
    }

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final ImageView poster;
    private final TextView title;
    private final TextView meta;
    private final TextView plot;
    private final TextView credits;
    private final ImageView watchIcon;
    private final TextView watchLabel;

    /**
     * @param leftInset left inset of the block, the same as the grid below it (design units)
     */
    public DetailHeader(Context context, String imageUrl, final Listener listener,
                        float leftInset) {
        super(context);
        setOrientation(LinearLayout.HORIZONTAL);
        setGravity(Gravity.TOP);
        setPadding(Ui.px(leftInset), Ui.px(7), Ui.px(16.5f), Ui.px(8));

        FrameLayout posterBox = new FrameLayout(context);
        posterBox.setBackground(Ui.shape(Ui.CARD, 5, 0, 0));
        Ui.roundClip(posterBox, 5);
        poster = new ImageView(context);
        poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        posterBox.addView(poster, new FrameLayout.LayoutParams(MATCH, MATCH));
        addView(posterBox, Ui.lp(Ui.px(62), Ui.px(90)));
        ImageLoader.load(poster, imageUrl);

        LinearLayout texts = Ui.column(context);
        LinearLayout.LayoutParams textsParams = Ui.lp(0, WRAP, 1f);
        textsParams.leftMargin = Ui.px(10);
        addView(texts, textsParams);

        title = Ui.label(context, "", 13f, Ui.TEXT, true);
        Ui.ellipsize(title, 1);
        texts.addView(title, Ui.lp(MATCH, WRAP));

        meta = Ui.label(context, "", 7.6f, Ui.TEXT_DIM, false);
        Ui.ellipsize(meta, 1);
        LinearLayout.LayoutParams metaParams = Ui.lp(MATCH, WRAP);
        metaParams.topMargin = Ui.px(2.5f);
        texts.addView(meta, metaParams);

        plot = Ui.label(context, "", 7.8f, Ui.TEXT_DIM, false);
        plot.setLineSpacing(0f, 1.08f);
        Ui.ellipsize(plot, 4);
        LinearLayout.LayoutParams plotParams = Ui.lp(MATCH, WRAP);
        plotParams.topMargin = Ui.px(3);
        texts.addView(plot, plotParams);

        credits = Ui.label(context, "", 7f, Ui.TEXT_FAINT, false);
        Ui.ellipsize(credits, 1);
        LinearLayout.LayoutParams creditsParams = Ui.lp(MATCH, WRAP);
        creditsParams.topMargin = Ui.px(2);
        texts.addView(credits, creditsParams);

        LinearLayout buttons = Ui.row(context);
        LinearLayout.LayoutParams buttonsParams = Ui.lp(MATCH, Ui.px(18));
        buttonsParams.topMargin = Ui.px(5);
        texts.addView(buttons, buttonsParams);

        FrameLayout play = Ui.pill(context, "Assistir", IconDrawable.PLAY, true, 4,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (listener != null) {
                            listener.onPlay();
                        }
                    }
                });
        LinearLayout.LayoutParams playParams = Ui.pillParams(WRAP, 18);
        playParams.rightMargin = Ui.px(6);
        buttons.addView(play, playParams);

        FrameLayout watch = Ui.pill(context, "Watch List", IconDrawable.BOOKMARK, false, 4,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (listener != null) {
                            listener.onWatchList();
                        }
                    }
                });
        buttons.addView(watch, Ui.pillParams(WRAP, 18));
        LinearLayout inner = (LinearLayout) watch.getChildAt(0);
        watchIcon = (ImageView) inner.getChildAt(0);
        watchLabel = (TextView) inner.getChildAt(1);

        setWatchList(false);
    }

    public void setPoster(String url) {
        ImageLoader.load(poster, url);
    }

    public void setTitle(String text) {
        title.setText(text == null ? "" : text);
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

    /** Direction and cast. Hidden when empty. */
    public void setCredits(String text) {
        credits.setText(text == null ? "" : text);
        credits.setVisibility(text == null || text.length() == 0 ? View.GONE : View.VISIBLE);
    }

    /** Switches the pill between "Watch List" and "Na Watch List". */
    public void setWatchList(boolean inList) {
        watchIcon.setImageDrawable(new IconDrawable(
                inList ? IconDrawable.BOOKMARK_FILLED : IconDrawable.BOOKMARK, Ui.TEXT, Ui.px(1.6f)));
        watchLabel.setText(inList ? "Na Watch List" : "Watch List");
    }
}
