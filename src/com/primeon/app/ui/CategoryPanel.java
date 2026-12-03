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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.primeon.app.model.Category;
import com.primeon.app.util.Texts;

import java.util.ArrayList;
import java.util.List;

/**
 * Left sidebar used by Live TV and by the Movies/Series folder browser:
 * back/close header, "Pesquisa em categorias" field and the category list with counts.
 */
public class CategoryPanel extends LinearLayout {

    public interface Listener {
        void onCategory(int index);

        void onBackPressed();

        void onClosePressed();
    }

    private final List<Category> all = new ArrayList<Category>();
    private final List<Category> shown = new ArrayList<Category>();
    private final CategoryAdapter adapter;
    private final ListView list;
    private final EditText search;
    private final TextView title;
    private final Listener listener;

    public CategoryPanel(Context context, String titleText, boolean showSearch, Listener listener) {
        super(context);
        this.listener = listener;
        setOrientation(LinearLayout.VERTICAL);
        setBackgroundColor(Ui.PANEL);

        // header: back, title, close
        LinearLayout header = Ui.row(context);
        header.setLayoutParams(Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(46)));

        ImageView back = iconButton(context, IconDrawable.BACK);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (CategoryPanel.this.listener != null) {
                    CategoryPanel.this.listener.onBackPressed();
                }
            }
        });
        header.addView(back, Ui.lp(Ui.px(44), Ui.px(44)));

        title = Ui.label(context, titleText, 14, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER);
        Ui.ellipsize(title, 1);
        header.addView(title, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView close = iconButton(context, IconDrawable.CLOSE);
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (CategoryPanel.this.listener != null) {
                    CategoryPanel.this.listener.onClosePressed();
                }
            }
        });
        header.addView(close, Ui.lp(Ui.px(44), Ui.px(44)));
        addView(header);

        // search field
        EditText searchField = null;
        if (showSearch) {
            LinearLayout field = Ui.row(context);
            field.setBackground(Ui.shape(Ui.FIELD, 6, 0, 0));
            LinearLayout.LayoutParams fp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(38));
            Ui.margins(fp, 10, 2, 10, 8);
            field.setLayoutParams(fp);

            ImageView icon = new ImageView(context);
            icon.setImageDrawable(new IconDrawable(IconDrawable.SEARCH, Ui.TEXT_DIM, Ui.px(1.6f)));
            LinearLayout.LayoutParams ip = Ui.lp(Ui.px(34), Ui.px(34));
            ip.leftMargin = Ui.px(4);
            field.addView(icon, ip);

            EditText input = new EditText(context);
            input.setHint("Pesquisa em categorias");
            input.setHintTextColor(Ui.TEXT_FAINT);
            input.setTextColor(Ui.TEXT);
            input.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(12));
            input.setSingleLine(true);
            input.setBackgroundColor(0x00000000);
            input.setPadding(0, 0, Ui.px(8), 0);
            input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
            input.setLayoutParams(Ui.lp(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            input.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                public void afterTextChanged(Editable s) {
                    applyFilter(s == null ? "" : s.toString());
                }
            });
            field.addView(input);
            addView(field);
            searchField = input;
        }
        search = searchField;

        adapter = new CategoryAdapter(context, new CategoryAdapter.OnSelect() {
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
        list.setPadding(0, 0, 0, Ui.px(8));
        list.setClipToPadding(false);
        addView(list, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private static ImageView iconButton(Context context, int icon) {
        ImageView button = new ImageView(context);
        button.setImageDrawable(new IconDrawable(icon, Color.WHITE, Ui.px(2)));
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(Ui.px(10), Ui.px(10), Ui.px(10), Ui.px(10));
        button.setBackground(Ui.navBackground());
        button.setFocusable(true);
        button.setFocusableInTouchMode(false);
        button.setClickable(true);
        return button;
    }

    public void setTitle(String text) {
        title.setText(text);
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

    private void applyFilter(String query) {
        applyFilter(query, true);
    }

    private void applyFilter(String query, boolean notify) {
        shown.clear();
        for (Category c : all) {
            if (Texts.contains(c.name, query)) {
                shown.add(c);
            }
        }
        adapter.setItems(shown);
        if (notify && listener != null && !shown.isEmpty()) {
            listener.onCategory(0);
        }
    }

    public Category category(int index) {
        return adapter.category(index);
    }

    public void setSelected(int index) {
        adapter.setSelected(index);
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
