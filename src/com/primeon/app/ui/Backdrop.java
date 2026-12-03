package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;

/**
 * Procedural backgrounds. Everything is generated once at runtime in neutral grays, so the
 * app ships no image asset for them.
 * <ul>
 * <li>{@link #matte(Context)}: opaque matte graphite with a subtle, diffuse light (Filmes,
 * Séries, Watch List, Novos &amp; Recentes).</li>
 * <li>{@link #dark(Context)}: near-black with a soft light coming from the top (TV).</li>
 * </ul>
 */
public final class Backdrop {

    public static final int KIND_MATTE = 0;
    public static final int KIND_DARK = 1;

    private static final int WIDTH = 640;
    private static final int HEIGHT = 360;

    private static Bitmap matte;
    private static Bitmap dark;

    private Backdrop() {
    }

    private static void radial(Canvas canvas, Paint paint, float cx, float cy, float radius,
                               int[] colors, float[] stops) {
        paint.setShader(new RadialGradient(cx, cy, radius, colors, stops, Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, WIDTH, HEIGHT, paint);
    }

    /** Opaque graphite with a soft ambient light: the posters stay the brightest thing. */
    public static Bitmap matte() {
        if (matte != null) {
            return matte;
        }
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.RGB_565);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Ui.BG_GRAPHITE);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        // key light: wide and low, a little above the centre of the grid
        radial(canvas, paint, WIDTH * 0.62f, HEIGHT * 0.26f, WIDTH * 0.80f,
                new int[]{0x1EFFFFFF, 0x0EFFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.45f, 1f});
        // fill light from the bottom-left corner
        radial(canvas, paint, WIDTH * 0.06f, HEIGHT * 1.02f, WIDTH * 0.55f,
                new int[]{0x14FFFFFF, 0x00FFFFFF},
                new float[]{0f, 1f});
        // faint diagonal haze
        paint.setShader(new android.graphics.LinearGradient(0f, 0f, WIDTH, HEIGHT,
                new int[]{0x10FFFFFF, 0x00FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, WIDTH, HEIGHT, paint);
        // vignette
        radial(canvas, paint, WIDTH * 0.5f, HEIGHT * 0.5f, WIDTH * 0.78f,
                new int[]{0x00000000, 0x00000000, 0x66000000},
                new float[]{0f, 0.55f, 1f});

        matte = bitmap;
        return bitmap;
    }

    /** Near-black with a soft light falling from the top of the screen (TV). */
    public static Bitmap dark() {
        if (dark != null) {
            return dark;
        }
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.RGB_565);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Ui.BG);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        paint.setShader(new android.graphics.LinearGradient(0f, 0f, 0f, HEIGHT,
                new int[]{0x22FFFFFF, 0x0CFFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, WIDTH, HEIGHT, paint);
        radial(canvas, paint, WIDTH * 0.28f, -HEIGHT * 0.05f, WIDTH * 0.72f,
                new int[]{0x1AFFFFFF, 0x00FFFFFF},
                new float[]{0f, 1f});
        radial(canvas, paint, WIDTH * 0.5f, HEIGHT * 0.5f, WIDTH * 0.80f,
                new int[]{0x00000000, 0x00000000, 0x80000000},
                new float[]{0f, 0.5f, 1f});

        dark = bitmap;
        return bitmap;
    }

    /** ImageView filled with one of the backgrounds (scales with the 16:9 box). */
    public static ImageView view(Context context, int kind) {
        ImageView image = new ImageView(context);
        image.setScaleType(ImageView.ScaleType.FIT_XY);
        image.setImageBitmap(kind == KIND_DARK ? dark() : matte());
        return image;
    }

    public static Drawable drawable(Context context, int kind) {
        return new BitmapDrawable(context.getResources(), kind == KIND_DARK ? dark() : matte());
    }

    /** Fade from the left edge (opaque) to {@code width} design units (transparent). */
    public static Drawable fadeLeft(int width, int alpha) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{withAlpha(alpha), withAlpha(alpha / 2), 0x00000000});
        d.setSize(Ui.px(width), 1);
        return d;
    }

    /** Fade of {@code color} from the left edge (opaque) to {@code width} units (clear). */
    public static Drawable fadeLeft(int width, int color, int alpha) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{withAlpha(color, alpha), withAlpha(color, alpha * 86 / 100),
                        withAlpha(color, alpha * 45 / 100), withAlpha(color, 0)});
        d.setSize(Ui.px(width), 1);
        return d;
    }

    /** Black fade towards the bottom edge. */
    public static Drawable fadeBottom(int alpha) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, withAlpha(alpha / 3), withAlpha(alpha)});
    }

    /** Fade of {@code color} towards the bottom edge (the hero melts into the page). */
    public static Drawable fadeBottom(int color, int alpha) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(color, 0), withAlpha(color, alpha / 3), withAlpha(color, alpha)});
    }

    /** Fade from the top edge (for the player bars). */
    public static Drawable fadeTop(int alpha) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(alpha), withAlpha(alpha / 3), 0x00000000});
    }

    /** Fade of {@code color} from the top edge (opaque) downwards. */
    public static Drawable fadeTop(int color, int alpha) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(color, alpha), withAlpha(color, alpha * 60 / 100),
                        withAlpha(color, 0)});
    }

    private static int withAlpha(int alpha) {
        return Color.argb(alpha, 0, 0, 0);
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
}
