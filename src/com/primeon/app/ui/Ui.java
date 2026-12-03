package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Design constants and view helpers. The whole UI is laid out in a fixed 640x360 "design
 * space" (16:9) that is scaled to the 16:9 box of the screen, so the layout is identical on
 * a phone and on a TV.
 */
public final class Ui {

    public static final int BG = 0xFF000000;
    public static final int BG_TOP = 0xFF0B0B10;
    public static final int PANEL = 0xFF000000;
    public static final int PANEL_SOFT = 0xFF101016;
    public static final int CARD = 0xFF1B1B22;
    /** Translucent "glass" card used over the smoky backdrop (channels, posters, settings). */
    public static final int GLASS = 0xB81C1C20;
    public static final int FIELD = 0xFF1B1B1B;
    /** Selection blue of the category rows. */
    public static final int ACCENT = 0xFF0001D8;
    public static final int ACCENT_DARK = 0xFF0002A8;
    /** Brand red of the home screen. */
    public static final int BRAND = 0xFFB00805;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_DIM = 0xFFB4B4BE;
    public static final int TEXT_FAINT = 0xFF8A8A8A;
    public static final int DIVIDER = 0xFF1A1A1A;
    public static final int RATING = 0xFF1D86C7;
    public static final int KEY = 0xFFF2C21A;
    public static final int DANGER = 0xFFE53935;
    public static final int OK = 0xFF43A047;
    public static final int BUTTON = 0xFF3A3A44;

    public static final Locale PT_BR = new Locale("pt", "BR");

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

    /** Bold condensed label used by the home title logo. */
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

    public static StateListDrawable navBackground() {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused}, shape(ACCENT_DARK, 6, Color.WHITE, 2));
        d.addState(new int[]{android.R.attr.state_selected}, shape(ACCENT, 6, 0, 0));
        d.addState(new int[0], shape(0x00000000, 6, 0, 0));
        return d;
    }

    public static StateListDrawable buttonBackground(int color) {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused}, shape(color, 6, Color.WHITE, 2));
        d.addState(new int[]{android.R.attr.state_pressed}, shape(darken(color), 6, 0, 0));
        d.addState(new int[0], shape(color, 6, 0, 0));
        return d;
    }

    /** Background of a list row: blue when selected, white outline when focused. */
    public static StateListDrawable rowBackground(boolean selected) {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused},
                shape(selected ? ACCENT : 0xFF2C2C34, 3, Color.WHITE, 1.5f));
        d.addState(new int[]{android.R.attr.state_pressed},
                shape(selected ? ACCENT_DARK : 0xFF2C2C34, 3, 0, 0));
        d.addState(new int[0], shape(selected ? ACCENT : 0x00000000, 3, 0, 0));
        return d;
    }

    /** Background of a plain icon button: soft highlight on focus/press. */
    public static StateListDrawable iconBackground() {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused}, shape(0x38FFFFFF, 4, Color.WHITE, 1));
        d.addState(new int[]{android.R.attr.state_pressed}, shape(0x55FFFFFF, 4, 0, 0));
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

    /** TextView styled as a button (focusable, works with D-pad and touch). */
    public static TextView button(Context context, String text, int color, View.OnClickListener listener) {
        TextView b = label(context, text, 12, Color.WHITE, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(buttonBackground(color));
        b.setPadding(px(12), px(8), px(12), px(8));
        b.setFocusable(true);
        b.setFocusableInTouchMode(false);
        b.setClickable(true);
        hover(b);
        if (listener != null) {
            b.setOnClickListener(listener);
        }
        return b;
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
        view.setFocusable(true);
        view.setFocusableInTouchMode(false);
        if (border != null) {
            view.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                public void onFocusChange(View v, boolean hasFocus) {
                    border.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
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
