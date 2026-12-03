package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.primeon.app.model.Category;
import com.primeon.app.util.Texts;

import java.util.ArrayList;
import java.util.List;

/**
 * Left panel of the catalogue screens (reference images 2, 3 and 4): the "Pesquisa em
 * categorias" field and the category rows with their item counts.
 * <ul>
 * <li>{@link CategoryAdapter#STYLE_TV}: the field and the boxed rows sit directly on the
 * page;</li>
 * <li>{@link CategoryAdapter#STYLE_MOVIES}: the field is above a rounded graphite panel
 * that holds the rows;</li>
 * <li>{@link CategoryAdapter#STYLE_SERIES}: the field is inside the graphite panel.</li>
 * </ul>
 * The panel is 136 design units wide and starts at x = 19.
 */
public class CategoryPanel extends LinearLayout {

    public interface Listener {
        void onCategory(int index);

        void onBackPressed();

        void onClosePressed();
    }

    /** Panel width in design units. */
    public static final int WIDTH = 136;
    /** Distance between the left edge of the screen and the panel. */
    public static final int MARGIN_LEFT = 19;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final List<Category> all = new ArrayList<Category>();
    private final List<Category> shown = new ArrayList<Category>();
    private final CategoryAdapter adapter;
    private final ListView list;
    private final EditText search;
    private final Listener listener;

    public CategoryPanel(Context context, int style, boolean showSearch, Listener listener) {
        super(context);
        this.listener = listener;
        setOrientation(LinearLayout.VERTICAL);
        setPadding(Ui.px(MARGIN_LEFT), 0, 0, 0);

        LinearLayout box = this;
        if (style == CategoryAdapter.STYLE_MOVIES) {
            // the field is above the panel
            if (showSearch) {
                addView(buildSearch(style), searchParams(style));
            } else {
                addView(new View(context), Ui.lp(MATCH, Ui.px(18.7f)));
            }
            box = new LinearLayout(context);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackground(Ui.shape(Ui.PANEL, 7, 0, 0));
            LinearLayout.LayoutParams boxParams = Ui.lp(MATCH, 0, 1f);
            boxParams.topMargin = Ui.px(5.8f);
            addView(box, boxParams);
        } else if (style == CategoryAdapter.STYLE_SERIES) {
            box = new LinearLayout(context);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackground(Ui.shape(Ui.PANEL, 7, 0, 0));
            box.setPadding(Ui.px(10.5f), Ui.px(9.3f), Ui.px(10.5f), 0);
            LinearLayout.LayoutParams boxParams = Ui.lp(MATCH, 0, 1f);
            boxParams.topMargin = Ui.px(15f);
            addView(box, boxParams);
            if (showSearch) {
                box.addView(buildSearch(style), searchParams(style));
            } else {
                box.addView(new View(context), Ui.lp(MATCH, Ui.px(19.7f)));
            }
        } else if (showSearch) {
            addView(buildSearch(style), searchParams(style));
        } else {
            addView(new View(context), Ui.lp(MATCH, Ui.px(17f)));
        }

        adapter = new CategoryAdapter(context, style, new CategoryAdapter.OnSelect() {
            public void onSelect(int index) {
                if (CategoryPanel.this.listener != null) {
                    CategoryPanel.this.listener.onCategory(index);
                }
            }
        });

        list = new ListView(context);
        list.setAdapter(adapter);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setSelector(new ColorDrawable(0x00000000));
        list.setItemsCanFocus(true);
        list.setFocusable(false);
        list.setFocusableInTouchMode(false);
        list.setBackgroundColor(Color.TRANSPARENT);
        list.setVerticalScrollBarEnabled(false);
        list.setClipToPadding(false);
        if (style == CategoryAdapter.STYLE_MOVIES) {
            list.setPadding(0, Ui.px(7.1f), 0, Ui.px(8f));
        }
        LinearLayout.LayoutParams listParams = Ui.lp(MATCH, 0, 1f);
        listParams.topMargin = Ui.px(style == CategoryAdapter.STYLE_TV ? 11.1f
                : (style == CategoryAdapter.STYLE_MOVIES ? 0f : 11.5f));
        box.addView(list, listParams);

        search = showSearch ? findSearch(this) : null;
    }

    private LinearLayout.LayoutParams searchParams(int style) {
        float height = style == CategoryAdapter.STYLE_TV ? 17f
                : (style == CategoryAdapter.STYLE_MOVIES ? 18.7f : 19.7f);
        LinearLayout.LayoutParams params = Ui.lp(MATCH, Ui.px(height));
        if (style == CategoryAdapter.STYLE_TV) {
            params.topMargin = Ui.px(12.6f);
        } else if (style == CategoryAdapter.STYLE_MOVIES) {
            params.topMargin = Ui.px(18.7f);
        }
        return params;
    }

    private static EditText findSearch(ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof EditText) {
                return (EditText) child;
            }
            if (child instanceof ViewGroup) {
                EditText found = findSearch((ViewGroup) child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private View buildSearch(int style) {
        FrameLayout field = new FrameLayout(context());
        boolean tv = style == CategoryAdapter.STYLE_TV;
        field.setBackground(Ui.shape(tv ? 0xFF2A2C30 : (style == CategoryAdapter.STYLE_MOVIES
                ? 0xFF3A3D42 : 0xFF2A2C30), tv ? 6 : 5, 0x40FFFFFF, 0.5f));

        EditText input = new EditText(context());
        input.setHint("Pesquisa em categorias");
        Ui.styleInput(input);
        input.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(tv ? 9f : 8.6f));
        input.setSingleLine(true);
        input.setBackgroundColor(0x00000000);
        input.setPadding(0, 0, 0, 0);
        input.setGravity(Gravity.CENTER_VERTICAL);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            public void afterTextChanged(Editable s) {
                applyFilter(s == null ? "" : s.toString(), true);
            }
        });
        FrameLayout.LayoutParams inputParams = new FrameLayout.LayoutParams(MATCH, MATCH);
        inputParams.leftMargin = Ui.px(style == CategoryAdapter.STYLE_SERIES ? 7 : 9);
        inputParams.rightMargin = Ui.px(style == CategoryAdapter.STYLE_SERIES ? 7 : 24);
        field.addView(input, inputParams);

        if (style != CategoryAdapter.STYLE_SERIES) {
            ImageView icon = new ImageView(context());
            icon.setImageDrawable(new IconDrawable(IconDrawable.SEARCH, Ui.TEXT_DIM, Ui.px(1.3f)));
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(Ui.px(9), Ui.px(9));
            iconParams.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
            iconParams.rightMargin = Ui.px(8);
            field.addView(icon, iconParams);
        }
        return field;
    }

    private Context context() {
        return getContext();
    }

    /** Replaces the categories and selects the first one. */
    public void setCategories(List<Category> categories) {
        all.clear();
        if (categories != null) {
            all.addAll(categories);
        }
        applyFilter(search == null ? "" : search.getText().toString(), true);
    }

    /** Refreshes counts without changing the selection. */
    public void updateCategories(List<Category> categories) {
        all.clear();
        if (categories != null) {
            all.addAll(categories);
        }
        applyFilter(search == null ? "" : search.getText().toString(), false);
    }

    private void applyFilter(String query, boolean notify) {
        shown.clear();
        for (Category c : all) {
            if (Texts.contains(c.name, query)) {
                shown.add(c);
            }
        }
        if (adapter.sameItems(shown)) {
            // only the counts changed: keep the scroll position and the focus
            adapter.rebindVisible(list);
        } else {
            adapter.setItems(shown);
        }
        if (notify && listener != null && !shown.isEmpty()) {
            listener.onCategory(0);
        }
    }

    public Category category(int index) {
        return adapter.category(index);
    }

    /** Highlights a row without resetting the list (the focus and the scroll are kept). */
    public void setSelected(int index) {
        adapter.setSelected(index);
        adapter.rebindVisible(list);
    }

    public int count() {
        return adapter.getCount();
    }

    public ListView listView() {
        return list;
    }

    public void focusList() {
        Ui.focusFirst(list);
    }

    public void clearSearch() {
        if (search != null && search.getText().length() > 0) {
            search.setText("");
        }
    }
}
