package com.primeon.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.primeon.app.model.Profile;

import java.util.ArrayList;
import java.util.List;

/** Profile list: avatar, name, server and an "ATIVO" tag for the profile in use. */
public class ProfileAdapter extends BaseAdapter {

    public interface OnClick {
        void onClick(int index);
    }

    private static final int ROW_HEIGHT = 56;

    private final Context context;
    private final List<Profile> items = new ArrayList<Profile>();
    private final OnClick listener;
    private String activeId = "";
    private int selected = -1;

    public ProfileAdapter(Context context, OnClick listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<Profile> list, String activeId) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        this.activeId = activeId == null ? "" : activeId;
        notifyDataSetChanged();
    }

    public void setSelected(int index) {
        selected = index;
        notifyDataSetChanged();
    }

    public int getSelected() {
        return selected;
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
        LinearLayout content;
        TextView avatar;
        TextView name;
        TextView host;
        TextView active;
        View border;
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        Holder h;
        if (convertView == null) {
            h = new Holder();
            h.root = new FrameLayout(context);
            h.content = Ui.row(context);
            h.content.setPadding(Ui.px(10), 0, Ui.px(10), 0);

            h.avatar = Ui.label(context, "", 14, Color.WHITE, true);
            h.avatar.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams avatarParams = Ui.lp(Ui.px(36), Ui.px(36));
            h.avatar.setLayoutParams(avatarParams);

            LinearLayout texts = Ui.column(context);
            texts.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams textsParams = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            textsParams.leftMargin = Ui.px(10);
            texts.setLayoutParams(textsParams);
            h.name = Ui.label(context, "", 14, Ui.TEXT, true);
            Ui.ellipsize(h.name, 1);
            h.host = Ui.label(context, "", 11, Ui.TEXT_DIM, false);
            Ui.ellipsize(h.host, 1);
            texts.addView(h.name);
            texts.addView(h.host);

            h.active = Ui.label(context, "ATIVO", 9, Ui.TEXT_INVERSE, true);
            h.active.setBackground(Ui.shape(Ui.ACCENT, 4, 0, 0));
            h.active.setPadding(Ui.px(6), Ui.px(2), Ui.px(6), Ui.px(2));

            h.content.addView(h.avatar);
            h.content.addView(texts);
            h.content.addView(h.active);
            h.root.addView(h.content, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            h.border = new View(context);
            h.border.setBackground(Ui.shape(0x00000000, 4, Color.WHITE, 2));
            h.border.setVisibility(View.GONE);
            h.root.addView(h.border, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            h.root.setLayoutParams(new AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(ROW_HEIGHT)));
            Ui.focusable(h.root, h.border);
            convertView = h.root;
            convertView.setTag(h);
        } else {
            h = (Holder) convertView.getTag();
        }

        Profile p = items.get(position);
        h.avatar.setText(p.initials());
        int tone = Ui.color(p.color, Ui.ACCENT);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(tone);
        h.avatar.setBackground(circle);
        // black initials on the light avatars, white on the dark ones
        int brightness = (Color.red(tone) * 299 + Color.green(tone) * 587
                + Color.blue(tone) * 114) / 1000;
        h.avatar.setTextColor(brightness > 140 ? Ui.TEXT_INVERSE : Ui.TEXT);
        h.name.setText(p.name);
        h.host.setText(p.shortHost());
        h.active.setVisibility(p.id.equals(activeId) ? View.VISIBLE : View.GONE);
        h.content.setBackgroundColor(position == selected ? 0xFF1E1E1E : 0x00000000);
        h.border.setVisibility(View.GONE);

        final int index = position;
        h.root.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (listener != null) {
                    listener.onClick(index);
                }
            }
        });
        return convertView;
    }
}
