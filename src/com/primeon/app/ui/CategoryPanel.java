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

import com.primeon.app.model.Category;
import com.primeon.app.util.Texts;

import java.util.ArrayList;
import java.util.List;

/**
 * Left column of the catalogue screens (TV, Filmes, Séries): the "Pesquisa em categorias"
 * field and the category rows with their item counts.
 * <ul>
 * <li>{@link CategoryAdapter#STYLE_TV}: the field and the boxed rows sit directly on the
 * page;</li>
 * <li>{@link CategoryAdapter#STYLE_MOVIES}: the field is above a rounded surface-1 panel
 * that holds the rows;</li>
 * <li>{@link CategoryAdapter#STYLE_SERIES}: the field is inside the surface-2 panel.</li>
 * </ul>
 * The column is 140.8 design units wide and starts at the page padding (35.2).
 */
public class CategoryPanel extends LinearLayout {

    public interface Listener {
        void onCategory(int index);

        void onBackPressed();

        void onClosePressed();
    }

    /** Column width in design units (22vw of the reference). */
    public static final float WIDTH = 140.8f;
    /** Distance between the left edge of the screen and the column. */
    public static final float MARGIN_LEFT = 35.2f;
    /** Inset of the field and of the rows inside the column (6px of the reference). */
    private static final float PAD = 3f;
    private static final float SEARCH_HEIGHT = 23f;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final List<Category> all = new ArrayList<Category>();
    private final List<Category> shown = new ArrayList<Category>();
    private final CategoryAdapter adapter;
    private final ListView list;
    private final EditText search;
    private final Listener listener;
    /** Called whenever the rows or the selection change (the tabs mirror the panel). */
    private Runnable onChanged;

    public CategoryPanel(Context context, int style, boolean showSearch, Listener listener) {
        super(context);
        this.listener = listener;
        setOrientation(LinearLayout.VERTICAL);
        setPadding(Ui.px(MARGIN_LEFT + PAD), 0, Ui.px(PAD), 0);

        LinearLayout box = this;
        boolean movies = style == CategoryAdapter.STYLE_MOVIES;
        if (movies || style == CategoryAdapter.STYLE_SERIES) {
            box = new LinearLayout(context);
            box.setOrientation(LinearLayout.VERTICAL);
            float pad = movies ? 5f : 6f;
            box.setBackground(movies ? Ui.shape(Ui.BG_GRAPHITE, 11f, 0x14FFFFFF, 0.5f)
                    : Ui.shape(Ui.PANEL, 11f, 0, 0));
            box.setPadding(Ui.px(pad), Ui.px(pad), Ui.px(pad), Ui.px(pad));
            addView(box, Ui.lp(MATCH, WRAP));
        }
        if (showSearch) {
            box.addView(buildSearch(), searchParams());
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
        box.addView(list, Ui.lp(MATCH, WRAP));

        search = showSearch ? findSearch(this) : null;
    }

    private LinearLayout.LayoutParams searchParams() {
        LinearLayout.LayoutParams params = Ui.lp(MATCH, Ui.px(SEARCH_HEIGHT));
        params.bottomMargin = Ui.px(7);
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

    private View buildSearch() {
        FrameLayout field = new FrameLayout(context());
        field.setBackground(Ui.shape(Ui.BG_GRAPHITE, SEARCH_HEIGHT / 2f, 0x1CFFFFFF, 0.5f));

        EditText input = new EditText(context());
        input.setHint("Pesquisa em categorias");
        Ui.styleInput(input);
        input.setTypeface(Ui.inter(400));
        input.setHintTextColor(Ui.TEXT_DIM);
        input.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(7f));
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
        inputParams.leftMargin = Ui.px(8);
        inputParams.rightMargin = Ui.px(22);
        field.addView(input, inputParams);

        ImageView icon = new ImageView(context());
        icon.setImageDrawable(new IconDrawable(IconDrawable.SEARCH, Ui.TEXT_DIM, Ui.px(1.2f)));
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(Ui.px(8), Ui.px(8));
        iconParams.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        iconParams.rightMargin = Ui.px(8);
        field.addView(icon, iconParams);

        field.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                field.setBackground(Ui.shape(Ui.BG_GRAPHITE, SEARCH_HEIGHT / 2f,
                        hasFocus ? Color.WHITE : 0x1CFFFFFF, hasFocus ? 0.8f : 0.5f));
            }
        });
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
        changed();
    }

    /** Highlights a row without resetting the list (the focus and the scroll are kept). */
    public void setSelected(int index) {
        adapter.setSelected(index);
        adapter.rebindVisible(list);
        changed();
    }

    public void setOnChanged(Runnable onChanged) {
        this.onChanged = onChanged;
    }

    private void changed() {
        if (onChanged != null) {
            onChanged.run();
        }
    }

    public Category category(int index) {
        return adapter.category(index);
    }

    public int count() {
        return adapter.getCount();
    }

    /** Index of the highlighted row. */
    public int selected() {
        return adapter.getSelected();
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
