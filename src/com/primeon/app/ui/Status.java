package com.primeon.app.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Loading, error and empty placeholders shown on top of a page body. */
public final class Status {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private Status() {
    }

    public static View loading(Context context) {
        LinearLayout box = Ui.column(context);
        box.setGravity(Gravity.CENTER);
        box.addView(Ui.spinner(context), Ui.lp(Ui.px(30), Ui.px(30)));
        TextView text = Ui.label(context, "Carregando…", 10, Ui.TEXT_DIM, false);
        text.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = Ui.lp(WRAP, WRAP);
        tp.topMargin = Ui.px(8);
        box.addView(text, tp);
        return box;
    }

    public static View error(Context context, String message, View.OnClickListener retry) {
        LinearLayout box = Ui.column(context);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.px(24), 0, Ui.px(24), 0);

        TextView text = Ui.label(context, message, 11, Ui.TEXT, false);
        text.setGravity(Gravity.CENTER);
        text.setLineSpacing(0f, 1.1f);
        Ui.ellipsize(text, 4);
        box.addView(text, Ui.lp(MATCH, WRAP));

        FrameLayout button = Ui.button(context, "TENTAR NOVAMENTE", true, retry);
        LinearLayout.LayoutParams bp = Ui.lp(WRAP, Ui.px(26));
        bp.topMargin = Ui.px(12);
        bp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(button, bp);
        return box;
    }

    public static View message(Context context, String message) {
        LinearLayout box = Ui.column(context);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.px(24), 0, Ui.px(24), 0);
        TextView text = Ui.label(context, message, 11, Ui.TEXT_DIM, false);
        text.setGravity(Gravity.CENTER);
        Ui.ellipsize(text, 4);
        box.addView(text, Ui.lp(MATCH, WRAP));
        return box;
    }
}
