package com.primeon.app.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;

import java.util.ArrayList;
import java.util.List;

/** Grid adapter shared by the channels, movies, series, episodes and search grids. */
public class PosterAdapter extends BaseAdapter {

    public interface OnClick {
        void onClick(PosterItem item);

        void onLongClick(PosterItem item);
    }

    private final Context context;
    private final List<PosterItem> items = new ArrayList<PosterItem>();
    private final OnClick listener;
    private int style = Cards.STYLE_UNDER;
    private int cardWidthPx;
    private boolean showTags;
    private int focusedPosition = -1;

    public PosterAdapter(Context context, OnClick listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<PosterItem> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        if (focusedPosition >= items.size()) {
            focusedPosition = -1;
        }
        notifyDataSetChanged();
    }

    public List<PosterItem> items() {
        return items;
    }

    /** Card layout used for every item of the grid. */
    public void setStyle(int style) {
        this.style = style;
        notifyDataSetChanged();
    }

    /** Shows the "FILME / SÉRIE / CANAL" tag on the cards (mixed grids). */
    public void setShowTags(boolean show) {
        showTags = show;
        notifyDataSetChanged();
    }

    /** Position of the card that has (or last had) the D-pad focus, or -1. */
    public int focusedPosition() {
        return focusedPosition;
    }

    /** Width of one grid column in pixels (decides the card height). */
    public void setCardWidthPx(int widthPx) {
        if (widthPx > 0 && widthPx != cardWidthPx) {
            cardWidthPx = widthPx;
            notifyDataSetChanged();
        }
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

    @Override
    public int getViewTypeCount() {
        return 1;
    }

    @Override
    public int getItemViewType(int position) {
        return 0;
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        Cards.Card card = convertView == null ? null : (Cards.Card) convertView.getTag();
        if (card == null || card.style != style) {
            // a recycled card of another layout (the style changed) is replaced
            card = Cards.create(context, style);
            convertView = card.root;
            convertView.setTag(card);
        }
        bind(convertView, position);
        return convertView;
    }

    /**
     * Rebinds the cards that are on screen (for instance after a Watch List change) without
     * touching the scroll position or the focus.
     */
    public void refreshVisible(GridView grid) {
        if (grid == null) {
            return;
        }
        int first = grid.getFirstVisiblePosition();
        for (int i = 0; i < grid.getChildCount(); i++) {
            int position = first + i;
            View child = grid.getChildAt(i);
            if (child != null && position >= 0 && position < items.size()) {
                bind(child, position);
            }
        }
    }

    private void bind(View convertView, final int position) {
        final PosterItem item = items.get(position);
        Cards.Card card = (Cards.Card) convertView.getTag();
        // the type tag is only for mixed grids, and never on the 16:10 cards
        item.tag = showTags && style != Cards.STYLE_THUMB ? Items.tagOf(item) : "";
        if (item.kind == PosterItem.KIND_CHANNEL && item.number <= 0) {
            // channels without a number are numbered by their position in the list
            item.number = position + 1;
        }
        Cards.bind(card, item, cardWidthPx);
        Cards.clickable(card, new View.OnClickListener() {
            public void onClick(View v) {
                if (listener != null) {
                    listener.onClick(item);
                }
            }
        }, new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                if (listener != null) {
                    listener.onLongClick(item);
                }
                return true;
            }
        }, new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    focusedPosition = position;
                }
            }
        });
    }
}
