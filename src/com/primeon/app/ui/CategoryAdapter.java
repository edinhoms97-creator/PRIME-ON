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

import com.primeon.app.model.Category;

import java.util.ArrayList;
import java.util.List;

/** Sidebar list: category name on the left, item count on the right (like the reference). */
public class CategoryAdapter extends BaseAdapter {

    public interface OnSelect {
        void onSelect(int index);
    }

    private static final int ROW_HEIGHT = 30;

    private final Context context;
    private final List<Category> items = new ArrayList<Category>();
    private final OnSelect listener;
    private int selected = 0;

    public CategoryAdapter(Context context, OnSelect listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<Category> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        if (selected >= items.size()) {
            selected = 0;
        }
        notifyDataSetChanged();
    }

    public void setSelected(int index) {
        selected = index;
        notifyDataSetChanged();
    }

    public int getSelected() {
        return selected;
    }

    public Category category(int index) {
        if (index < 0 || index >= items.size()) {
            return null;
        }
        return items.get(index);
    }

    public int count() {
        return getCount();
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
        TextView name;
        TextView count;
        View border;
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        Holder h;
        if (convertView == null) {
            h = new Holder();
            h.root = new FrameLayout(context);
            h.content = Ui.row(context);
            h.name = Ui.label(context, "", 13, Ui.TEXT, false);
            Ui.ellipsize(h.name, 1);
            h.name.setLayoutParams(Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            h.count = Ui.label(context, "", 12, Ui.TEXT_DIM, false);
            h.content.addView(h.name);
            h.content.addView(h.count);
            h.content.setPadding(Ui.px(12), 0, Ui.px(12), 0);
            h.root.addView(h.content, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            h.border = new View(context);
            h.border.setBackground(Ui.shape(0x00000000, 0, Color.WHITE, 2));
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

        Category c = items.get(position);
        h.name.setText(c.name);
        h.count.setText(String.valueOf(c.count));
        h.content.setBackgroundColor(position == selected ? Ui.ACCENT : 0x00000000);
        h.border.setVisibility(View.GONE);

        final int index = position;
        h.root.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (listener != null) {
                    listener.onSelect(index);
                }
            }
        });
        return convertView;
    }
}
