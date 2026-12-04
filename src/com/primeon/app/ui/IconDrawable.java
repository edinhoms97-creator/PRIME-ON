package com.primeon.app.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Tiny vector icons drawn with paths so the app needs no drawable resources. */
public class IconDrawable extends Drawable {

    public static final int TV = 0;
    public static final int MOVIE = 1;
    public static final int SERIES = 2;
    public static final int SEARCH = 3;
    public static final int PROFILE = 4;
    public static final int UPDATE = 5;
    public static final int BACK = 6;
    public static final int CLOSE = 7;
    public static final int FOLDER = 8;
    public static final int PLAY = 9;
    public static final int HOME = 10;
    public static final int GEAR = 11;
    public static final int EXPAND = 12;
    public static final int PLUS = 13;
    public static final int SHUFFLE = 14;
    public static final int KEY = 15;
    public static final int MORE = 16;
    public static final int HEART = 17;
    public static final int HEART_FILLED = 18;
    public static final int PAUSE = 19;
    public static final int REWIND = 20;
    public static final int FORWARD = 21;
    public static final int PREV = 22;
    public static final int NEXT = 23;
    public static final int AUDIO = 24;
    public static final int SUBTITLE = 25;
    public static final int QUALITY = 26;
    public static final int ASPECT = 27;
    public static final int HISTORY = 28;
    public static final int CHECK = 29;
    public static final int LIST = 30;
    public static final int CHEVRON_RIGHT = 31;
    public static final int REFRESH = 32;
    public static final int BELL = 33;
    public static final int INFO = 34;
    public static final int STAR = 35;
    public static final int CLOCK = 36;
    public static final int FULLSCREEN = 37;
    public static final int BOOKMARK = 38;
    public static final int BOOKMARK_FILLED = 39;
    public static final int CHEVRON_LEFT = 40;
    public static final int CHEVRON_DOWN = 41;
    public static final int CHEVRON_UP = 42;
    public static final int GRID = 43;
    public static final int FILTER = 44;
    public static final int WEB = 45;

    private final int kind;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

    public IconDrawable(int kind, int color, float strokeWidthPx) {
        this.kind = kind;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(strokeWidthPx);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        stroke.setColor(color);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
    }

    private void line(Canvas c, float x0, float y0, float x1, float y1) {
        c.drawLine(x0, y0, x1, y1, stroke);
    }

    private void poly(Canvas c, Paint p, float... pts) {
        Path path = new Path();
        path.moveTo(pts[0], pts[1]);
        for (int i = 2; i + 1 < pts.length; i += 2) {
            path.lineTo(pts[i], pts[i + 1]);
        }
        path.close();
        c.drawPath(path, p);
    }

    private void open(Canvas c, float... pts) {
        Path path = new Path();
        path.moveTo(pts[0], pts[1]);
        for (int i = 2; i + 1 < pts.length; i += 2) {
            path.lineTo(pts[i], pts[i + 1]);
        }
        c.drawPath(path, stroke);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) {
            return;
        }
        float s = Math.min(b.width(), b.height()) / 24f;
        canvas.save();
        canvas.translate(b.left + (b.width() - 24f * s) / 2f, b.top + (b.height() - 24f * s) / 2f);
        canvas.scale(s, s);

        switch (kind) {
            case TV:
                canvas.drawRoundRect(2f, 6f, 22f, 19f, 2f, 2f, stroke);
                line(canvas, 8f, 2f, 12f, 6f);
                line(canvas, 16f, 2f, 12f, 6f);
                line(canvas, 8f, 22f, 16f, 22f);
                break;
            case MOVIE:
                canvas.drawRoundRect(3f, 4f, 21f, 16f, 1.6f, 1.6f, stroke);
                line(canvas, 12f, 16f, 12f, 20f);
                line(canvas, 8f, 20f, 16f, 20f);
                break;
            case SERIES:
                canvas.drawRoundRect(2f, 3f, 22f, 14f, 2f, 2f, stroke);
                line(canvas, 5f, 18f, 19f, 18f);
                line(canvas, 8f, 21.5f, 16f, 21.5f);
                break;
            case SEARCH:
                canvas.drawCircle(10.5f, 10.5f, 6.5f, stroke);
                line(canvas, 15.5f, 15.5f, 21f, 21f);
                break;
            case PROFILE:
                canvas.drawCircle(12f, 8f, 4.2f, stroke);
                Path shoulders = new Path();
                shoulders.moveTo(4f, 21f);
                shoulders.cubicTo(4f, 15f, 20f, 15f, 20f, 21f);
                canvas.drawPath(shoulders, stroke);
                break;
            case UPDATE:
                line(canvas, 12f, 3f, 12f, 15f);
                line(canvas, 7f, 10f, 12f, 15f);
                line(canvas, 17f, 10f, 12f, 15f);
                line(canvas, 4f, 20f, 20f, 20f);
                break;
            case BACK:
                line(canvas, 20f, 12f, 5f, 12f);
                line(canvas, 11f, 6f, 5f, 12f);
                line(canvas, 11f, 18f, 5f, 12f);
                break;
            case CLOSE:
                line(canvas, 5f, 5f, 19f, 19f);
                line(canvas, 19f, 5f, 5f, 19f);
                break;
            case FOLDER:
                poly(canvas, stroke, 2f, 6f, 9f, 6f, 11f, 8.5f, 22f, 8.5f, 22f, 19f, 2f, 19f);
                break;
            case HOME:
                open(canvas, 3f, 11.5f, 12f, 3.5f, 21f, 11.5f);
                open(canvas, 5.5f, 10f, 5.5f, 20.5f, 18.5f, 20.5f, 18.5f, 10f);
                open(canvas, 10f, 20.5f, 10f, 15f, 14f, 15f, 14f, 20.5f);
                break;
            case GEAR:
                canvas.drawCircle(12f, 12f, 3.2f, stroke);
                canvas.drawCircle(12f, 12f, 6.8f, stroke);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4d;
                    float cx = (float) Math.cos(a);
                    float sy = (float) Math.sin(a);
                    line(canvas, 12f + cx * 6.8f, 12f + sy * 6.8f, 12f + cx * 9.8f, 12f + sy * 9.8f);
                }
                break;
            case EXPAND:
                line(canvas, 4f, 20f, 10f, 14f);
                open(canvas, 4f, 15f, 4f, 20f, 9f, 20f);
                line(canvas, 20f, 4f, 14f, 10f);
                open(canvas, 15f, 4f, 20f, 4f, 20f, 9f);
                break;
            case PLUS:
                line(canvas, 12f, 5f, 12f, 19f);
                line(canvas, 5f, 12f, 19f, 12f);
                break;
            case SHUFFLE:
                open(canvas, 3f, 7f, 7f, 7f, 17f, 17f, 21f, 17f);
                open(canvas, 18f, 14f, 21f, 17f, 18f, 20f);
                open(canvas, 3f, 17f, 7f, 17f, 10f, 14f);
                open(canvas, 14f, 10f, 17f, 7f, 21f, 7f);
                open(canvas, 18f, 4f, 21f, 7f, 18f, 10f);
                break;
            case KEY:
                canvas.drawCircle(7.5f, 12f, 4f, stroke);
                line(canvas, 11.5f, 12f, 21.5f, 12f);
                line(canvas, 17f, 12f, 17f, 16f);
                line(canvas, 21f, 12f, 21f, 15f);
                break;
            case MORE:
                canvas.drawCircle(12f, 5f, 2.1f, fill);
                canvas.drawCircle(12f, 12f, 2.1f, fill);
                canvas.drawCircle(12f, 19f, 2.1f, fill);
                break;
            case HEART:
            case HEART_FILLED:
                Path heart = new Path();
                heart.moveTo(12f, 20.5f);
                heart.cubicTo(12f, 20.5f, 3f, 15f, 3f, 9f);
                heart.cubicTo(3f, 5.5f, 6f, 4f, 8.5f, 4f);
                heart.cubicTo(10.3f, 4f, 11.5f, 5f, 12f, 6.3f);
                heart.cubicTo(12.5f, 5f, 13.7f, 4f, 15.5f, 4f);
                heart.cubicTo(18f, 4f, 21f, 5.5f, 21f, 9f);
                heart.cubicTo(21f, 15f, 12f, 20.5f, 12f, 20.5f);
                heart.close();
                canvas.drawPath(heart, kind == HEART ? stroke : fill);
                break;
            case PAUSE:
                canvas.drawRect(6f, 5f, 10f, 19f, fill);
                canvas.drawRect(14f, 5f, 18f, 19f, fill);
                break;
            case REWIND:
                poly(canvas, fill, 11.5f, 5f, 11.5f, 19f, 2.5f, 12f);
                poly(canvas, fill, 21.5f, 5f, 21.5f, 19f, 12.5f, 12f);
                break;
            case FORWARD:
                poly(canvas, fill, 2.5f, 5f, 2.5f, 19f, 11.5f, 12f);
                poly(canvas, fill, 12.5f, 5f, 12.5f, 19f, 21.5f, 12f);
                break;
            case PREV:
                canvas.drawRect(4f, 5f, 7f, 19f, fill);
                poly(canvas, fill, 20f, 5f, 20f, 19f, 8.5f, 12f);
                break;
            case NEXT:
                poly(canvas, fill, 4f, 5f, 4f, 19f, 15.5f, 12f);
                canvas.drawRect(17f, 5f, 20f, 19f, fill);
                break;
            case AUDIO:
                poly(canvas, stroke, 3f, 9f, 7f, 9f, 12f, 5f, 12f, 19f, 7f, 15f, 3f, 15f);
                Path wave1 = new Path();
                wave1.moveTo(15f, 9f);
                wave1.quadTo(18f, 12f, 15f, 15f);
                canvas.drawPath(wave1, stroke);
                Path wave2 = new Path();
                wave2.moveTo(17.5f, 6.5f);
                wave2.quadTo(22.5f, 12f, 17.5f, 17.5f);
                canvas.drawPath(wave2, stroke);
                break;
            case SUBTITLE:
                canvas.drawRoundRect(2f, 5f, 22f, 19f, 2.5f, 2.5f, stroke);
                line(canvas, 6f, 11f, 11f, 11f);
                line(canvas, 14f, 11f, 18f, 11f);
                line(canvas, 6f, 15f, 18f, 15f);
                break;
            case QUALITY:
                line(canvas, 5f, 19f, 5f, 14f);
                line(canvas, 10f, 19f, 10f, 10f);
                line(canvas, 15f, 19f, 15f, 7f);
                line(canvas, 20f, 19f, 20f, 4f);
                break;
            case ASPECT:
                canvas.drawRoundRect(2.5f, 5.5f, 21.5f, 18.5f, 2f, 2f, stroke);
                open(canvas, 10f, 9f, 7f, 12f, 10f, 15f);
                open(canvas, 14f, 9f, 17f, 12f, 14f, 15f);
                break;
            case HISTORY:
                canvas.drawArc(new android.graphics.RectF(4f, 4f, 20f, 20f), -60f, -280f, false, stroke);
                open(canvas, 8f, 2.5f, 8f, 7.5f, 13f, 7.5f);
                line(canvas, 12f, 8f, 12f, 12f);
                line(canvas, 12f, 12f, 15f, 14f);
                break;
            case CHECK:
                open(canvas, 5f, 12.5f, 10f, 17.5f, 19f, 7f);
                break;
            case LIST:
                line(canvas, 4f, 7f, 20f, 7f);
                line(canvas, 4f, 12f, 20f, 12f);
                line(canvas, 4f, 17f, 20f, 17f);
                break;
            case CHEVRON_RIGHT:
                open(canvas, 9f, 5f, 16f, 12f, 9f, 19f);
                break;
            case REFRESH:
                canvas.drawArc(new android.graphics.RectF(4f, 4f, 20f, 20f), -50f, 290f, false, stroke);
                open(canvas, 13f, 2.5f, 17.5f, 5f, 13.5f, 9f);
                break;
            case BELL: {
                Path bell = new Path();
                bell.moveTo(5f, 17f);
                bell.lineTo(19f, 17f);
                bell.cubicTo(17.5f, 15f, 17f, 13f, 17f, 10f);
                bell.cubicTo(17f, 6.5f, 14.8f, 4.5f, 12f, 4.5f);
                bell.cubicTo(9.2f, 4.5f, 7f, 6.5f, 7f, 10f);
                bell.cubicTo(7f, 13f, 6.5f, 15f, 5f, 17f);
                bell.close();
                canvas.drawPath(bell, stroke);
                line(canvas, 10.5f, 20f, 13.5f, 20f);
                break;
            }
            case INFO:
                canvas.drawCircle(12f, 12f, 9f, stroke);
                line(canvas, 12f, 11f, 12f, 16.5f);
                canvas.drawCircle(12f, 7.8f, 1.1f, fill);
                break;
            case STAR:
                poly(canvas, fill, 12f, 2.5f, 14.9f, 8.6f, 21.5f, 9.4f, 16.5f, 13.9f, 17.9f, 20.6f,
                        12f, 17.2f, 6.1f, 20.6f, 7.5f, 13.9f, 2.5f, 9.4f, 9.1f, 8.6f);
                break;
            case CLOCK:
                canvas.drawCircle(12f, 12f, 9f, stroke);
                line(canvas, 12f, 7f, 12f, 12f);
                line(canvas, 12f, 12f, 15.5f, 14f);
                break;
            case FULLSCREEN:
                open(canvas, 4f, 9f, 4f, 4f, 9f, 4f);
                open(canvas, 15f, 4f, 20f, 4f, 20f, 9f);
                open(canvas, 20f, 15f, 20f, 20f, 15f, 20f);
                open(canvas, 9f, 20f, 4f, 20f, 4f, 15f);
                break;
            case BOOKMARK:
            case BOOKMARK_FILLED:
                poly(canvas, kind == BOOKMARK ? stroke : fill,
                        6f, 3.5f, 18f, 3.5f, 18f, 20.5f, 12f, 16f, 6f, 20.5f);
                break;
            case CHEVRON_LEFT:
                open(canvas, 15f, 5f, 8f, 12f, 15f, 19f);
                break;
            case CHEVRON_DOWN:
                open(canvas, 5f, 9f, 12f, 16f, 19f, 9f);
                break;
            case CHEVRON_UP:
                open(canvas, 5f, 15f, 12f, 8f, 19f, 15f);
                break;
            case GRID:
                canvas.drawRoundRect(3.5f, 3.5f, 10.5f, 10.5f, 1.2f, 1.2f, stroke);
                canvas.drawRoundRect(13.5f, 3.5f, 20.5f, 10.5f, 1.2f, 1.2f, stroke);
                canvas.drawRoundRect(3.5f, 13.5f, 10.5f, 20.5f, 1.2f, 1.2f, stroke);
                canvas.drawRoundRect(13.5f, 13.5f, 20.5f, 20.5f, 1.2f, 1.2f, stroke);
                break;
            case FILTER:
                line(canvas, 4f, 7f, 20f, 7f);
                line(canvas, 7f, 12f, 17f, 12f);
                line(canvas, 10f, 17f, 14f, 17f);
                break;
            case WEB:
                canvas.drawCircle(12f, 12f, 9f, stroke);
                canvas.drawOval(7.5f, 3f, 16.5f, 21f, stroke);
                line(canvas, 3f, 12f, 21f, 12f);
                break;
            case PLAY:
            default:
                poly(canvas, fill, 7f, 4f, 7f, 20f, 20f, 12f);
                break;
        }
        canvas.restore();
    }

    @Override
    public void setAlpha(int alpha) {
        stroke.setAlpha(alpha);
        fill.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        stroke.setColorFilter(colorFilter);
        fill.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    public static IconDrawable of(int kind, float sizePx) {
        return new IconDrawable(kind, Color.WHITE, Math.max(1.5f, sizePx / 12f));
    }
}
