package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;

/**
 * Procedural backgrounds: a near-black vertical gradient that melts into black at the
 * bottom and on the side edges. Everything is generated once at runtime, so the app ships
 * no image asset for them.
 * <ul>
 * <li>{@link #KIND_HOME}: the home screen (the hero fades into the top of the gradient);</li>
 * <li>{@link #KIND_MATTE}: Filmes, Séries, Watch List, Novos &amp; Recentes and Busca;</li>
 * <li>{@link #KIND_DARK}: TV, the darkest one.</li>
 * </ul>
 */
public final class Backdrop {

    public static final int KIND_MATTE = 0;
    public static final int KIND_DARK = 1;
    public static final int KIND_HOME = 2;

    private static final int WIDTH = 640;
    private static final int HEIGHT = 360;

    private static final float[] STOPS = {0f, 0.45f, 0.8f, 1f};

    /** Home: the first half keeps {@link Ui#BG_HOME}, the colour the hero fades into. */
    private static final int[] HOME_COLORS = {
            Ui.BG_HOME, Ui.BG_HOME, 0xFF0C0D10, 0xFF000000
    };
    private static final float[] HOME_STOPS = {0f, 0.55f, 0.82f, 1f};

    private static final int[] MATTE_COLORS = {
            0xFF15171B, 0xFF0E0F12, 0xFF08090B, 0xFF000000
    };

    private static final int[] DARK_COLORS = {
            0xFF121417, 0xFF0B0C0E, 0xFF050506, 0xFF000000
    };

    private static Bitmap matte;
    private static Bitmap dark;
    private static Bitmap home;

    private Backdrop() {
    }

    private static void radial(Canvas canvas, Paint paint, float cx, float cy, float radius,
                               int[] colors, float[] stops) {
        paint.setShader(new RadialGradient(cx, cy, radius, colors, stops, Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, WIDTH, HEIGHT, paint);
    }

    private static void band(Canvas canvas, Paint paint, float x0, float y0, float x1, float y1,
                             int from, int to, float left, float top, float right, float bottom) {
        paint.setShader(new LinearGradient(x0, y0, x1, y1, new int[]{from, to}, null,
                Shader.TileMode.CLAMP));
        canvas.drawRect(left, top, right, bottom, paint);
    }

    /**
     * Near-black gradient with black fades: a vertical gradient from the top to pure black
     * at the bottom, a soft light falling from the top and black fades on the left and
     * right edges. Dithered, so the dark ramp does not show bands on a TV.
     */
    private static Bitmap build(int[] colors, float[] stops, int topLight) {
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setDither(true);

        paint.setShader(new LinearGradient(0f, 0f, 0f, HEIGHT, colors, stops,
                Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, WIDTH, HEIGHT, paint);

        // light coming from above the top edge
        radial(canvas, paint, WIDTH * 0.5f, -HEIGHT * 0.12f, WIDTH * 0.7f,
                new int[]{topLight, withAlpha(topLight, 0)},
                new float[]{0f, 1f});

        // black fades: left edge, right edge and bottom
        band(canvas, paint, 0f, 0f, WIDTH * 0.16f, 0f, 0x99000000, 0x00000000,
                0f, 0f, WIDTH * 0.16f, HEIGHT);
        band(canvas, paint, WIDTH, 0f, WIDTH * 0.84f, 0f, 0x99000000, 0x00000000,
                WIDTH * 0.84f, 0f, WIDTH, HEIGHT);
        band(canvas, paint, 0f, HEIGHT * 0.7f, 0f, HEIGHT, 0x00000000, 0xCC000000,
                0f, HEIGHT * 0.7f, WIDTH, HEIGHT);

        return bitmap;
    }

    /** Background of the home screen. */
    public static Bitmap home() {
        if (home == null) {
            home = build(HOME_COLORS, HOME_STOPS, 0x10FFFFFF);
        }
        return home;
    }

    /** Background of the catalogue screens (Filmes, Séries, Watch List, Novos & Recentes). */
    public static Bitmap matte() {
        if (matte == null) {
            matte = build(MATTE_COLORS, STOPS, 0x14FFFFFF);
        }
        return matte;
    }

    /** Background of the TV screen: the darkest gradient. */
    public static Bitmap dark() {
        if (dark == null) {
            dark = build(DARK_COLORS, STOPS, 0x1AFFFFFF);
        }
        return dark;
    }

    public static Bitmap bitmap(int kind) {
        return kind == KIND_DARK ? dark() : (kind == KIND_HOME ? home() : matte());
    }

    /** ImageView filled with one of the backgrounds (scales with the 16:9 box). */
    public static ImageView view(Context context, int kind) {
        ImageView image = new ImageView(context);
        image.setScaleType(ImageView.ScaleType.FIT_XY);
        image.setImageBitmap(bitmap(kind));
        return image;
    }

    /** Black fade from the left edge (opaque) to {@code width} design units (transparent). */
    public static Drawable fadeLeft(int width, int alpha) {
        return fadeLeft(width, Color.BLACK, alpha);
    }

    /**
     * Fade of {@code color} from the left edge (opaque) to {@code width} design units
     * (transparent); the alpha is spread over the width so the fade has no hard end.
     */
    public static Drawable fadeLeft(int width, int color, int alpha) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{withAlpha(color, alpha), withAlpha(color, alpha * 82 / 100),
                        withAlpha(color, alpha * 52 / 100), withAlpha(color, alpha * 24 / 100),
                        withAlpha(color, alpha * 7 / 100), withAlpha(color, 0)});
        d.setSize(Ui.px(width), 1);
        return d;
    }

    /** Black fade towards the bottom edge. */
    public static Drawable fadeBottom(int alpha) {
        return fadeBottom(Color.BLACK, alpha);
    }

    /** Fade of {@code color} towards the bottom edge (the hero melts into the page). */
    public static Drawable fadeBottom(int color, int alpha) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(color, 0), withAlpha(color, alpha * 12 / 100),
                        withAlpha(color, alpha * 36 / 100), withAlpha(color, alpha * 66 / 100),
                        withAlpha(color, alpha * 90 / 100), withAlpha(color, alpha)});
    }

    /** Black fade from the top edge downwards (player bars, hero behind the top bar). */
    public static Drawable fadeTop(int alpha) {
        return fadeTop(Color.BLACK, alpha);
    }

    /** Fade of {@code color} from the top edge (opaque) downwards. */
    public static Drawable fadeTop(int color, int alpha) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(color, alpha), withAlpha(color, alpha * 78 / 100),
                        withAlpha(color, alpha * 48 / 100), withAlpha(color, alpha * 22 / 100),
                        withAlpha(color, alpha * 6 / 100), withAlpha(color, 0)});
    }

    private static int withAlpha(int alpha) {
        return Color.argb(alpha, 0, 0, 0);
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
}
