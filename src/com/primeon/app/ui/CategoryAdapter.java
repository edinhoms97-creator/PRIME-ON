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
import android.widget.ListView;
import android.widget.TextView;

import com.primeon.app.model.Category;

import java.util.ArrayList;
import java.util.List;

/**
 * Category rows of the left panel, as in the reference screens: optional key icon, name on
 * the left, item count on the right, thin divider between rows. The selected row is a solid
 * white block with black text; the focused row gets a white ring.
 */
public class CategoryAdapter extends BaseAdapter {

    public interface OnSelect {
        void onSelect(int index);
    }

    public static final float ROW_HEIGHT = 22.5f;
    private static final float ROW_LEFT = 16.5f;
    private static final float ROW_RIGHT = CategoryPanel.WIDTH - CategoryPanel.CONTENT_RIGHT;
    private static final float TEXT_LEFT = 32f;
    private static final float TEXT_LEFT_KEY = 37f;
    private static final float COUNT_RIGHT = CategoryPanel.WIDTH - CategoryPanel.CONTENT_RIGHT + 5;
    private static final float COUNT_WIDTH = 26f;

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

    /** True when {@code list} has the same categories, in the same order, as the current ones. */
    public boolean sameItems(List<Category> list) {
        if (list.size() != items.size()) {
            return false;
        }
        for (int i = 0; i < list.size(); i++) {
            if (!list.get(i).id.equals(items.get(i).id)) {
                return false;
            }
        }
        return true;
    }

    /** Rebinds the rows that are on screen (counts and selection) without resetting the list. */
    public void rebindVisible(ListView list) {
        int first = list.getFirstVisiblePosition();
        for (int i = 0; i < list.getChildCount(); i++) {
            View child = list.getChildAt(i);
            int position = first + i;
            if (child != null && position >= 0 && position < items.size()) {
                bind(child, position);
            }
        }
    }

    /** Changes the highlighted row; the panel rebinds the rows that are on screen. */
    public void setSelected(int index) {
        selected = index;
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
        boolean selected;
        boolean locked;

        void apply(boolean focused) {
            box.setBackgroundColor(selected ? Ui.ACCENT : (focused ? 0xFF1E1E1E : 0x00000000));
            name.setTextColor(selected ? Ui.TEXT_INVERSE : Ui.TEXT);
            count.setTextColor(selected ? 0xFF3A3A3A : Ui.TEXT_DIM);
            key.setImageDrawable(new IconDrawable(IconDrawable.KEY,
                    selected ? Ui.TEXT_INVERSE : Ui.KEY, Ui.px(1.5f)));
            border.setVisibility(focused ? View.VISIBLE : View.GONE);
        }
    }

    private static FrameLayout.LayoutParams params(int width, int height, int gravity) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(width, height);
        p.gravity = gravity;
        return p;
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        final Holder h;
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
            boxParams.topMargin = Ui.px(1.5f);
            boxParams.bottomMargin = Ui.px(1.5f);
            h.root.addView(h.box, boxParams);

            h.divider = new View(context);
            h.divider.setBackgroundColor(Ui.DIVIDER);
            FrameLayout.LayoutParams dividerParams = params(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.max(1, Ui.px(0.3f)), Gravity.TOP | Gravity.START);
            dividerParams.leftMargin = Ui.px(ROW_LEFT);
            dividerParams.rightMargin = Ui.px(ROW_RIGHT);
            h.root.addView(h.divider, dividerParams);

            h.key = new ImageView(context);
            h.key.setScaleType(ImageView.ScaleType.FIT_CENTER);
            h.root.addView(h.key, params(Ui.px(9), Ui.px(9), Gravity.CENTER_VERTICAL | Gravity.START));

            h.name = Ui.label(context, "", 8.2f, Ui.TEXT, false);
            h.name.setGravity(Gravity.CENTER_VERTICAL);
            Ui.ellipsize(h.name, 1);
            h.root.addView(h.name, params(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER_VERTICAL | Gravity.START));

            h.count = Ui.label(context, "", 8f, Ui.TEXT_DIM, false);
            h.count.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
            h.root.addView(h.count, params(Ui.px(COUNT_WIDTH),
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER_VERTICAL | Gravity.START));

            h.border = new View(context);
            h.border.setBackground(Ui.shape(0x00000000, 1.5f, Color.WHITE, 1.2f));
            h.border.setVisibility(View.GONE);
            FrameLayout.LayoutParams borderParams = params(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.TOP | Gravity.START);
            borderParams.leftMargin = Ui.px(ROW_LEFT - 1.5f);
            borderParams.rightMargin = Ui.px(ROW_RIGHT - 1.5f);
            h.root.addView(h.border, borderParams);

            h.root.setFocusable(true);
            h.root.setFocusableInTouchMode(false);
            h.root.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                public void onFocusChange(View v, boolean hasFocus) {
                    h.apply(hasFocus);
                }
            });
            Ui.hover(h.root);
            convertView = h.root;
            convertView.setTag(h);
        } else {
            h = (Holder) convertView.getTag();
        }
        bind(convertView, position);
        return convertView;
    }

    /** Binds the category at {@code position} to an existing row (used by the panel too). */
    public void bind(View convertView, int position) {
        Holder h = (Holder) convertView.getTag();
        Category c = items.get(position);
        h.selected = position == selected;
        h.locked = c.locked;
        h.name.setText(c.name);
        h.count.setText(String.valueOf(c.count));
        h.divider.setVisibility(position > 0 && !h.selected ? View.VISIBLE : View.GONE);
        h.key.setVisibility(c.locked ? View.VISIBLE : View.GONE);

        FrameLayout.LayoutParams nameParams = (FrameLayout.LayoutParams) h.name.getLayoutParams();
        nameParams.leftMargin = Ui.px(c.locked ? TEXT_LEFT_KEY : TEXT_LEFT);
        nameParams.rightMargin = Ui.px(COUNT_RIGHT + COUNT_WIDTH + 2);
        h.name.setLayoutParams(nameParams);
        FrameLayout.LayoutParams keyParams = (FrameLayout.LayoutParams) h.key.getLayoutParams();
        keyParams.leftMargin = Ui.px(ROW_LEFT + 5);
        h.key.setLayoutParams(keyParams);
        FrameLayout.LayoutParams countParams = (FrameLayout.LayoutParams) h.count.getLayoutParams();
        countParams.leftMargin = Ui.px(CategoryPanel.CONTENT_RIGHT - 5 - COUNT_WIDTH);
        h.count.setLayoutParams(countParams);

        h.apply(h.root.isFocused());

        final int index = position;
        h.root.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (listener != null) {
                    listener.onSelect(index);
                }
            }
        });
    }
}
