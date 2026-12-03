package com.primeon.app.ui;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.primeon.app.App;
import com.primeon.app.model.Profile;
import com.primeon.app.model.ProfileStore;
import com.primeon.app.model.Series;
import com.primeon.app.net.Repository;
import com.primeon.app.net.UpdateChecker;

/** Main screen: top navigation (TV, Filmes, Séries, Busca, Perfil) and the active page. */
public class HomeActivity extends BaseActivity {

    private static final int REQUEST_PROFILE = 1;
    private static final int TAB_LIVE = 0;
    private static final int TAB_MOVIES = 1;
    private static final int TAB_SERIES = 2;
    private static final int TAB_SEARCH = 3;
    private static final int TAB_PROFILE = 4;

    private static final int[] TAB_ICONS = {IconDrawable.TV, IconDrawable.MOVIE, IconDrawable.SERIES,
            IconDrawable.SEARCH, IconDrawable.PROFILE};
    private static final String[] TAB_LABELS = {"TV AO VIVO", "FILMES", "SÉRIES", "BUSCA", "PERFIL"};

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final LinearLayout[] tabs = new LinearLayout[TAB_LABELS.length];
    private FrameLayout content;
    private BrowsePage live;
    private BrowsePage movies;
    private BrowsePage series;
    private SearchPage search;
    private Page current;
    private SeriesDetailPage detail;
    private int currentTab = TAB_LIVE;
    private String profileId = "";
    private TextView profileLabel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);

        LinearLayout main = Ui.column(this);
        main.addView(buildNav(), Ui.lp(MATCH, Ui.px(46)));
        content = new FrameLayout(this);
        content.setBackgroundColor(Ui.BG);
        main.addView(content, Ui.lp(MATCH, 0, 1f));
        setupContent(main);

        profileId = activeProfileId();
        if (profileId.length() == 0) {
            startActivityForResult(new Intent(this, ProfileActivity.class)
                    .putExtra(ProfileActivity.EXTRA_FIRST_RUN, true), REQUEST_PROFILE);
        } else {
            updateProfileLabel();
            showTab(App.prefs(this).getInt(App.KEY_SECTION, TAB_LIVE));
            maybeCheckForUpdates();
        }
    }

    private View buildNav() {
        LinearLayout nav = Ui.row(this);
        nav.setBackgroundColor(Ui.BG_TOP);
        nav.setPadding(Ui.px(12), 0, Ui.px(12), 0);

        FrameLayout logoBox = new FrameLayout(this);
        logoBox.setBackground(Ui.shape(Ui.ACCENT, 5, 0, 0));
        ImageView logo = new ImageView(this);
        logo.setImageDrawable(new IconDrawable(IconDrawable.PLAY, Color.WHITE, 0));
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setPadding(Ui.px(6), Ui.px(6), Ui.px(5), Ui.px(6));
        logoBox.addView(logo, new FrameLayout.LayoutParams(MATCH, MATCH));
        LinearLayout.LayoutParams logoParams = Ui.lp(Ui.px(28), Ui.px(28));
        logoParams.rightMargin = Ui.px(8);
        nav.addView(logoBox, logoParams);

        TextView brand = Ui.label(this, "PRIME ON", 15, Ui.TEXT, true);
        LinearLayout.LayoutParams brandParams = Ui.lp(WRAP, WRAP);
        brandParams.rightMargin = Ui.px(18);
        nav.addView(brand, brandParams);

        for (int i = 0; i < TAB_LABELS.length; i++) {
            final int index = i;
            LinearLayout tab = Ui.row(this);
            tab.setBackground(Ui.navBackground());
            tab.setPadding(Ui.px(10), Ui.px(6), Ui.px(10), Ui.px(6));
            tab.setFocusable(true);
            tab.setFocusableInTouchMode(false);
            tab.setClickable(true);
            ImageView icon = new ImageView(this);
            icon.setImageDrawable(new IconDrawable(TAB_ICONS[i], Color.WHITE, Ui.px(1.6f)));
            LinearLayout.LayoutParams iconParams = Ui.lp(Ui.px(18), Ui.px(18));
            iconParams.rightMargin = Ui.px(6);
            tab.addView(icon, iconParams);
            tab.addView(Ui.label(this, TAB_LABELS[i], 12, Ui.TEXT, true), Ui.lp(WRAP, WRAP));
            tab.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    showTab(index);
                }
            });
            LinearLayout.LayoutParams tabParams = Ui.lp(WRAP, WRAP);
            tabParams.rightMargin = Ui.px(4);
            nav.addView(tab, tabParams);
            tabs[i] = tab;
        }

        profileLabel = Ui.label(this, "", 11, Ui.TEXT_DIM, false);
        Ui.ellipsize(profileLabel, 1);
        profileLabel.setGravity(Gravity.END);
        LinearLayout.LayoutParams profileParams = Ui.lp(0, WRAP, 1f);
        profileParams.leftMargin = Ui.px(8);
        nav.addView(profileLabel, profileParams);
        return nav;
    }

    private void updateTabs() {
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setSelected(i == currentTab);
        }
    }

    private Page pageFor(int tab) {
        switch (tab) {
            case TAB_MOVIES:
                if (movies == null) {
                    movies = new BrowsePage(this, BrowsePage.MODE_MOVIES);
                }
                return movies;
            case TAB_SERIES:
                if (series == null) {
                    series = new BrowsePage(this, BrowsePage.MODE_SERIES);
                }
                return series;
            case TAB_SEARCH:
                if (search == null) {
                    search = new SearchPage(this);
                }
                return search;
            default:
                if (live == null) {
                    live = new BrowsePage(this, BrowsePage.MODE_LIVE);
                }
                return live;
        }
    }

    private void showTab(int tab) {
        if (tab == TAB_PROFILE) {
            openProfiles();
            return;
        }
        if (tab < TAB_LIVE || tab > TAB_SEARCH) {
            tab = TAB_LIVE;
        }
        closeDetail(false);
        Page page = pageFor(tab);
        if (current != page) {
            if (current != null) {
                current.onHide();
                content.removeView(current);
            }
            current = page;
            content.addView(page, new FrameLayout.LayoutParams(MATCH, MATCH));
        }
        currentTab = tab;
        App.prefs(this).edit().putInt(App.KEY_SECTION, tab).apply();
        updateTabs();
        page.onShow();
    }

    public void openSeries(Series s) {
        if (detail != null) {
            content.removeView(detail);
        }
        detail = new SeriesDetailPage(this, s);
        if (current != null) {
            current.setVisibility(View.GONE);
        }
        content.addView(detail, new FrameLayout.LayoutParams(MATCH, MATCH));
        detail.onShow();
    }

    public void closeDetail() {
        closeDetail(true);
    }

    private void closeDetail(boolean refocus) {
        if (detail == null) {
            return;
        }
        content.removeView(detail);
        detail = null;
        if (current != null) {
            current.setVisibility(View.VISIBLE);
            if (refocus) {
                current.onShow();
            }
        }
    }

    public void play(String url, String title, String mime, String resumeKey, boolean isLive) {
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.putExtra(PlayerActivity.EXTRA_URL, url);
        intent.putExtra(PlayerActivity.EXTRA_TITLE, title);
        intent.putExtra(PlayerActivity.EXTRA_MIME, mime);
        intent.putExtra(PlayerActivity.EXTRA_RESUME_KEY, resumeKey);
        intent.putExtra(PlayerActivity.EXTRA_LIVE, isLive);
        startActivity(intent);
    }

    private void openProfiles() {
        startActivityForResult(new Intent(this, ProfileActivity.class), REQUEST_PROFILE);
    }

    private String activeProfileId() {
        Profile p = new ProfileStore(this).active();
        return p == null ? "" : p.id;
    }

    private void updateProfileLabel() {
        Profile p = new ProfileStore(this).active();
        profileLabel.setText(p == null ? "" : "PERFIL: " + p.name);
    }

    private void resetPages() {
        if (detail != null) {
            content.removeView(detail);
            detail = null;
        }
        if (current != null) {
            content.removeView(current);
            current = null;
        }
        live = null;
        movies = null;
        series = null;
        search = null;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_PROFILE) {
            return;
        }
        String id = activeProfileId();
        if (id.length() == 0) {
            finish();
            return;
        }
        if (!id.equals(profileId)) {
            profileId = id;
            Repository.reset();
            resetPages();
        }
        updateProfileLabel();
        if (current == null) {
            showTab(App.prefs(this).getInt(App.KEY_SECTION, TAB_LIVE));
            maybeCheckForUpdates();
        }
    }

    @Override
    protected void onBack() {
        if (detail != null) {
            closeDetail();
            return;
        }
        if (current != null && current.onBack()) {
            return;
        }
        if (currentTab != TAB_LIVE) {
            showTab(TAB_LIVE);
            return;
        }
        finish();
    }

    // ------------------------------------------------------------------ updates

    private void maybeCheckForUpdates() {
        long now = System.currentTimeMillis();
        long last = App.prefs(this).getLong(App.KEY_LAST_UPDATE_CHECK, 0);
        if (now - last < App.UPDATE_CHECK_INTERVAL_MS) {
            return;
        }
        App.prefs(this).edit().putLong(App.KEY_LAST_UPDATE_CHECK, now).apply();
        UpdateChecker.check(new UpdateChecker.Callback() {
            public void onResult(boolean available, String name, int code, String notes, String url) {
                if (!available || isFinishing()) {
                    return;
                }
                showUpdateDialog(name, notes, url);
            }

            public void onError(String message) {
                // Automatic check: stay silent when offline.
            }
        });
    }

    private void showUpdateDialog(String name, String notes, final String url) {
        StringBuilder message = new StringBuilder("Nova versão ").append(name).append(" disponível.");
        if (notes != null && notes.trim().length() > 0) {
            message.append("\n\n").append(notes.trim());
        }
        showDialog("Atualização disponível", message.toString(), "BAIXAR", "DEPOIS",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        UpdateChecker.open(HomeActivity.this, url);
                    }
                });
    }
}
