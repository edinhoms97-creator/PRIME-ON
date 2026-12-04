package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.primeon.app.model.Category;

import java.util.ArrayList;
import java.util.List;

/**
 * Category rows of the left panel. Three layouts, one per reference screen:
 * <ul>
 * <li>{@link #STYLE_TV}: every row is a rounded graphite box with its own gradient; the
 * selected one is white with black text and the count is a plain number on the right;</li>
 * <li>{@link #STYLE_MOVIES}: rows inside the surface-1 panel; the selected one is a white
 * pill and the counts are in parentheses;</li>
 * <li>{@link #STYLE_SERIES}: rows inside the surface-2 panel with a thin divider, white pill
 * for the selected one and counts in parentheses.</li>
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

    /** Height of a row (design units). */
    private static final float[] PITCH = {29.7f, 21.7f, 22.7f};
    private static final float[] BOX_RADIUS = {10f, 6f, 5f};
    /** Text inset inside the box (left) and right inset of the count. */
    private static final float[] TEXT_LEFT = {10f, 7f, 7f};
    private static final float[] TEXT_RIGHT = {10f, 7f, 7f};
    private static final float TEXT_SIZE = 7.25f;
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

        void apply(boolean focused, int style) {
            if (selected) {
                box.setBackground(Ui.shape(Ui.ACCENT, BOX_RADIUS[style], 0, 0));
            } else if (style == STYLE_TV) {
                box.setBackground(Ui.tvRow(focused));
            } else {
                box.setBackground(Ui.shape(focused ? Ui.FILL_SOFT : 0x00000000, BOX_RADIUS[style],
                        0, 0));
            }
            name.setTextColor(selected ? Ui.TEXT_INVERSE : 0xFFD0D0D4);
            name.setTypeface(Ui.inter(selected ? 700 : 500));
            count.setTextColor(selected ? 0xFF444444 : 0xFF85858A);
            key.setImageDrawable(new IconDrawable(IconDrawable.KEY,
                    selected ? Ui.TEXT_INVERSE : Ui.KEY, Ui.px(1.4f)));
            border.setVisibility(focused && !selected ? View.VISIBLE : View.GONE);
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

            h.box = new View(context);
            FrameLayout.LayoutParams boxParams = params(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.TOP);
            boxParams.bottomMargin = Ui.px(style == STYLE_TV ? 5f : 0f);
            h.root.addView(h.box, boxParams);

            h.divider = new View(context);
            h.divider.setBackgroundColor(0x18FFFFFF);
            FrameLayout.LayoutParams dividerParams = params(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.max(1, Ui.px(0.4f)), Gravity.BOTTOM | Gravity.START);
            h.root.addView(h.divider, dividerParams);

            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.px(TEXT_LEFT[style]), 0, Ui.px(TEXT_RIGHT[style]), 0);
            h.key = new ImageView(context);
            h.key.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams keyParams = Ui.lp(Ui.px(KEY_SIZE), Ui.px(KEY_SIZE));
            keyParams.rightMargin = Ui.px(3);
            row.addView(h.key, keyParams);
            h.name = Ui.text(context, "", TEXT_SIZE, 0xFFD0D0D4, Ui.inter(500));
            h.name.setGravity(Gravity.CENTER_VERTICAL);
            h.name.setSingleLine(true);
            h.name.setEllipsize(TextUtils.TruncateAt.END);
            // the name may shrink, the count never does
            row.addView(h.name, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            h.count = Ui.text(context, "", TEXT_SIZE, 0xFF85858A, Ui.inter(400));
            h.count.setGravity(Gravity.CENTER_VERTICAL);
            h.count.setSingleLine(true);
            LinearLayout.LayoutParams countParams = Ui.lp(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            countParams.leftMargin = Ui.px(style == STYLE_TV ? 4f : 2f);
            row.addView(h.count, countParams);
            h.root.addView(row, params(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.TOP));

            h.border = new View(context);
            h.border.setBackground(Ui.shape(0x00000000, BOX_RADIUS[style], Color.WHITE, 1f));
            h.border.setVisibility(View.GONE);
            FrameLayout.LayoutParams borderParams = params(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.TOP);
            borderParams.bottomMargin = Ui.px(style == STYLE_TV ? 5f : 0f);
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
        h.name.setText(c.name == null ? "" : c.name.toUpperCase(Ui.PT_BR));
        if (style == STYLE_TV) {
            h.count.setText(String.valueOf(c.count));
        } else {
            // "Ação (128)": the count follows the name and is lighter
            SpannableStringBuilder text = new SpannableStringBuilder(" (" + grouped(c.count) + ")");
            text.setSpan(new ForegroundColorSpan(h.selected ? 0xFF444444 : 0xFF85858A), 0,
                    text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.setSpan(new StyleSpan(android.graphics.Typeface.NORMAL), 0, text.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            h.count.setText(text);
        }
        h.divider.setVisibility(style == STYLE_SERIES && position > 0 && !h.selected
                ? View.VISIBLE : View.GONE);
        h.key.setVisibility(c.locked ? View.VISIBLE : View.GONE);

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
