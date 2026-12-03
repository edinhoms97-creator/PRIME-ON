package com.primeon.app.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Loading and error placeholders shown on top of a page body. */
public final class Status {

    private Status() {
    }

    public static View loading(Context context) {
        LinearLayout box = Ui.column(context);
        box.setGravity(Gravity.CENTER);
        ProgressBar bar = new ProgressBar(context);
        box.addView(bar, Ui.lp(Ui.px(36), Ui.px(36)));
        TextView text = Ui.label(context, "Carregando...", 13, Ui.TEXT_DIM, false);
        text.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Ui.px(8);
        box.addView(text, tp);
        return box;
    }

    public static View error(Context context, String message, View.OnClickListener retry) {
        LinearLayout box = Ui.column(context);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.px(24), 0, Ui.px(24), 0);

        TextView text = Ui.label(context, message, 13, Ui.TEXT, false);
        text.setGravity(Gravity.CENTER);
        Ui.ellipsize(text, 4);
        box.addView(text, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        if (retry != null) {
            TextView button = Ui.button(context, "TENTAR NOVAMENTE", Ui.ACCENT, retry);
            LinearLayout.LayoutParams bp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            bp.topMargin = Ui.px(12);
            box.addView(button, bp);
        }
        return box;
    }

    public static View message(Context context, String message) {
        LinearLayout box = Ui.column(context);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.px(24), 0, Ui.px(24), 0);
        TextView text = Ui.label(context, message, 13, Ui.TEXT_DIM, false);
        text.setGravity(Gravity.CENTER);
        Ui.ellipsize(text, 4);
        box.addView(text, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }
}
