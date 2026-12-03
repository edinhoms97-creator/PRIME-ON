package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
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
 * Category rows of the left panel. Three layouts, one per reference screen:
 * <ul>
 * <li>{@link #STYLE_TV}: every row is a rounded translucent box; the selected one is white
 * with black text and the count is a plain number;</li>
 * <li>{@link #STYLE_MOVIES}: rows inside the graphite panel; the selected one is a white
 * pill and the counts are in parentheses;</li>
 * <li>{@link #STYLE_SERIES}: taller rows with a thin divider, white pill for the selected
 * one and counts in parentheses.</li>
 * </ul>
 * The focused row gets a white ring (and a soft gray fill when it is not the selected one).
 */
public class CategoryAdapter extends BaseAdapter {

    public interface OnSelect {
        void onSelect(int index);
    }

    public static final int STYLE_TV = 0;
    public static final int STYLE_MOVIES = 1;
    public static final int STYLE_SERIES = 2;

    /** Distance between the tops of two rows, height of the box, side inset of the box. */
    private static final float[] PITCH = {30.2f, 25.7f, 30f};
    private static final float[] BOX_HEIGHT = {24.4f, 21.1f, 26.2f};
    private static final float[] BOX_INSET = {0f, 3.5f, 6f};
    private static final float[] BOX_RADIUS = {7f, 5f, 6f};
    /** Text inset inside the box (left) and right inset of the count. */
    private static final float[] TEXT_LEFT = {8.2f, 7f, 5f};
    private static final float[] TEXT_RIGHT = {8f, 6f, 5f};
    private static final float[] TEXT_SIZE = {9.4f, 9.4f, 9.6f};

    private static final float KEY_SIZE = 8f;

    private final Context context;
    private final List<Category> items = new ArrayList<Category>();
    private final OnSelect listener;
    private final int style;
    private int selected = 0;

    public CategoryAdapter(Context context, int style, OnSelect listener) {
        this.context = context;
        this.style = style;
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

    /** "2.450": thousands separated by a dot. */
    public static String grouped(int value) {
        String digits = Integer.toString(Math.abs(value));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) {
                sb.append('.');
            }
            sb.append(digits.charAt(i));
        }
        return (value < 0 ? "-" : "") + sb;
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

        void apply(boolean focused, int style) {
            if (selected) {
                box.setBackground(Ui.shape(Ui.ACCENT, BOX_RADIUS[style], 0, 0));
            } else if (style == STYLE_TV) {
                box.setBackground(Ui.shape(focused ? 0xFF3A3D42 : 0xFF2B2E32, BOX_RADIUS[style],
                        focused ? Color.WHITE : 0x33FFFFFF, focused ? 1f : 0.5f));
            } else {
                box.setBackground(Ui.shape(focused ? 0x26FFFFFF : 0x00000000, BOX_RADIUS[style],
                        focused ? Color.WHITE : 0x00000000, focused ? 1f : 0f));
            }
            name.setTextColor(selected ? Ui.TEXT_INVERSE : Ui.TEXT);
            count.setTextColor(selected ? 0xFF2A2A2A : Ui.TEXT_DIM);
            name.setTypeface(Typeface.create("sans-serif-medium",
                    selected ? Typeface.BOLD : Typeface.NORMAL));
            key.setImageDrawable(new IconDrawable(IconDrawable.KEY,
                    selected ? Ui.TEXT_INVERSE : Ui.KEY, Ui.px(1.4f)));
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
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(PITCH[style])));

            float inset = BOX_INSET[style];
            float vMargin = (PITCH[style] - BOX_HEIGHT[style]) / 2f;

            h.box = new View(context);
            FrameLayout.LayoutParams boxParams = params(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER);
            boxParams.leftMargin = Ui.px(inset);
            boxParams.rightMargin = Ui.px(inset);
            boxParams.topMargin = Ui.px(vMargin);
            boxParams.bottomMargin = Ui.px(vMargin);
            h.root.addView(h.box, boxParams);

            h.divider = new View(context);
            h.divider.setBackgroundColor(0x1FFFFFFF);
            FrameLayout.LayoutParams dividerParams = params(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.max(1, Ui.px(0.3f)), Gravity.TOP | Gravity.START);
            dividerParams.leftMargin = Ui.px(inset);
            dividerParams.rightMargin = Ui.px(inset);
            h.root.addView(h.divider, dividerParams);

            h.key = new ImageView(context);
            h.key.setScaleType(ImageView.ScaleType.FIT_CENTER);
            h.root.addView(h.key, params(Ui.px(KEY_SIZE), Ui.px(KEY_SIZE),
                    Gravity.CENTER_VERTICAL | Gravity.START));

            h.name = Ui.medium(context, "", TEXT_SIZE[style], Ui.TEXT);
            h.name.setGravity(Gravity.CENTER_VERTICAL);
            h.name.setSingleLine(true);
            h.name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            h.root.addView(h.name, params(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER_VERTICAL | Gravity.START));

            h.count = Ui.label(context, "", 9f, Ui.TEXT_DIM, false);
            h.count.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
            h.count.setSingleLine(true);
            h.root.addView(h.count, params(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER_VERTICAL | Gravity.END));

            h.border = new View(context);
            h.border.setBackground(Ui.shape(0x00000000, BOX_RADIUS[style] + 0.5f, Color.WHITE,
                    1f));
            h.border.setVisibility(View.GONE);
            FrameLayout.LayoutParams borderParams = params(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER);
            borderParams.leftMargin = Ui.px(inset);
            borderParams.rightMargin = Ui.px(inset);
            borderParams.topMargin = Ui.px(vMargin);
            borderParams.bottomMargin = Ui.px(vMargin);
            h.root.addView(h.border, borderParams);

            h.root.setFocusable(true);
            h.root.setFocusableInTouchMode(false);
            h.root.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                public void onFocusChange(View v, boolean hasFocus) {
                    h.apply(hasFocus, style);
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
        h.count.setText(style == STYLE_TV ? String.valueOf(c.count) : "(" + grouped(c.count) + ")");
        h.divider.setVisibility(style == STYLE_SERIES && position > 0 && !h.selected
                ? View.VISIBLE : View.GONE);
        h.key.setVisibility(c.locked ? View.VISIBLE : View.GONE);

        float textLeft = BOX_INSET[style] + TEXT_LEFT[style];
        float countRight = BOX_INSET[style] + TEXT_RIGHT[style];

        FrameLayout.LayoutParams nameParams = (FrameLayout.LayoutParams) h.name.getLayoutParams();
        nameParams.leftMargin = Ui.px(textLeft + (c.locked ? KEY_SIZE + 3f : 0f));
        nameParams.rightMargin = Ui.px(countRight + 30f);
        h.name.setLayoutParams(nameParams);

        FrameLayout.LayoutParams keyParams = (FrameLayout.LayoutParams) h.key.getLayoutParams();
        keyParams.leftMargin = Ui.px(textLeft - 1f);
        h.key.setLayoutParams(keyParams);

        FrameLayout.LayoutParams countParams = (FrameLayout.LayoutParams) h.count.getLayoutParams();
        countParams.rightMargin = Ui.px(countRight);
        h.count.setLayoutParams(countParams);

        h.apply(h.root.isFocused(), style);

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
