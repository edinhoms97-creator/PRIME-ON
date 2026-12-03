package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * Forces its children into a centered 16:9 box. On 16:9 screens (TVs) it fills the window;
 * on wider or taller screens it letterboxes with black bars, so the app is always 16:9.
 */
public class AspectLayout extends FrameLayout {

    private static final float RATIO = 16f / 9f;

    public AspectLayout(Context context) {
        super(context);
        setBackgroundColor(Color.BLACK);
        setWillNotDraw(false);
    }

    private int[] box(int width, int height) {
        int boxW;
        int boxH;
        if (width * 9 > height * 16) {
            boxH = height;
            boxW = Math.round(height * RATIO);
        } else {
            boxW = width;
            boxH = Math.round(width / RATIO);
        }
        if (boxW > width) {
            boxW = width;
        }
        if (boxH > height) {
            boxH = height;
        }
        return new int[]{boxW, boxH};
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        int[] size = box(width, height);
        int childWidth = MeasureSpec.makeMeasureSpec(size[0], MeasureSpec.EXACTLY);
        int childHeight = MeasureSpec.makeMeasureSpec(size[1], MeasureSpec.EXACTLY);
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() != View.GONE) {
                child.measure(childWidth, childHeight);
            }
        }
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int width = right - left;
        int height = bottom - top;
        int[] size = box(width, height);
        int childLeft = (width - size[0]) / 2;
        int childTop = (height - size[1]) / 2;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() != View.GONE) {
                child.layout(childLeft, childTop, childLeft + size[0], childTop + size[1]);
            }
        }
    }

    /** Convenience for activities: {@code setContentView(AspectLayout.wrap(this, content)).} */
    public static AspectLayout wrap(Context context, View content) {
        AspectLayout layout = new AspectLayout(context);
        layout.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return layout;
    }
}
