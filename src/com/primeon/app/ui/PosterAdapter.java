package com.primeon.app.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;

import java.util.ArrayList;
import java.util.List;

/** Grid adapter shared by the channels, movies, series, episodes and search grids. */
public class PosterAdapter extends BaseAdapter {

    public interface OnClick {
        void onClick(PosterItem item);

        void onLongClick(PosterItem item);
    }

    private static final int TYPE_CHANNEL = 0;
    private static final int TYPE_POSTER = 1;

    private final Context context;
    private final List<PosterItem> items = new ArrayList<PosterItem>();
    private final OnClick listener;
    private int cardWidthPx;

    public PosterAdapter(Context context, OnClick listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<PosterItem> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    public List<PosterItem> items() {
        return items;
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
        return 2;
    }

    @Override
    public int getItemViewType(int position) {
        int kind = items.get(position).kind;
        return kind == PosterItem.KIND_CHANNEL || kind == PosterItem.KIND_EPISODE
                ? TYPE_CHANNEL : TYPE_POSTER;
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        PosterItem item = items.get(position);
        Cards.Card card;
        int type = getItemViewType(position);
        if (convertView == null) {
            card = type == TYPE_CHANNEL ? Cards.channel(context) : Cards.poster(context);
            convertView = card.root;
            convertView.setTag(card);
        } else {
            card = (Cards.Card) convertView.getTag();
        }
        Cards.bind(card, item, cardWidthPx);
        final PosterItem clicked = item;
        Cards.clickable(card, new View.OnClickListener() {
            public void onClick(View v) {
                if (listener != null) {
                    listener.onClick(clicked);
                }
            }
        }, new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                if (listener != null) {
                    listener.onLongClick(clicked);
                }
                return true;
            }
        });
        return convertView;
    }
}
