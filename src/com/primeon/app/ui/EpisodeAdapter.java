package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.primeon.app.model.Episode;

import java.util.ArrayList;
import java.util.List;

/** Episode list of a season: number, title and duration. */
public class EpisodeAdapter extends BaseAdapter {

    public interface OnClick {
        void onClick(Episode episode);
    }

    private static final int ROW_HEIGHT = 44;

    private final Context context;
    private final List<Episode> items = new ArrayList<Episode>();
    private final OnClick listener;

    public EpisodeAdapter(Context context, OnClick listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<Episode> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    public int getCount() {
        return items.size();
    }

    public Object getItem(int position) {
        return items.get(position);
    }

    public long getItemId(int position) {
        return position;
    }

    private static final class Holder {
        FrameLayout root;
        LinearLayout content;
        TextView number;
        TextView title;
        TextView duration;
        View border;
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        Holder h;
        if (convertView == null) {
            h = new Holder();
            h.root = new FrameLayout(context);
            h.root.setBackground(Ui.shape(Ui.CARD, 4, 0, 0));
            h.content = Ui.row(context);
            h.number = Ui.label(context, "", 12, Ui.TEXT_FAINT, true);
            h.number.setLayoutParams(Ui.lp(Ui.px(34), ViewGroup.LayoutParams.WRAP_CONTENT));
            h.title = Ui.label(context, "", 13, Ui.TEXT, false);
            Ui.ellipsize(h.title, 1);
            h.title.setLayoutParams(Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            h.duration = Ui.label(context, "", 11, Ui.TEXT_DIM, false);
            h.content.addView(h.number);
            h.content.addView(h.title);
            h.content.addView(h.duration);
            h.content.setPadding(Ui.px(10), 0, Ui.px(10), 0);
            h.root.addView(h.content, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            h.border = new View(context);
            h.border.setBackground(Ui.shape(0x00000000, 4, Color.WHITE, 2));
            h.border.setVisibility(View.GONE);
            h.root.addView(h.border, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            h.root.setLayoutParams(new AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(ROW_HEIGHT)));
            Ui.focusable(h.root, h.border);
            convertView = h.root;
            convertView.setTag(h);
        } else {
            h = (Holder) convertView.getTag();
        }

        final Episode e = items.get(position);
        h.number.setText(e.number > 0 ? String.valueOf(e.number) : "");
        h.title.setText(e.title);
        h.duration.setText(e.duration);
        h.border.setVisibility(View.GONE);
        h.root.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (listener != null) {
                    listener.onClick(e);
                }
            }
        });
        return convertView;
    }
}
