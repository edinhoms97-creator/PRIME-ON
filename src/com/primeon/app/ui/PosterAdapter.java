package com.primeon.app.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;

import java.util.ArrayList;
import java.util.List;

/** Grid adapter shared by Movies, Series, Search and the folder browser. */
public class PosterAdapter extends BaseAdapter {

    public interface OnClick {
        void onClick(PosterItem item);
    }

    private static final int TYPE_BUTTON = 0;
    private static final int TYPE_CHANNEL = 1;
    private static final int TYPE_POSTER = 2;

    private final Context context;
    private final List<PosterItem> items = new ArrayList<PosterItem>();
    private final OnClick listener;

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
        return 3;
    }

    @Override
    public int getItemViewType(int position) {
        int kind = items.get(position).kind;
        if (kind == PosterItem.KIND_BUTTON) {
            return TYPE_BUTTON;
        }
        if (kind == PosterItem.KIND_CHANNEL) {
            return TYPE_CHANNEL;
        }
        return TYPE_POSTER;
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        PosterItem item = items.get(position);
        Cards.Card card;
        if (convertView == null) {
            if (item.kind == PosterItem.KIND_BUTTON) {
                card = Cards.button(context, item.title);
            } else if (item.kind == PosterItem.KIND_CHANNEL) {
                card = Cards.channel(context);
            } else {
                card = Cards.poster(context);
            }
            convertView = card.root;
            convertView.setTag(card);
        } else {
            card = (Cards.Card) convertView.getTag();
        }
        Cards.bind(card, item.title, item.image, item.rating, item.tag);
        final PosterItem clicked = item;
        Cards.clickable(card, new View.OnClickListener() {
            public void onClick(View v) {
                if (listener != null) {
                    listener.onClick(clicked);
                }
            }
        });
        return convertView;
    }
}
