package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Top navigation bar of every screen: the PRIME ON logo, the six sections (Home, TV,
 * Filmes, Séries, Novos &amp; Recentes, Watch List) and, on the right, the search pill,
 * the notifications bell and the profile avatar.
 * <p>
 * The bar is measured, never positioned by hand: the logo sits in a box of fixed width so
 * the six sections always start at the same x, the search pill, the bell and the profile
 * are flush with the right edge of the content below them, and a device whose font is
 * wider than the reference only makes the labels shrink a little (the six options stay
 * visible, nothing overlaps).
 * <p>
 * The active section is shown by its text alone on the home screen (white and bold) and
 * by a white pill with black text on the inner screens. There is no underline anywhere.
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

    /** Smallest factor the labels may be shrunk by before the bar gives up. */
    private static final float MIN_LABEL_SCALE = 0.72f;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final View[] items = new View[LABELS.length];
    private final TextView[] labels = new TextView[LABELS.length];
    private final View[] fills = new View[LABELS.length];
    private final View[] rings = new View[LABELS.length];
    private final Listener listener;
    private final int style;
    private final LinearLayout bar;
    private final float labelSize;
    private final float padX;
    private final float gap;
    private float labelScale = 1f;
    /** Width the labels were shrunk for; -1 while they have their natural size. */
    private int shrunkFor = -1;

    public TopBar(Context context, Listener listener, int style) {
        super(context);
        this.listener = listener;
        this.style = style;
        boolean home = style == STYLE_HOME;
        labelSize = home ? 9.3f : 10f;
        padX = home ? 4f : 7f;
        gap = home ? 10.5f : 4f;

        // The left inset is the text of the logo (36.5 on the home screen, the left edge of
        // the category panel on the inner screens); the right inset is the right edge of the
        // content below the bar.
        bar = new LinearLayout(context);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.px(home ? 33.5f : 16f), 0, Ui.px(home ? 33.6f : 16f), 0);
        addView(bar, new FrameLayout.LayoutParams(MATCH, MATCH));

        // ---- logo: a box of fixed width, so the first section always starts at x = 114 / 130
        FrameLayout logoBox = new FrameLayout(context);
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
        logoBox.addView(logo, logoParams);
        bar.addView(logoBox, Ui.lp(Ui.px(home ? 80.5f : 114f), MATCH));

        // ---- sections
        LinearLayout nav = Ui.row(context);
        nav.setGravity(Gravity.CENTER_VERTICAL);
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

            TextView label = Ui.label(context, LABELS[i], labelSize, Ui.TEXT_DIM, false);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            FrameLayout.LayoutParams labelParams = new FrameLayout.LayoutParams(WRAP, WRAP);
            labelParams.gravity = Gravity.CENTER;
            item.addView(label, labelParams);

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

            // the pill of the inner layout adds 7 units on each side of the label
            item.setPadding(Ui.px(padX), Ui.px(home ? 3 : 4), Ui.px(padX), Ui.px(home ? 3 : 4));
            LinearLayout.LayoutParams itemParams = Ui.lp(WRAP, Ui.px(home ? 19 : 21));
            itemParams.leftMargin = i == 0 ? 0 : Ui.px(gap);
            nav.addView(item, itemParams);
            items[i] = item;
            labels[i] = label;
            fills[i] = fill;
            rings[i] = ring;
        }
        bar.addView(nav, Ui.lp(WRAP, MATCH));

        // everything that follows is pushed to the right edge
        bar.addView(new View(context), Ui.lp(0, 1, 1f));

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
        bar.addView(search, Ui.lp(Ui.px(home ? 84 : 89), Ui.px(17.8f)));

        // ---- bell and profile
        ImageView bell = roundButton(context, IconDrawable.BELL, home);
        bell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onNotifications();
                }
            }
        });
        LinearLayout.LayoutParams bellParams = Ui.lp(Ui.px(home ? 16 : 18), Ui.px(home ? 16 : 18));
        bellParams.leftMargin = Ui.px(home ? 6 : 7);
        bar.addView(bell, bellParams);

        ImageView profile = roundButton(context, IconDrawable.PROFILE, home);
        profile.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onProfile();
                }
            }
        });
        LinearLayout.LayoutParams profileParams = Ui.lp(Ui.px(home ? 16 : 18),
                Ui.px(home ? 16 : 18));
        profileParams.leftMargin = Ui.px(8);
        bar.addView(profile, profileParams);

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
        android.graphics.drawable.StateListDrawable background =
                new android.graphics.drawable.StateListDrawable();
        background.addState(new int[]{android.R.attr.state_focused},
                Ui.shape(0x33FFFFFF, 9, Color.WHITE, 0.9f));
        background.addState(new int[0], plain ? Ui.shape(0x00000000, 9, 0x59FFFFFF, 0.5f)
                : Ui.shape(0xFF2A2C30, 9, 0, 0));
        b.setBackground(background);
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
        } else {
            // home: the active section is the white bold label, the focused one gets a soft fill
            fills[index].setVisibility(focused ? View.VISIBLE : View.GONE);
            fills[index].setBackground(Ui.shape(0x26FFFFFF, 4, 0, 0));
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

    /** Shrinks (or restores) the labels, their padding and the gaps between them. */
    private void setLabelScale(float scale) {
        if (Math.abs(scale - labelScale) < 0.005f) {
            return;
        }
        labelScale = scale;
        for (int i = 0; i < items.length; i++) {
            labels[i].setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.textSize(labelSize * scale));
            int pad = Math.round(Ui.px(padX) * scale);
            items[i].setPadding(pad, items[i].getPaddingTop(), pad, items[i].getPaddingBottom());
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) items[i].getLayoutParams();
            params.leftMargin = i == 0 ? 0 : Math.round(Ui.px(gap) * scale);
            items[i].setLayoutParams(params);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        int anyWidth = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        int exactHeight = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY);

        // Natural width of the bar. If it does not fit, the six labels, their padding and the
        // gaps between them shrink together until it does (only the logo box, the search pill
        // and the two round buttons keep their size).
        if (labelScale < 1f && shrunkFor != width) {
            setLabelScale(1f);
            shrunkFor = -1;
        }
        bar.measure(anyWidth, exactHeight);
        float scale = labelScale;
        for (int i = 0; i < 4 && width > 0 && bar.getMeasuredWidth() > width; i++) {
            scale = Math.max(MIN_LABEL_SCALE, scale * width / (float) bar.getMeasuredWidth());
            setLabelScale(scale);
            shrunkFor = width;
            bar.measure(anyWidth, exactHeight);
            if (scale <= MIN_LABEL_SCALE) {
                break;
            }
        }
        bar.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), exactHeight);
        setMeasuredDimension(width, height);
    }
}
