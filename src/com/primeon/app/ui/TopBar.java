package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Top navigation bar of every screen, laid out like the header of the reference theme:
 * the PRIME ON logo (Montserrat Light + ExtraBold), the six sections as pills (Home, TV,
 * Filmes, Séries, Novos &amp; Recentes, Watch List) and, on the right, the search pill,
 * the notifications bell and the profile avatar.
 * <p>
 * The bar is measured, never positioned by hand: the logo sits in a box of fixed width so
 * the six sections always start at the same x, the search pill, the bell and the profile
 * are flush with the right edge of the content below them, and a device whose font is
 * wider than the reference only makes the labels shrink a little (the six options stay
 * visible, nothing overlaps).
 * <p>
 * The active section is shown by its text alone on the home screen (white) and by a white
 * pill with black text on the inner screens. There is no underline anywhere. The focused
 * item always gets a white outline.
 */
public class TopBar extends FrameLayout {

    public static final int HEIGHT = 38;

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

        /** Opens the HTML view (web/prime-on.html) in its own screen. */
        void onWeb();
    }

    private static final String[] LABELS = {
            "Home", "TV", "Filmes", "Séries", "Novos & Recentes", "Watch List"
    };

    /** Smallest factor the labels may be shrunk by before the bar gives up. */
    private static final float MIN_LABEL_SCALE = 0.72f;

    private static final float LABEL_SIZE = 7.5f;
    private static final float PAD_X = 9f;
    private static final float GAP = 3f;
    private static final float ITEM_HEIGHT = 18f;
    private static final float LOGO_SIZE = 13.5f;
    private static final float LOGO_GAP = 17f;
    private static final float RIGHT_GAP = 7f;
    private static final float SEARCH_WIDTH = 115f;
    private static final float BUTTON = 21f;
    /** Distance between an element and its focus outline (offset 2px + outline 3px). */
    private static final float RING = 1.75f;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final View[] items = new View[LABELS.length];
    private final TextView[] labels = new TextView[LABELS.length];
    private final View[] fills = new View[LABELS.length];
    private final View[] rings = new View[LABELS.length];
    private final View[] unders = new View[LABELS.length];
    private final Listener listener;
    private final int style;
    private final LinearLayout bar;
    private float labelScale = 1f;
    /** Width the labels were shrunk for; -1 while they have their natural size. */
    private int shrunkFor = -1;

    public TopBar(Context context, Listener listener, int style) {
        super(context);
        this.listener = listener;
        this.style = style;
        setBackground(solidBackground());

        bar = new LinearLayout(context);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.px(Ui.PAGE_PAD), 0, Ui.px(Ui.PAGE_PAD), 0);
        addView(bar, new FrameLayout.LayoutParams(MATCH, MATCH));

        // hairline under the solid bar
        View line = new View(context);
        line.setTag("line");
        line.setBackgroundColor(0x12FFFFFF);
        line.setVisibility(style == STYLE_HOME ? View.GONE : View.VISIBLE);
        FrameLayout.LayoutParams lineParams = new FrameLayout.LayoutParams(MATCH, 1);
        lineParams.gravity = Gravity.BOTTOM;
        addView(line, lineParams);

        // ---- logo
        FrameLayout logoBox = new FrameLayout(context);
        LinearLayout logo = Ui.row(context);
        TextView prime = Ui.text(context, "PRIME", LOGO_SIZE, Ui.TEXT, Ui.montserrat(300));
        prime.setLetterSpacing(0.01f);
        logo.addView(prime, Ui.lp(WRAP, WRAP));
        TextView on = Ui.text(context, "ON", LOGO_SIZE, Ui.TEXT, Ui.montserrat(800));
        on.setLetterSpacing(0.01f);
        logo.addView(on, Ui.lp(WRAP, WRAP));
        logoBox.addView(logo, new FrameLayout.LayoutParams(WRAP, WRAP));
        final View logoRing = ring(context, 4f + RING);
        logoBox.addView(logoRing, ringParams());
        logoBox.setFocusable(true);
        logoBox.setFocusableInTouchMode(false);
        logoBox.setClickable(true);
        Ui.hover(logoBox);
        logoBox.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                logoRing.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
            }
        });
        logoBox.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onSection(SECTION_HOME);
                }
            }
        });
        LinearLayout.LayoutParams logoParams = Ui.lp(WRAP, MATCH);
        logoParams.rightMargin = Ui.px(LOGO_GAP);
        bar.addView(logoBox, logoParams);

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

            TextView label = Ui.text(context, LABELS[i], LABEL_SIZE, 0xFFC8C8CC, Ui.inter(500));
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            FrameLayout.LayoutParams labelParams = new FrameLayout.LayoutParams(WRAP, MATCH);
            labelParams.gravity = Gravity.CENTER;
            labelParams.leftMargin = Ui.px(PAD_X);
            labelParams.rightMargin = Ui.px(PAD_X);
            item.addView(label, labelParams);

            View ring = ring(context, ITEM_HEIGHT / 2f + RING);
            item.addView(ring, ringParams());

            // underline of the active section on the home screen
            View under = new View(context);
            under.setBackgroundColor(Color.WHITE);
            under.setVisibility(View.GONE);
            FrameLayout.LayoutParams underParams = new FrameLayout.LayoutParams(WRAP, Ui.px(1),
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            underParams.leftMargin = Ui.px(PAD_X);
            underParams.rightMargin = Ui.px(PAD_X);
            item.addView(under, underParams);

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

            LinearLayout.LayoutParams itemParams = Ui.lp(WRAP, Ui.px(ITEM_HEIGHT));
            itemParams.leftMargin = i == 0 ? 0 : Ui.px(GAP);
            nav.addView(item, itemParams);
            items[i] = item;
            labels[i] = label;
            fills[i] = fill;
            rings[i] = ring;
            unders[i] = under;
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
        search.setBackground(Ui.shape(0x14FFFFFF, BUTTON / 2f, 0x26FFFFFF, 0.5f));
        ImageView searchIcon = new ImageView(context);
        searchIcon.setImageDrawable(new IconDrawable(IconDrawable.SEARCH, 0xFFA9A9AE, Ui.px(1.2f)));
        searchIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(Ui.px(8), Ui.px(8));
        iconParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        iconParams.leftMargin = Ui.px(7);
        search.addView(searchIcon, iconParams);
        TextView searchLabel = Ui.text(context, "Buscar", 7f, 0xFFA9A9AE, Ui.inter(400));
        searchLabel.setSingleLine(true);
        FrameLayout.LayoutParams textParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        textParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        textParams.leftMargin = Ui.px(19);
        search.addView(searchLabel, textParams);
        final View searchRing = ring(context, BUTTON / 2f + RING);
        search.addView(searchRing, ringParams());
        search.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                searchRing.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
                search.setBackground(Ui.shape(hasFocus ? 0x1FFFFFFF : 0x14FFFFFF, BUTTON / 2f,
                        hasFocus ? Color.WHITE : 0x26FFFFFF, 0.5f));
            }
        });
        search.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onSearch();
                }
            }
        });
        bar.addView(search, Ui.lp(Ui.px(SEARCH_WIDTH), Ui.px(BUTTON)));

        // ---- bell and profile
        FrameLayout bell = roundButton(context, IconDrawable.BELL, Color.WHITE, false);
        bell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onNotifications();
                }
            }
        });
        LinearLayout.LayoutParams bellParams = Ui.lp(Ui.px(BUTTON), Ui.px(BUTTON));
        bellParams.leftMargin = Ui.px(RIGHT_GAP);
        bar.addView(bell, bellParams);

        // the HTML view: the reference page itself, in 16:9
        FrameLayout web = roundButton(context, IconDrawable.WEB, Color.WHITE, false);
        web.setContentDescription("Interface HTML");
        web.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onWeb();
                }
            }
        });
        LinearLayout.LayoutParams webParams = Ui.lp(Ui.px(BUTTON), Ui.px(BUTTON));
        webParams.leftMargin = Ui.px(RIGHT_GAP);
        bar.addView(web, webParams);

        FrameLayout profile = roundButton(context, IconDrawable.PROFILE, 0xFF111111, true);
        profile.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (TopBar.this.listener != null) {
                    TopBar.this.listener.onProfile();
                }
            }
        });
        LinearLayout.LayoutParams profileParams = Ui.lp(Ui.px(BUTTON), Ui.px(BUTTON));
        profileParams.leftMargin = Ui.px(RIGHT_GAP);
        bar.addView(profile, profileParams);

        setActive(SECTION_NONE);
    }

    private int active = SECTION_NONE;

    /** Background of the bar: translucent over the hero, solid on the inner screens. */
    private android.graphics.drawable.Drawable solidBackground() {
        return style == STYLE_HOME
                ? Ui.overlay(new int[]{0xDD000000, 0x00000000}, new float[]{0f, 1f}, false, false)
                : Ui.shape(0xED0C0C0D, 0, 0, 0);
    }

    /** Switches the home bar between the gradient over the hero and the solid background. */
    public void setSolid(boolean solid) {
        if (style != STYLE_HOME) {
            return;
        }
        setBackground(solid ? Ui.shape(0xED0C0C0D, 0, 0, 0)
                : Ui.overlay(new int[]{0xDD000000, 0x00000000}, new float[]{0f, 1f}, false, false));
        View line = findViewWithTag("line");
        if (line != null) {
            line.setVisibility(solid ? View.VISIBLE : View.GONE);
        }
    }

    private static View ring(Context context, float radius) {
        View ring = new View(context);
        ring.setBackground(Ui.ring(radius, 1.5f));
        ring.setVisibility(View.GONE);
        return ring;
    }

    private static FrameLayout.LayoutParams ringParams() {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(MATCH, MATCH);
        int m = Ui.px(RING);
        params.setMargins(-m, -m, -m, -m);
        return params;
    }

    /** Round icon button: a glyph in a circle, with a white outline when focused. */
    private static FrameLayout roundButton(Context context, int icon, int color, boolean avatar) {
        FrameLayout box = new FrameLayout(context);
        ImageView glyph = new ImageView(context);
        glyph.setImageDrawable(new IconDrawable(icon, color, Ui.px(1.3f)));
        glyph.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        glyph.setPadding(Ui.px(4), Ui.px(4), Ui.px(4), Ui.px(4));
        box.addView(glyph, new FrameLayout.LayoutParams(MATCH, MATCH));
        final View ring = ring(context, BUTTON / 2f + RING);
        box.addView(ring, ringParams());
        box.setBackground(avatar ? Ui.diagonal(0xFFD8D8D8, 0xFF6B6B6B, BUTTON / 2f, 0, 0)
                : Ui.circle(0x00000000));
        box.setFocusable(true);
        box.setFocusableInTouchMode(false);
        box.setClickable(true);
        Ui.hover(box);
        box.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                ring.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
            }
        });
        return box;
    }

    private void applyItem(int index, boolean on, boolean focused) {
        boolean pill = on && style == STYLE_INNER;
        labels[index].setTextColor(pill ? Ui.TEXT_INVERSE
                : (on || focused ? Ui.TEXT : 0xFFC8C8CC));
        labels[index].setTypeface(Ui.inter(on ? 600 : 500));
        unders[index].setVisibility(on && style == STYLE_HOME ? View.VISIBLE : View.GONE);
        if (pill) {
            fills[index].setVisibility(View.VISIBLE);
            fills[index].setBackground(Ui.shape(Ui.ACCENT, ITEM_HEIGHT / 2f, 0, 0));
        } else if (focused) {
            // home: the focused section gets a soft fill
            fills[index].setVisibility(View.VISIBLE);
            fills[index].setBackground(Ui.shape(Ui.FILL_SOFT, ITEM_HEIGHT / 2f, 0, 0));
        } else {
            fills[index].setVisibility(View.GONE);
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
            labels[i].setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.textSize(LABEL_SIZE * scale));
            int pad = Math.round(Ui.px(PAD_X) * scale);
            FrameLayout.LayoutParams labelParams = (FrameLayout.LayoutParams) labels[i].getLayoutParams();
            labelParams.leftMargin = pad;
            labelParams.rightMargin = pad;
            labels[i].setLayoutParams(labelParams);
            FrameLayout.LayoutParams underParams = (FrameLayout.LayoutParams) unders[i].getLayoutParams();
            underParams.leftMargin = pad;
            underParams.rightMargin = pad;
            unders[i].setLayoutParams(underParams);
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) items[i].getLayoutParams();
            params.leftMargin = i == 0 ? 0 : Math.round(Ui.px(GAP) * scale);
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
        // gaps between them shrink together until it does (only the logo, the search pill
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
