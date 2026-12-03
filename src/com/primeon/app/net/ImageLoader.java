package com.primeon.app.net;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import com.primeon.app.App;
import com.primeon.app.model.Settings;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Minimal asynchronous image loader (memory cache + thread pool). */
public final class ImageLoader {

    private static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 12000;

    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(
            (int) Math.max(4L * 1024L, Runtime.getRuntime().maxMemory() / 1024L / 8L)) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount() / 1024;
        }
    };

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Saturation 0: used when the "gray artwork" option is on. */
    private static final ColorMatrixColorFilter GRAY = grayFilter();

    private static ColorMatrixColorFilter grayFilter() {
        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(0f);
        return new ColorMatrixColorFilter(matrix);
    }

    private static void applyArtStyle(ImageView view) {
        view.setColorFilter(Settings.grayArt(view.getContext()) ? GRAY : null);
    }

    private ImageLoader() {
    }

    /** Loads {@code url} into {@code view}. Safe to call from adapters (views are recycled). */
    public static void load(final ImageView view, final String url) {
        if (view == null) {
            return;
        }
        applyArtStyle(view);
        if (url == null || url.length() == 0) {
            view.setTag(null);
            view.setImageDrawable(null);
            return;
        }
        view.setTag(url);
        Bitmap cached = CACHE.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageDrawable(null);
        int target = 0;
        if (view.getLayoutParams() != null) {
            target = Math.max(view.getLayoutParams().width, view.getLayoutParams().height);
        }
        final int targetPx = target;
        POOL.execute(new Runnable() {
            public void run() {
                final Bitmap bitmap = download(url, targetPx);
                if (bitmap == null) {
                    return;
                }
                CACHE.put(url, bitmap);
                MAIN.post(new Runnable() {
                    public void run() {
                        if (url.equals(view.getTag())) {
                            view.setImageBitmap(bitmap);
                        }
                    }
                });
            }
        });
    }

    /**
     * Loads a hero backdrop. Landscape covers are shown sharp; portrait posters are blurred
     * so they can fill the 16:9 hero area without looking stretched.
     */
    public static void loadBackdrop(final ImageView view, final String url) {
        if (view == null) {
            return;
        }
        applyArtStyle(view);
        if (url == null || url.length() == 0) {
            view.setTag(null);
            view.setImageDrawable(null);
            return;
        }
        String key = url + "#bg";
        view.setTag(key);
        Bitmap cached = CACHE.get(key);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageDrawable(null);
        POOL.execute(new Runnable() {
            public void run() {
                final Bitmap source = download(url, 640);
                if (source == null) {
                    return;
                }
                final Bitmap bitmap = source.getHeight() > source.getWidth() * 1.1f
                        ? blur(source) : source;
                CACHE.put(key, bitmap);
                MAIN.post(new Runnable() {
                    public void run() {
                        if (key.equals(view.getTag())) {
                            view.setImageBitmap(bitmap);
                        }
                    }
                });
            }
        });
    }

    /** Cheap blur: strong down-scale, three box passes, then up-scale to a 16:9 canvas. */
    private static Bitmap blur(Bitmap source) {
        int w = Math.max(8, source.getWidth() / 16);
        int h = Math.max(8, source.getHeight() / 16);
        Bitmap small = Bitmap.createScaledBitmap(source, w, h, true);
        for (int pass = 0; pass < 3; pass++) {
            small = boxBlur(small);
        }
        int outW = 640;
        int outH = 360;
        Bitmap out = Bitmap.createBitmap(outW, outH, Bitmap.Config.RGB_565);
        Canvas canvas = new Canvas(out);
        canvas.drawColor(Color.BLACK);
        float scale = Math.max(outW / (float) small.getWidth(), outH / (float) small.getHeight());
        float dw = small.getWidth() * scale;
        float dh = small.getHeight() * scale;
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(small, null, new RectF((outW - dw) / 2f, (outH - dh) / 2f,
                (outW + dw) / 2f, (outH + dh) / 2f), paint);
        return out;
    }

    private static Bitmap boxBlur(Bitmap src) {
        int w = src.getWidth();
        int h = src.getHeight();
        int[] in = new int[w * h];
        int[] out = new int[w * h];
        src.getPixels(in, 0, w, 0, 0, w, h);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int r = 0;
                int g = 0;
                int b = 0;
                int n = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    int yy = y + dy;
                    if (yy < 0 || yy >= h) {
                        continue;
                    }
                    for (int dx = -1; dx <= 1; dx++) {
                        int xx = x + dx;
                        if (xx < 0 || xx >= w) {
                            continue;
                        }
                        int c = in[yy * w + xx];
                        r += (c >> 16) & 0xFF;
                        g += (c >> 8) & 0xFF;
                        b += c & 0xFF;
                        n++;
                    }
                }
                out[y * w + x] = 0xFF000000 | ((r / n) << 16) | ((g / n) << 8) | (b / n);
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888);
    }

    private static Bitmap download(String url, int targetPx) {
        HttpURLConnection connection = null;
        InputStream in = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", App.USER_AGENT);
            in = connection.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0 && out.size() < MAX_BYTES) {
                out.write(buffer, 0, n);
            }
            byte[] data = out.toByteArray();
            if (data.length == 0) {
                return null;
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            int requested = targetPx > 0 ? targetPx : 256;
            int sample = 1;
            while (bounds.outWidth / sample > requested * 2 && bounds.outHeight / sample > requested * 2) {
                sample *= 2;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            return BitmapFactory.decodeByteArray(data, 0, data.length, options);
        } catch (Exception e) {
            return null;
        } catch (OutOfMemoryError e) {
            return null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignored) {
                    // nothing to do
                }
            }
            if (connection != null) {
                connection.disconnect();
            }
        }
    }
}
