package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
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

import java.util.Locale;

/**
 * Design constants and view helpers. The whole UI is laid out in a fixed 640x360 "design
 * space" (16:9) that is scaled to the 16:9 box of the screen, so the layout is identical on
 * a phone and on a TV.
 * <p>
 * The palette is strictly black, white and gray: every accent, badge, border, icon, focus
 * ring and selection uses one of the constants below. Artwork (posters, channel logos) is
 * content and keeps its own colours unless the user turns on the gray artwork option.
 */
public final class Ui {

    // ------------------------------------------------------------------ palette
    public static final int BG = 0xFF000000;
    public static final int BG_TOP = 0xFF000000;
    public static final int PANEL = 0xFF000000;
    public static final int PANEL_SOFT = 0xFF0E0E0E;
    public static final int CARD = 0xFF161616;
    /** Translucent gray card used over the smoky backdrop (channels, posters, settings). */
    public static final int GLASS = 0xB81A1A1A;
    public static final int FIELD = 0xFF1B1B1B;
    public static final int LINE = 0xFF2E2E2E;
    public static final int DIVIDER = 0xFF1E1E1E;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_DIM = 0xFFB8B8B8;
    public static final int TEXT_FAINT = 0xFF8C8C8C;
    public static final int TEXT_INVERSE = 0xFF000000;
    /** Primary action / selection: white. */
    public static final int ACCENT = 0xFFFFFFFF;
    public static final int ACCENT_DARK = 0xFFDADADA;
    /** Rating badge: light gray with black text. */
    public static final int BADGE = 0xFFE6E6E6;
    public static final int BUTTON = 0xFF2B2B2B;
    public static final int KEY = 0xFFD0D0D0;
    public static final int DANGER = 0xFF9A9A9A;
    public static final int OK = 0xFF6E6E6E;

    public static final Locale PT_BR = new Locale("pt", "BR");

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    /** Pixels per design unit. Set by {@link #init(Context)} before any view is created. */
    private static float scale = 2f;

    private Ui() {
    }

    public static void init(Context context) {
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
        return label(context, text, size, color, bold ? Typeface.BOLD : Typeface.NORMAL);
    }

    public static TextView label(Context context, String text, float size, int color, int style) {
        TextView t = new TextView(context);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize(size));
        t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif", style));
        t.setIncludeFontPadding(false);
        return t;
    }

    /** Bold condensed label used by the title logo. */
    public static TextView display(Context context, String text, float size, int color) {
        TextView t = new TextView(context);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize(size));
        t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        return t;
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
        float size = maxUnits;
        if (width > maxWidthPx && width > 0f) {
            size = Math.max(minUnits, maxUnits * maxWidthPx / width);
        }
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize(size));
    }

    public static void ellipsize(TextView text, int maxLines) {
        text.setMaxLines(maxLines);
        text.setEllipsize(TextUtils.TruncateAt.END);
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

    public static GradientDrawable gradient(GradientDrawable.Orientation orientation, int[] colors) {
        return new GradientDrawable(orientation, colors);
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

    public static int darken(int color) {
        float factor = 0.75f;
        return Color.argb(Color.alpha(color),
                Math.round(Color.red(color) * factor),
                Math.round(Color.green(color) * factor),
                Math.round(Color.blue(color) * factor));
    }

    public static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    /** Round avatar background. */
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
     * Pill button of the hero (image 1): primary = white fill with black text; secondary =
     * transparent with a white outline. The focused pill gets a white ring around it.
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
        wrap.setPadding(px(1.5f), px(1.5f), px(1.5f), px(1.5f));
        wrap.setFocusable(true);
        wrap.setFocusableInTouchMode(false);
        wrap.setClickable(true);

        final LinearLayout inner = row(context);
        inner.setGravity(Gravity.CENTER);
        inner.setPadding(px(10), 0, px(10), 0);
        final ImageView glyph = new ImageView(context);
        glyph.setScaleType(ImageView.ScaleType.FIT_CENTER);
        final TextView label = label(context, text, 8.2f, primary ? TEXT_INVERSE : TEXT, true);
        if (icon >= 0) {
            glyph.setImageDrawable(new IconDrawable(icon, primary ? TEXT_INVERSE : TEXT, px(1.6f)));
            inner.addView(glyph, lp(px(8.5f), px(8.5f)));
            LinearLayout.LayoutParams labelParams = lp(WRAP, WRAP);
            labelParams.leftMargin = px(4);
            inner.addView(label, labelParams);
        } else {
            inner.addView(label, lp(WRAP, WRAP));
        }
        wrap.addView(inner, new FrameLayout.LayoutParams(MATCH, MATCH));

        final View ring = new View(context);
        ring.setBackground(shape(0x00000000, radius + 1.5f, Color.WHITE, 1.3f));
        ring.setVisibility(View.GONE);
        wrap.addView(ring, new FrameLayout.LayoutParams(MATCH, MATCH));

        final int fill = primary ? ACCENT : 0x00000000;
        final int fillFocused = primary ? ACCENT : 0xFF3A3A3A;
        final float outline = primary ? 0f : 0.8f;
        inner.setBackground(shape(fill, radius, Color.WHITE, outline));
        wrap.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                ring.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
                inner.setBackground(shape(hasFocus ? fillFocused : fill, radius, Color.WHITE,
                        hasFocus ? 0f : outline));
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
        final TextView label = label(context, text, 9.6f, sel ? TEXT_INVERSE : TEXT, false);
        label.setGravity(Gravity.CENTER_VERTICAL);
        label.setSingleLine(true);
        ellipsize(label, 1);
        label.setPadding(px(8), 0, px(8), 0);
        final int fill = sel ? ACCENT : 0x00000000;
        label.setBackground(shape(fill, 3, 0, 0));
        wrap.addView(label, new FrameLayout.LayoutParams(MATCH, MATCH));

        final View ring = new View(context);
        ring.setBackground(shape(0x00000000, 4.5f, Color.WHITE, 1.2f));
        ring.setVisibility(View.GONE);
        wrap.addView(ring, new FrameLayout.LayoutParams(MATCH, MATCH));

        wrap.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                ring.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
                label.setBackground(shape(hasFocus && !sel ? 0xFF2C2C2C : fill, 3, 0, 0));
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
        return pill(context, text, -1, primary, 4, listener);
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

    public static void margins(ViewGroup.MarginLayoutParams p, float left, float top, float right, float bottom) {
        p.setMargins(px(left), px(top), px(right), px(bottom));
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

    public static int color(String hex, int fallback) {
        try {
            return Color.parseColor(hex);
        } catch (Exception e) {
            return fallback;
        }
    }

    /** Makes {@code view} D-pad focusable and toggles {@code border} when it gains focus. */
    public static void focusable(final View view, final View border) {
        focusable(view, border, null);
    }

    /**
     * Same as {@link #focusable(View, View)} and also calls {@code extra} on every focus
     * change (used by the home rows to preview the focused item in the hero).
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
}
