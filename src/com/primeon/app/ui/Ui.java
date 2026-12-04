package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Design constants and view helpers. The whole UI is laid out in a fixed 640x360 "design
 * space" (16:9) that is scaled to the 16:9 box of the screen, so the layout is identical on
 * a phone and on a TV.
 * <p>
 * The palette is strictly black, white and gray: every accent, badge, border, icon, focus
 * ring and selection uses one of the constants below. Artwork (posters, channel logos,
 * backdrops) is content and keeps its real colours.
 */
public final class Ui {

    // ------------------------------------------------------------------ palette
    // The tokens of the reference theme: a strictly monochrome interface.
    /** Page background (--bg). */
    public static final int BG = 0xFF0A0A0B;
    /** Home screen: the same base as every other page. */
    public static final int BG_HOME = 0xFF0A0A0B;
    /** Surface 1 (--s1): cards, search fields, category panel of Filmes. */
    public static final int BG_GRAPHITE = 0xFF151516;
    /** Surface 2 (--s2): category panel of Séries. */
    public static final int PANEL = 0xFF212123;
    /** Surface 3 (--s3). */
    public static final int S3 = 0xFF2D2D30;
    /** Top of the profile screen. */
    public static final int BG_TOP = 0xFF0A0A0B;
    /** Search fields (and the outline of dialogs and forms). */
    public static final int FIELD = 0xFF151516;
    public static final int LINE = 0xFF3A3A3E;
    /** Light gray used by small glyphs. */
    public static final int KEY = 0xFFD0D0D0;
    /** Card background when there is no artwork yet. */
    public static final int CARD = 0xFF151516;
    /** Background of the detail dialog. */
    public static final int DIALOG = 0xFF121213;
    public static final int TEXT = 0xFFF4F4F4;
    public static final int TEXT_DIM = 0xFF9A9A9F;
    public static final int TEXT_FAINT = 0xFF85858A;
    public static final int TEXT_INVERSE = 0xFF0A0A0B;
    /** Primary action / selection: white. */
    public static final int ACCENT = 0xFFFFFFFF;
    /** Translucent white fills and hairlines of the reference theme. */
    public static final int FILL_SOFT = 0x14FFFFFF;
    public static final int FILL_HOVER = 0x1AFFFFFF;
    public static final int HAIRLINE = 0x1CFFFFFF;
    public static final int BORDER_SOFT = 0x22FFFFFF;

    // ------------------------------------------------------------------ geometry
    // Design units of the 640x360 space (1 unit = 2 CSS px of the 1280x720 reference).
    /** Side padding of every page (--px). */
    public static final float PAGE_PAD = 35.2f;
    /** Height of the top bar (--hh). */
    public static final float HEADER_HEIGHT = 38f;
    /** Distance between the top of the screen and the content of a page. */
    public static final float PAGE_TOP = 51f;
    /** Width of the category column and the gap before the grid. */
    public static final float SIDE_WIDTH = 140.8f;
    public static final float SIDE_GAP = 15f;
    /** Corner radius of the cards and of the panels. */
    public static final float RADIUS = 8f;
    /** Height of the chips and tabs. */
    public static final float CHIP_HEIGHT = 19f;

    public static final Locale PT_BR = new Locale("pt", "BR");

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    /** Pixels per design unit. Set by {@link #init(Context)} before any view is created. */
    private static float scale = 2f;

    private static Context appContext;
    private static final Map<String, Typeface> FONTS = new HashMap<String, Typeface>();

    private Ui() {
    }

    public static void init(Context context) {
        appContext = context.getApplicationContext();
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        int w = dm.widthPixels;
        int h = dm.heightPixels;
        if (w < h) {
            int t = w;
            w = h;
            h = t;
        }
        int boxHeight = Math.min(h, Math.round(w * 9f / 16f));
        scale = boxHeight / 360f;
        if (scale <= 0f) {
            scale = 1f;
        }
    }

    public static float scale() {
        return scale;
    }

    public static int px(float designUnits) {
        return Math.round(designUnits * scale);
    }

    public static float textSize(float designUnits) {
        return designUnits * scale;
    }

    // ------------------------------------------------------------------ text

    public static TextView label(Context context, String text, float size, int color, boolean bold) {
        return text(context, text, size, color, inter(bold ? 700 : 400));
    }

    public static TextView label(Context context, String text, float size, int color, int style) {
        return text(context, text, size, color, inter(style == Typeface.BOLD ? 700 : 400));
    }

    /** Label with an explicit typeface (one of the bundled fonts). */
    public static TextView text(Context context, String text, float size, int color,
                                Typeface typeface) {
        TextView t = new TextView(context);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize(size));
        t.setTextColor(color);
        t.setTypeface(typeface);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** Medium weight label (category rows of the panel, row titles). */
    public static TextView medium(Context context, String text, float size, int color) {
        return text(context, text, size, color, inter(500));
    }

    /** Bold condensed label (Oswald). */
    public static TextView display(Context context, String text, float size, int color) {
        TextView t = text(context, text, size, color, oswald());
        t.setSingleLine(true);
        return t;
    }

    /** Serif label used by the hero title (Cinzel). */
    public static TextView serif(Context context, String text, float size, int color) {
        return text(context, text, size, color, cinzel());
    }

    // ------------------------------------------------------------------ fonts

    /**
     * Bundled typeface {@code assets/fonts/<name>.ttf}. Falls back to the platform
     * sans-serif when the file is missing, so the app never crashes on a stripped build.
     */
    public static Typeface font(String name) {
        Typeface typeface = FONTS.get(name);
        if (typeface == null) {
            try {
                typeface = Typeface.createFromAsset(appContext.getAssets(), "fonts/" + name + ".ttf");
            } catch (Exception e) {
                typeface = Typeface.create("sans-serif", Typeface.NORMAL);
            }
            FONTS.put(name, typeface);
        }
        return typeface;
    }

    /** Inter at the given weight (300, 400, 500, 600, 700 or 800). */
    public static Typeface inter(int weight) {
        return font("inter-" + weight);
    }

    public static Typeface cinzel() {
        return font("cinzel-500");
    }

    public static Typeface oswald() {
        return font("oswald-700");
    }

    /** Montserrat at the given weight (300, 500, 700 or 800). */
    public static Typeface montserrat(int weight) {
        return font("montserrat-" + weight);
    }

    /** Upper-case label with letter spacing (em). */
    public static TextView caps(Context context, String text, float size, int color, boolean bold,
                                float spacing) {
        TextView t = label(context, text == null ? "" : text.toUpperCase(PT_BR), size, color, bold);
        t.setLetterSpacing(spacing);
        return t;
    }

    /** Shrinks the text so that it fits {@code maxWidthPx} (never below {@code minUnits}). */
    public static void fitText(TextView view, String text, int maxWidthPx, float maxUnits,
                                float minUnits) {
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize(maxUnits));
        float width = view.getPaint().measureText(text);
        if (width > maxWidthPx && width > 0f) {
            float size = Math.max(minUnits, maxUnits * maxWidthPx / width);
            view.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize(size));
        }
    }

    public static void ellipsize(TextView text, int maxLines) {
        text.setMaxLines(maxLines);
        text.setEllipsize(TextUtils.TruncateAt.END);
    }

    /**
     * Shrinks the text until it fits in {@code maxLines} lines of {@code maxWidthPx} (never
     * below {@code minUnits}); the text is left ellipsized when even the smallest size does
     * not fit.
     */
    public static void fitLines(TextView view, String text, int maxWidthPx, float maxUnits,
                                float minUnits, int maxLines, Layout.Alignment alignment) {
        fitLinesSize(view, text, maxWidthPx, maxUnits, minUnits, maxLines, alignment);
    }

    /** Same as {@link #fitLines}; returns the size that was chosen, in design units. */
    public static float fitLinesSize(TextView view, String text, int maxWidthPx, float maxUnits,
                                     float minUnits, int maxLines, Layout.Alignment alignment) {
        view.setText(text);
        view.setMaxLines(maxLines);
        view.setEllipsize(TextUtils.TruncateAt.END);
        TextPaint paint = view.getPaint();
        float size = maxUnits;
        int width = Math.max(1, maxWidthPx);
        for (; size > minUnits; size -= 0.5f) {
            paint.setTextSize(textSize(size));
            StaticLayout layout = StaticLayout.Builder
                    .obtain(text, 0, text.length(), paint, width)
                    .setAlignment(alignment)
                    .setMaxLines(maxLines)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .build();
            if (layout.getEllipsisCount(layout.getLineCount() - 1) == 0) {
                break;
            }
        }
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize(size));
        return size;
    }

    // ------------------------------------------------------------------ shapes

    public static GradientDrawable shape(int color, float radius, int strokeColor, float strokeWidth) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(px(radius));
        if (strokeWidth > 0) {
            d.setStroke(Math.max(1, px(strokeWidth)), strokeColor);
        }
        return d;
    }

    /** White outline used by every focused element. */
    public static GradientDrawable ring(float radius, float width) {
        return shape(0x00000000, radius, Color.WHITE, width);
    }

    /** Background of a top bar item: soft gray fill and a white outline when focused. */
    public static StateListDrawable navBackground() {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused}, shape(0x26FFFFFF, 4, Color.WHITE, 0.8f));
        d.addState(new int[]{android.R.attr.state_pressed}, shape(0x3DFFFFFF, 4, 0, 0));
        d.addState(new int[0], shape(0x00000000, 4, 0, 0));
        return d;
    }

    /** Background of a plain icon button: soft highlight on focus/press. */
    public static StateListDrawable iconBackground() {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused}, shape(0x2EFFFFFF, 4, Color.WHITE, 1));
        d.addState(new int[]{android.R.attr.state_pressed}, shape(0x4DFFFFFF, 4, 0, 0));
        d.addState(new int[0], shape(0x00000000, 4, 0, 0));
        return d;
    }

    public static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    /** Mixes two opaque colours (0 = {@code a}, 1 = {@code b}). */
    public static int mix(int a, int b, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        return Color.argb(0xFF,
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * k),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * k),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k));
    }

    /** Round background. */
    public static GradientDrawable circle(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    /** Clips the children of {@code view} to a rounded rectangle. */
    public static void roundClip(final View view, final float radius) {
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(radius));
            }
        });
        view.setClipToOutline(true);
    }

    // ------------------------------------------------------------------ views

    /**
     * Pill button of the hero: primary = white fill with black text; secondary = translucent
     * dark fill with a soft outline. The focused pill gets a white ring around it.
     * The caller sets the height; the width wraps the content.
     */
    public static FrameLayout pill(Context context, String text, int icon, boolean primary,
                                   float radius, View.OnClickListener listener) {
        return pill(context, text, icon, primary, radius, listener, null);
    }

    /**
     * Same as {@link #pill(Context, String, int, boolean, float, View.OnClickListener)} and
     * also calls {@code extraFocus} on every focus change (the ring is still drawn).
     */
    public static FrameLayout pill(Context context, String text, int icon, boolean primary,
                                   float radius, View.OnClickListener listener,
                                   final View.OnFocusChangeListener extraFocus) {
        final FrameLayout wrap = new FrameLayout(context);
        wrap.setPadding(px(1.75f), px(1.75f), px(1.75f), px(1.75f));
        wrap.setFocusable(true);
        wrap.setFocusableInTouchMode(false);
        wrap.setClickable(true);

        final LinearLayout inner = row(context);
        inner.setGravity(Gravity.CENTER);
        inner.setPadding(px(11), 0, px(11), 0);
        final ImageView glyph = new ImageView(context);
        glyph.setScaleType(ImageView.ScaleType.FIT_CENTER);
        final TextView label = text(context, text, 7.5f, primary ? TEXT_INVERSE : TEXT, inter(600));
        label.setSingleLine(true);
        if (icon >= 0) {
            glyph.setImageDrawable(new IconDrawable(icon, primary ? TEXT_INVERSE : TEXT, px(1.5f)));
            inner.addView(glyph, lp(px(9), px(9)));
            LinearLayout.LayoutParams labelParams = lp(WRAP, WRAP);
            labelParams.leftMargin = px(5);
            inner.addView(label, labelParams);
        } else {
            inner.addView(label, lp(WRAP, WRAP));
        }
        wrap.addView(inner, new FrameLayout.LayoutParams(MATCH, MATCH));

        final View ring = new View(context);
        ring.setBackground(ring(radius + 1.75f, 1.5f));
        ring.setVisibility(View.GONE);
        wrap.addView(ring, new FrameLayout.LayoutParams(MATCH, MATCH));

        // white with black text (primary) or translucent with a hairline; a white outline
        // when it has the focus
        final int fill = primary ? ACCENT : 0x1FFFFFFF;
        final int fillFocused = primary ? 0xFFE4E4E4 : 0x33FFFFFF;
        final int line = primary ? ACCENT : 0x30FFFFFF;
        inner.setBackground(shape(fill, radius, line, 0.5f));
        wrap.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                ring.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
                inner.setBackground(shape(hasFocus ? fillFocused : fill, radius, line, 0.5f));
                if (extraFocus != null) {
                    extraFocus.onFocusChange(v, hasFocus);
                }
            }
        });
        hover(wrap);
        if (listener != null) {
            wrap.setOnClickListener(listener);
        }
        return wrap;
    }

    /**
     * Row of a menu or option list. Selected rows are a white block with black text; the
     * focused row gets a white ring (and a gray fill when it is not the selected one).
     */
    public static FrameLayout optionRow(Context context, String text, boolean selected,
                                        View.OnClickListener click) {
        final FrameLayout wrap = new FrameLayout(context);
        wrap.setPadding(px(1.5f), px(1.5f), px(1.5f), px(1.5f));
        wrap.setFocusable(true);
        wrap.setFocusableInTouchMode(false);
        wrap.setClickable(true);

        final boolean sel = selected;
        final TextView label = text(context, text, 7f, sel ? TEXT_INVERSE : TEXT,
                inter(sel ? 700 : 400));
        label.setGravity(Gravity.CENTER_VERTICAL);
        label.setSingleLine(true);
        ellipsize(label, 1);
        label.setPadding(px(6), 0, px(6), 0);
        final int fill = sel ? ACCENT : 0x00000000;
        label.setBackground(shape(fill, 6, 0, 0));
        wrap.addView(label, new FrameLayout.LayoutParams(MATCH, MATCH));

        final View ring = new View(context);
        ring.setBackground(ring(7.5f, 1f));
        ring.setVisibility(View.GONE);
        wrap.addView(ring, new FrameLayout.LayoutParams(MATCH, MATCH));

        wrap.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                ring.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
                label.setBackground(shape(hasFocus && !sel ? 0x14FFFFFF : fill, 6, 0, 0));
            }
        });
        hover(wrap);
        if (click != null) {
            wrap.setOnClickListener(click);
        }
        return wrap;
    }

    /** Rectangular action button (dialogs, forms, error panels). */
    public static FrameLayout button(Context context, String text, boolean primary,
                                     View.OnClickListener listener) {
        return pill(context, text, -1, primary, 5.5f, listener);
    }

    /** Bare text button without focus ring: white text, slightly brighter when focused. */
    public static TextView textButton(Context context, String text, float size,
                                      View.OnClickListener listener) {
        final TextView view = label(context, text, size, TEXT_DIM, false);
        view.setPadding(px(4), px(2), px(4), px(2));
        view.setBackground(navBackground());
        view.setFocusable(true);
        view.setFocusableInTouchMode(false);
        view.setClickable(true);
        view.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                view.setTextColor(hasFocus ? TEXT : TEXT_DIM);
            }
        });
        hover(view);
        if (listener != null) {
            view.setOnClickListener(listener);
        }
        return view;
    }

    public static LinearLayout.LayoutParams pillParams(float width, float height) {
        return new LinearLayout.LayoutParams(width == WRAP ? WRAP : px(width), px(height));
    }

    /** Focusable icon button; the glyph is {@code glyph} design units inside a {@code touch} box. */
    public static ImageView iconButton(Context context, int icon, float glyph, float touch, int color) {
        ImageView b = new ImageView(context);
        b.setImageDrawable(new IconDrawable(icon, color, Math.max(1.5f, px(glyph) / 12f)));
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        b.setBackground(iconBackground());
        b.setFocusable(true);
        b.setFocusableInTouchMode(false);
        b.setClickable(true);
        hover(b);
        return b;
    }

    /** Indeterminate progress indicator in gray (the platform default is the accent colour). */
    public static ProgressBar spinner(Context context) {
        ProgressBar bar = new ProgressBar(context);
        bar.setIndeterminate(true);
        Drawable drawable = bar.getIndeterminateDrawable();
        if (drawable != null) {
            drawable.setColorFilter(TEXT_DIM, PorterDuff.Mode.SRC_IN);
        }
        return bar;
    }

    /** Monochrome text field: white text, gray hint, white cursor and selection highlight. */
    public static void styleInput(EditText field) {
        field.setTextColor(TEXT);
        field.setHintTextColor(TEXT_FAINT);
        field.setHighlightColor(0x55FFFFFF);
        try {
            // public since API 29, hidden (but present) before: call it reflectively
            java.lang.reflect.Method method =
                    TextView.class.getMethod("setTextCursorDrawable", Drawable.class);
            GradientDrawable cursor = new GradientDrawable();
            cursor.setColor(Color.WHITE);
            cursor.setSize(Math.max(1, px(0.8f)), px(10));
            method.invoke(field, cursor);
        } catch (Exception ignored) {
            // older platform without the method: the cursor keeps the theme colour
        }
    }

    public static LinearLayout column(Context context) {
        LinearLayout l = new LinearLayout(context);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context context) {
        LinearLayout l = new LinearLayout(context);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    public static LinearLayout.LayoutParams lp(int width, int height, float weight) {
        return new LinearLayout.LayoutParams(width, height, weight);
    }

    /** Parses a "#RRGGBB" colour; returns {@code fallback} when the text is not a colour. */
    public static int color(String hex, int fallback) {
        try {
            return Color.parseColor(hex);
        } catch (Exception e) {
            return fallback;
        }
    }

    public static void immersive(Window window) {
        window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        View decor = window.getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    /** Makes {@code view} D-pad focusable and toggles {@code border} when it gains focus. */
    public static void focusable(final View view, final View border) {
        focusable(view, border, null);
    }

    /**
     * Same as {@link #focusable(View, View)} and also calls {@code extra} on every focus
     * change.
     */
    public static void focusable(final View view, final View border,
                                 final View.OnFocusChangeListener extra) {
        view.setFocusable(true);
        view.setFocusableInTouchMode(false);
        if (border != null || extra != null) {
            view.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                public void onFocusChange(View v, boolean hasFocus) {
                    if (border != null) {
                        border.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
                    }
                    if (extra != null) {
                        extra.onFocusChange(v, hasFocus);
                    }
                }
            });
        }
        hover(view);
    }

    /** Mouse hover behaves like the D-pad: the hovered view takes the focus. */
    public static void hover(final View view) {
        view.setOnHoverListener(new View.OnHoverListener() {
            public boolean onHover(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_HOVER_ENTER && v.isFocusable()
                        && !v.isFocused()) {
                    v.requestFocus();
                }
                return false;
            }
        });
    }

    /** Requests focus on the first child once the list has been laid out. */
    public static void focusFirst(final ViewGroup group) {
        if (group == null) {
            return;
        }
        Runnable focus = new Runnable() {
            public void run() {
                View child = group.getChildAt(0);
                if (child != null && !child.isFocused()) {
                    child.requestFocus();
                }
            }
        };
        // now, and again after the list has laid out its new children
        group.post(focus);
        group.postDelayed(focus, 120L);
    }

    // ------------------------------------------------------------------ theme helpers

    /**
     * Gradient drawn over the whole view: {@code colors} / {@code positions} run from the
     * start to the end of the box (left to right, top to bottom or bottom to top).
     */
    public static Drawable overlay(final int[] colors, final float[] positions,
                                   final boolean horizontal, final boolean fromBottom) {
        return new Drawable() {
            private final android.graphics.Paint paint = new android.graphics.Paint();

            @Override
            public void draw(android.graphics.Canvas canvas) {
                android.graphics.Rect b = getBounds();
                float x0 = b.left;
                float y0 = fromBottom ? b.bottom : b.top;
                float x1 = horizontal ? b.right : b.left;
                float y1 = horizontal ? b.top : (fromBottom ? b.top : b.bottom);
                paint.setShader(new android.graphics.LinearGradient(x0, y0, x1, y1, colors,
                        positions, android.graphics.Shader.TileMode.CLAMP));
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

    /**
     * Action button of the hero and of the detail screens: 23 units high, white with black
     * text (primary) or translucent with a hairline; a white outline when it has the focus.
     * An empty {@code text} gives a square icon button.
     */
    public static FrameLayout action(Context context, String text, int icon, boolean primary,
                                     View.OnClickListener click,
                                     final View.OnFocusChangeListener extra) {
        final FrameLayout wrap = new FrameLayout(context);
        final LinearLayout inner = row(context);
        inner.setGravity(Gravity.CENTER);
        boolean square = text == null || text.length() == 0;
        inner.setPadding(square ? 0 : px(11), 0, square ? 0 : px(11), 0);
        wrap.addView(inner, new FrameLayout.LayoutParams(MATCH, MATCH));
        if (icon >= 0) {
            ImageView glyph = new ImageView(context);
            glyph.setScaleType(ImageView.ScaleType.FIT_CENTER);
            glyph.setImageDrawable(new IconDrawable(icon, primary ? TEXT_INVERSE : TEXT, px(1.5f)));
            inner.addView(glyph, lp(px(9), px(9)));
        }
        if (!square) {
            TextView label = text(context, text, 7.5f, primary ? TEXT_INVERSE : TEXT, inter(600));
            LinearLayout.LayoutParams labelParams = lp(WRAP, WRAP);
            if (icon >= 0) {
                labelParams.leftMargin = px(5);
            }
            inner.addView(label, labelParams);
        }
        final View ring = new View(context);
        ring.setBackground(ring(5.5f + 1.75f, 1.5f));
        ring.setVisibility(View.GONE);
        FrameLayout.LayoutParams ringParams = new FrameLayout.LayoutParams(MATCH, MATCH);
        int m = px(1.75f);
        ringParams.setMargins(-m, -m, -m, -m);
        wrap.addView(ring, ringParams);
        final int fill = primary ? ACCENT : 0x1FFFFFFF;
        inner.setBackground(shape(fill, 5.5f, primary ? ACCENT : 0x30FFFFFF, 0.5f));
        wrap.setFocusable(true);
        wrap.setFocusableInTouchMode(false);
        wrap.setClickable(true);
        wrap.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                ring.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
                inner.setBackground(shape(primary ? (hasFocus ? 0xFFE4E4E4 : ACCENT)
                                : (hasFocus ? 0x33FFFFFF : 0x1FFFFFFF), 5.5f,
                        primary ? ACCENT : 0x30FFFFFF, 0.5f));
                if (extra != null) {
                    extra.onFocusChange(v, hasFocus);
                }
            }
        });
        hover(wrap);
        if (click != null) {
            wrap.setOnClickListener(click);
        }
        return wrap;
    }

    /** Row of the TV category list: graphite gradient, brighter with a white outline on focus. */
    public static GradientDrawable tvRow(boolean focused) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                focused ? new int[]{0xFF3C3C40, 0xFF27272A} : new int[]{0xFF313134, 0xFF1E1E20});
        d.setCornerRadius(px(10));
        d.setStroke(Math.max(1, px(focused ? 1f : 0.5f)), focused ? Color.WHITE : 0x1FFFFFFF);
        return d;
    }

    /** Two-stop linear gradient (top-left to bottom-right) with rounded corners. */
    public static GradientDrawable diagonal(int start, int end, float radius, int strokeColor,
                                            float strokeWidth) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{start, end});
        d.setCornerRadius(px(radius));
        if (strokeWidth > 0) {
            d.setStroke(Math.max(1, px(strokeWidth)), strokeColor);
        }
        return d;
    }
}
