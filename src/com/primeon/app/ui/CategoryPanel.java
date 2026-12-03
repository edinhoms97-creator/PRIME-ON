package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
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
 * Left panel of the catalogue screens (reference images 1 and 2): back arrow, centred
 * logo and close button, "Pesquisa em categorias" field and the category rows.
 */
public class CategoryPanel extends LinearLayout {

    public interface Listener {
        void onCategory(int index);

        void onBackPressed();

        void onClosePressed();
    }

    /** Panel width in design units (about one third of the 640-unit screen). */
    public static final int WIDTH = 216;

    private final List<Category> all = new ArrayList<Category>();
    private final List<Category> shown = new ArrayList<Category>();
    private final CategoryAdapter adapter;
    private final ListView list;
    private final EditText search;
    private final Listener listener;

    public CategoryPanel(Context context, String titleText, boolean showSearch, Listener listener) {
        super(context);
        this.listener = listener;
        setOrientation(LinearLayout.VERTICAL);
        setBackgroundColor(Ui.PANEL);

        // decorative arc at the left edge (part of a large circle, as in the reference)
        View arc = new View(context);
        arc.setBackground(new ArcDrawable());
        LinearLayout.LayoutParams arcParams = Ui.lp(Ui.px(10), Ui.px(62));
        arcParams.topMargin = Ui.px(6);
        addView(arc, arcParams);

        // header: back arrow, logo, close
        FrameLayout header = new FrameLayout(context);
        header.setLayoutParams(Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(45)));

        ImageView back = Ui.iconButton(context, IconDrawable.BACK, 15, 26, Color.WHITE);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (CategoryPanel.this.listener != null) {
                    CategoryPanel.this.listener.onBackPressed();
                }
            }
        });
        FrameLayout.LayoutParams backParams = new FrameLayout.LayoutParams(Ui.px(26), Ui.px(26));
        backParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        backParams.leftMargin = Ui.px(25);
        header.addView(back, backParams);

        FrameLayout.LayoutParams logoParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        logoParams.gravity = Gravity.CENTER;
        header.addView(buildLogo(context), logoParams);

        ImageView close = Ui.iconButton(context, IconDrawable.CLOSE, 14, 26, Color.WHITE);
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (CategoryPanel.this.listener != null) {
                    CategoryPanel.this.listener.onClosePressed();
                }
            }
        });
        FrameLayout.LayoutParams closeParams = new FrameLayout.LayoutParams(Ui.px(26), Ui.px(26));
        closeParams.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        closeParams.rightMargin = Ui.px(19);
        header.addView(close, closeParams);
        addView(header);

        // search field
        EditText searchField = null;
        if (showSearch) {
            LinearLayout field = Ui.row(context);
            field.setBackground(Ui.shape(Ui.FIELD, 0, 0, 0));
            LinearLayout.LayoutParams fp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(32));
            fp.leftMargin = Ui.px(25.6f);
            field.setLayoutParams(fp);

            ImageView icon = new ImageView(context);
            icon.setImageDrawable(new IconDrawable(IconDrawable.SEARCH, Color.WHITE, Ui.px(1.6f)));
            icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            LinearLayout.LayoutParams ip = Ui.lp(Ui.px(34), Ui.px(32));
            ip.leftMargin = Ui.px(2);
            field.addView(icon, ip);

            EditText input = new EditText(context);
            input.setHint("Pesquisa em categorias");
            input.setHintTextColor(Ui.TEXT_FAINT);
            input.setTextColor(Ui.TEXT);
            input.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(9.6f));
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
                    applyFilter(s == null ? "" : s.toString(), true);
                }
            });
            field.addView(input);
            addView(field);
            searchField = input;
        } else {
            View gap = new View(context);
            gap.setLayoutParams(Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(10)));
            addView(gap);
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
        list.setVerticalScrollBarEnabled(false);
        list.setClipToPadding(false);
        addView(list, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private View buildLogo(Context context) {
        LinearLayout box = Ui.row(context);
        box.setGravity(Gravity.CENTER);

        ImageView icon = new ImageView(context);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int resId = context.getResources().getIdentifier("ic_launcher", "mipmap",
                context.getPackageName());
        boolean loaded = false;
        if (resId != 0) {
            try {
                icon.setImageResource(resId);
                loaded = true;
            } catch (Exception ignored) {
                loaded = false;
            }
        }
        if (!loaded) {
            icon.setImageDrawable(new IconDrawable(IconDrawable.PLAY, Color.WHITE, 0));
            icon.setBackground(Ui.shape(Ui.ACCENT, 4, 0, 0));
            icon.setPadding(Ui.px(4), Ui.px(4), Ui.px(4), Ui.px(4));
        }
        box.addView(icon, Ui.lp(Ui.px(19), Ui.px(19)));

        TextView name = Ui.caps(context, "PRIME ON", 10.5f, Color.WHITE, true, 0.14f);
        LinearLayout.LayoutParams nameParams = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        nameParams.leftMargin = Ui.px(5);
        box.addView(name, nameParams);
        return box;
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

    /** Thin grey arc at the top-left corner of the panel. */
    private static final class ArcDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        ArcDrawable() {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, Ui.px(0.7f)));
            paint.setColor(0xFF6E6E6E);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            // circle centred far to the left; only its right edge is visible
            float radius = b.height() * 0.78f;
            float cx = b.left - radius + b.width() * 0.55f;
            float cy = b.top + b.height() * 0.5f;
            canvas.drawArc(new android.graphics.RectF(cx - radius, cy - radius, cx + radius, cy + radius),
                    -38f, 76f, false, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
