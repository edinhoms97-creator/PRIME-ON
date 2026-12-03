package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.primeon.app.model.Category;

import java.util.ArrayList;
import java.util.List;

/**
 * Category rows of the left panel, as in the reference screens: optional yellow key,
 * name on the left, item count on the right, thin divider between rows and a solid blue
 * background for the selected row.
 */
public class CategoryAdapter extends BaseAdapter {

    public interface OnSelect {
        void onSelect(int index);
    }

    public static final int ROW_HEIGHT = 33;
    private static final float ROW_LEFT = 25.6f;
    private static final float ROW_RIGHT = 7.2f;
    private static final float TEXT_LEFT = 32.8f;
    private static final float TEXT_LEFT_KEY = 48f;
    private static final float COUNT_RIGHT = 24f;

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
        View box;
        View divider;
        ImageView key;
        TextView name;
        TextView count;
        View border;
    }

    private static FrameLayout.LayoutParams params(int width, int height, int gravity) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(width, height);
        p.gravity = gravity;
        return p;
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        Holder h;
        if (convertView == null) {
            h = new Holder();
            h.root = new FrameLayout(context);
            h.root.setLayoutParams(new AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(ROW_HEIGHT)));

            h.box = new View(context);
            FrameLayout.LayoutParams boxParams = params(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.TOP | Gravity.START);
            boxParams.leftMargin = Ui.px(ROW_LEFT);
            boxParams.rightMargin = Ui.px(ROW_RIGHT);
            h.root.addView(h.box, boxParams);

            h.divider = new View(context);
            h.divider.setBackgroundColor(Ui.DIVIDER);
            FrameLayout.LayoutParams dividerParams = params(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.max(1, Ui.px(0.3f)), Gravity.TOP | Gravity.START);
            dividerParams.leftMargin = Ui.px(ROW_LEFT);
            dividerParams.rightMargin = Ui.px(ROW_RIGHT);
            h.root.addView(h.divider, dividerParams);

            h.key = new ImageView(context);
            h.key.setImageDrawable(new IconDrawable(IconDrawable.KEY, Ui.KEY, Ui.px(2.2f)));
            h.key.setScaleType(ImageView.ScaleType.FIT_CENTER);
            h.root.addView(h.key, params(Ui.px(11), Ui.px(11), Gravity.CENTER_VERTICAL | Gravity.START));

            h.name = Ui.label(context, "", 11.2f, Ui.TEXT, false);
            h.name.setGravity(Gravity.CENTER_VERTICAL);
            Ui.ellipsize(h.name, 1);
            h.root.addView(h.name, params(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER_VERTICAL | Gravity.START));

            h.count = Ui.label(context, "", 11f, Ui.TEXT_DIM, false);
            h.count.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
            h.root.addView(h.count, params(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER_VERTICAL | Gravity.END));

            h.border = new View(context);
            h.border.setBackground(Ui.shape(0x00000000, 0, Color.WHITE, 1.5f));
            h.border.setVisibility(View.GONE);
            FrameLayout.LayoutParams borderParams = params(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.TOP | Gravity.START);
            borderParams.leftMargin = Ui.px(ROW_LEFT);
            borderParams.rightMargin = Ui.px(ROW_RIGHT);
            h.root.addView(h.border, borderParams);

            Ui.focusable(h.root, h.border);
            convertView = h.root;
            convertView.setTag(h);
        } else {
            h = (Holder) convertView.getTag();
        }

        Category c = items.get(position);
        boolean isSelected = position == selected;
        h.name.setText(c.name);
        h.count.setText(String.valueOf(c.count));
        h.count.setTextColor(isSelected ? Ui.TEXT : Ui.TEXT_DIM);
        h.box.setBackgroundColor(isSelected ? Ui.ACCENT : 0x00000000);
        h.divider.setVisibility(position > 0 && !isSelected ? View.VISIBLE : View.GONE);
        h.border.setVisibility(View.GONE);

        h.key.setVisibility(c.locked ? View.VISIBLE : View.GONE);
        FrameLayout.LayoutParams nameParams = (FrameLayout.LayoutParams) h.name.getLayoutParams();
        nameParams.leftMargin = Ui.px(c.locked ? TEXT_LEFT_KEY : TEXT_LEFT);
        nameParams.rightMargin = Ui.px(COUNT_RIGHT + 14);
        h.name.setLayoutParams(nameParams);
        FrameLayout.LayoutParams keyParams = (FrameLayout.LayoutParams) h.key.getLayoutParams();
        keyParams.leftMargin = Ui.px(TEXT_LEFT);
        h.key.setLayoutParams(keyParams);
        FrameLayout.LayoutParams countParams = (FrameLayout.LayoutParams) h.count.getLayoutParams();
        countParams.rightMargin = Ui.px(COUNT_RIGHT);
        h.count.setLayoutParams(countParams);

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
