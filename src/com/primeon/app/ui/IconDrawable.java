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
                canvas.drawRoundRect(2f, 5f, 22f, 17f, 2f, 2f, stroke);
                canvas.drawLine(8f, 21f, 16f, 21f, stroke);
                canvas.drawLine(9f, 2f, 12f, 5f, stroke);
                canvas.drawLine(15f, 2f, 12f, 5f, stroke);
                break;
            case MOVIE:
                canvas.drawRoundRect(3f, 4f, 21f, 20f, 2f, 2f, stroke);
                canvas.drawLine(3f, 8f, 21f, 8f, stroke);
                canvas.drawLine(3f, 16f, 21f, 16f, stroke);
                canvas.drawLine(7f, 4f, 7f, 20f, stroke);
                canvas.drawLine(17f, 4f, 17f, 20f, stroke);
                break;
            case SERIES:
                canvas.drawRoundRect(2f, 4f, 22f, 15f, 2f, 2f, stroke);
                canvas.drawLine(5f, 19f, 19f, 19f, stroke);
                canvas.drawLine(8f, 22f, 16f, 22f, stroke);
                break;
            case SEARCH:
                canvas.drawCircle(10.5f, 10.5f, 6.5f, stroke);
                canvas.drawLine(15.5f, 15.5f, 21f, 21f, stroke);
                break;
            case PROFILE:
                canvas.drawCircle(12f, 8f, 4.2f, stroke);
                Path shoulders = new Path();
                shoulders.moveTo(4f, 21f);
                shoulders.cubicTo(4f, 15f, 20f, 15f, 20f, 21f);
                canvas.drawPath(shoulders, stroke);
                break;
            case UPDATE:
                canvas.drawLine(12f, 3f, 12f, 15f, stroke);
                canvas.drawLine(7f, 10f, 12f, 15f, stroke);
                canvas.drawLine(17f, 10f, 12f, 15f, stroke);
                canvas.drawLine(4f, 20f, 20f, 20f, stroke);
                break;
            case BACK:
                canvas.drawLine(20f, 12f, 5f, 12f, stroke);
                canvas.drawLine(11f, 6f, 5f, 12f, stroke);
                canvas.drawLine(11f, 18f, 5f, 12f, stroke);
                break;
            case CLOSE:
                canvas.drawLine(5f, 5f, 19f, 19f, stroke);
                canvas.drawLine(19f, 5f, 5f, 19f, stroke);
                break;
            case FOLDER:
                Path folder = new Path();
                folder.moveTo(2f, 6f);
                folder.lineTo(9f, 6f);
                folder.lineTo(11f, 8.5f);
                folder.lineTo(22f, 8.5f);
                folder.lineTo(22f, 19f);
                folder.lineTo(2f, 19f);
                folder.close();
                canvas.drawPath(folder, stroke);
                break;
            case PLAY:
            default:
                Path play = new Path();
                play.moveTo(7f, 4f);
                play.lineTo(7f, 20f);
                play.lineTo(20f, 12f);
                play.close();
                canvas.drawPath(play, fill);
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
