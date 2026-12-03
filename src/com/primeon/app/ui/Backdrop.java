package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;

import java.util.Random;

/**
 * Procedural dark "smoke" backdrop used behind the channel / catalogue / settings grids
 * (the reference screens show a dark smoky image with faint lightning). Everything is
 * generated once at runtime in neutral grays, so the app ships no image asset for it.
 */
public final class Backdrop {

    private static final int WIDTH = 640;
    private static final int HEIGHT = 360;

    private static Bitmap cached;

    private Backdrop() {
    }

    public static Bitmap smoke() {
        if (cached != null) {
            return cached;
        }
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(0xFF060606);

        Random random = new Random(0x51ED270BL);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        // soft clouds
        for (int i = 0; i < 54; i++) {
            float cx = random.nextFloat() * WIDTH;
            float cy = random.nextFloat() * HEIGHT;
            float radius = (0.10f + random.nextFloat() * 0.30f) * HEIGHT;
            int grey = 24 + random.nextInt(46);
            int alpha = 22 + random.nextInt(40);
            paint.setShader(new RadialGradient(cx, cy, radius,
                    new int[]{
                            Color.argb(alpha, grey, grey, grey),
                            Color.argb(alpha / 2, grey / 2, grey / 2, grey / 2),
                            0x00000000
                    },
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, radius, paint);
        }

        // faint lightning streaks
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f);
        for (int i = 0; i < 7; i++) {
            float x = random.nextFloat() * WIDTH;
            float y = random.nextFloat() * HEIGHT * 0.8f;
            Path path = new Path();
            path.moveTo(x, y);
            int segments = 5 + random.nextInt(6);
            for (int s = 0; s < segments; s++) {
                x += (random.nextFloat() - 0.5f) * 46f;
                y += 8f + random.nextFloat() * 22f;
                path.lineTo(x, y);
                if (random.nextFloat() < 0.3f) {
                    path.moveTo(x, y);
                    x += (random.nextFloat() - 0.5f) * 30f;
                    y += 4f + random.nextFloat() * 10f;
                    path.lineTo(x, y);
                }
            }
            paint.setColor(Color.argb(22 + random.nextInt(30), 176, 176, 176));
            canvas.drawPath(path, paint);
        }

        // vignette
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(WIDTH * 0.55f, HEIGHT * 0.42f,
                Math.max(WIDTH, HEIGHT) * 0.78f,
                new int[]{0x00000000, 0x00000000, 0xC0000000},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, WIDTH, HEIGHT, paint);

        cached = bitmap;
        return bitmap;
    }

    /** ImageView filled with the smoke backdrop (scales with the 16:9 box). */
    public static ImageView view(Context context) {
        ImageView image = new ImageView(context);
        image.setScaleType(ImageView.ScaleType.FIT_XY);
        image.setImageBitmap(smoke());
        return image;
    }

    public static Drawable drawable(Context context) {
        return new BitmapDrawable(context.getResources(), smoke());
    }

    /** Black fade from the left edge (opaque) to {@code width} design units (transparent). */
    public static Drawable fadeLeft(int width, int alpha) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{withAlpha(alpha), withAlpha(alpha / 2), 0x00000000});
        d.setSize(Ui.px(width), 1);
        return d;
    }

    /** Black fade towards the bottom edge. */
    public static Drawable fadeBottom(int alpha) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, withAlpha(alpha / 3), withAlpha(alpha)});
    }

    /** Black fade from the top edge (for the player bars). */
    public static Drawable fadeTop(int alpha) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(alpha), withAlpha(alpha / 3), 0x00000000});
    }

    private static int withAlpha(int alpha) {
        return Color.argb(alpha, 0, 0, 0);
    }
}
