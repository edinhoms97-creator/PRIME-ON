package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Design constants and view helpers. The whole UI is laid out in a fixed 640x360 "design
 * space" that is scaled to the 16:9 box of the screen, so the layout is identical on a
 * phone and on a TV.
 */
public final class Ui {

    public static final int BG = 0xFF0B0B10;
    public static final int BG_TOP = 0xFF15151D;
    public static final int PANEL = 0xFF000000;
    public static final int PANEL_SOFT = 0xFF101016;
    public static final int CARD = 0xFF1B1B22;
    public static final int FIELD = 0xFF26262E;
    public static final int ACCENT = 0xFF1F3BFF;
    public static final int ACCENT_DARK = 0xFF1528B8;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_DIM = 0xFFB4B4BE;
    public static final int TEXT_FAINT = 0xFF7C7C88;
    public static final int DIVIDER = 0xFF26262E;
    public static final int RATING = 0xFF1E88E5;
    public static final int DANGER = 0xFFE53935;
    public static final int OK = 0xFF43A047;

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

    public static int px(float designUnits) {
        return Math.round(designUnits * scale);
    }

    public static float textSize(float designUnits) {
        return designUnits * scale;
    }

    public static TextView label(Context context, String text, float size, int color, boolean bold) {
        TextView t = new TextView(context);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize(size));
        t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        return t;
    }

    public static GradientDrawable shape(int color, float radius, int strokeColor, int strokeWidth) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(px(radius));
        if (strokeWidth > 0) {
            d.setStroke(Math.max(1, px(strokeWidth)), strokeColor);
        }
        return d;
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

    public static int darken(int color) {
        float factor = 0.75f;
        return Color.argb(Color.alpha(color),
                Math.round(Color.red(color) * factor),
                Math.round(Color.green(color) * factor),
                Math.round(Color.blue(color) * factor));
    }

    /** TextView styled as a button (focusable, works with D-pad and touch). */
    public static TextView button(Context context, String text, int color, View.OnClickListener listener) {
        TextView b = label(context, text, 12, Color.WHITE, true);
        b.setGravity(android.view.Gravity.CENTER);
        b.setBackground(buttonBackground(color));
        b.setPadding(px(12), px(8), px(12), px(8));
        b.setFocusable(true);
        b.setFocusableInTouchMode(false);
        b.setClickable(true);
        if (listener != null) {
            b.setOnClickListener(listener);
        }
        return b;
    }

    /** Round avatar background. */
    public static GradientDrawable circle(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    public static LinearLayout column(Context context) {
        LinearLayout l = new LinearLayout(context);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context context) {
        LinearLayout l = new LinearLayout(context);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(android.view.Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    public static LinearLayout.LayoutParams lp(int width, int height, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height, weight);
        return p;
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

    public static void ellipsize(TextView text, int maxLines) {
        text.setMaxLines(maxLines);
        text.setEllipsize(TextUtils.TruncateAt.END);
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
    }

    /** Requests focus on the first child once the list has been laid out. */
    public static void focusFirst(final ViewGroup group) {
        if (group == null) {
            return;
        }
        group.post(new Runnable() {
            public void run() {
                View child = group.getChildAt(0);
                if (child != null) {
                    child.requestFocus();
                }
            }
        });
    }
}
