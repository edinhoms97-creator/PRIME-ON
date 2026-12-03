package com.primeon.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.primeon.app.App;
import com.primeon.app.model.Episode;
import com.primeon.app.model.Media;
import com.primeon.app.model.Profile;
import com.primeon.app.model.ProfileStore;
import com.primeon.app.model.Series;
import com.primeon.app.model.Settings;
import com.primeon.app.model.Stream;
import com.primeon.app.net.Repository;
import com.primeon.app.net.UpdateChecker;

import java.util.List;

/**
 * Single host activity: the Home screen (reference image 3) and, opened from its rail,
 * the channels / films / series catalogue (reference images 1 and 2), the search page,
 * the settings page and the series detail page.
 */
public class HomeActivity extends BaseActivity {

    private static final int REQUEST_PROFILE = 1;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    private FrameLayout content;
    private HomePage homePage;
    private BrowsePage live;
    private BrowsePage movies;
    private BrowsePage seriesPage;
    private SearchPage search;
    private SettingsPage settings;
    private SeriesDetailPage detail;
    private Page current;
    private String profileId = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        content = new FrameLayout(this);
        content.setBackgroundColor(Ui.BG);
        setupContent(content);

        profileId = activeProfileId();
        if (profileId.length() == 0) {
            startActivityForResult(new Intent(this, ProfileActivity.class)
                    .putExtra(ProfileActivity.EXTRA_FIRST_RUN, true), REQUEST_PROFILE);
        } else {
            goHome();
            maybeCheckForUpdates();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // coming back from the player: refresh progress bars, history and favourites
        if (detail != null) {
            detail.onShow();
        } else if (current != null) {
            current.onShow();
        }
    }

    // ------------------------------------------------------------------ navigation

    private HomePage homePage() {
        if (homePage == null) {
            homePage = new HomePage(this);
        }
        return homePage;
    }

    private BrowsePage browsePage(int mode) {
        if (mode == BrowsePage.MODE_MOVIES) {
            if (movies == null) {
                movies = new BrowsePage(this, BrowsePage.MODE_MOVIES);
            }
            return movies;
        }
        if (mode == BrowsePage.MODE_SERIES) {
            if (seriesPage == null) {
                seriesPage = new BrowsePage(this, BrowsePage.MODE_SERIES);
            }
            return seriesPage;
        }
        if (live == null) {
            live = new BrowsePage(this, BrowsePage.MODE_LIVE);
        }
        return live;
    }

    private void show(Page page) {
        closeDetail(false);
        if (current != page) {
            if (current != null) {
                current.onHide();
                content.removeView(current);
            }
            current = page;
            content.addView(page, new FrameLayout.LayoutParams(MATCH, MATCH));
        }
        page.onShow();
    }

    public void goHome() {
        show(homePage());
    }

    public void openBrowse(int mode) {
        show(browsePage(mode));
    }

    public void openSearch() {
        if (search == null) {
            search = new SearchPage(this);
        }
        show(search);
    }

    public void openSettings() {
        if (settings == null) {
            settings = new SettingsPage(this);
        }
        show(settings);
    }

    public void openProfiles() {
        startActivityForResult(new Intent(this, ProfileActivity.class), REQUEST_PROFILE);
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

    // ------------------------------------------------------------------ playback

    public String profileId() {
        return profileId;
    }

    /** Opens the native player with the given playlist at {@code index}. */
    public void play(List<Media> items, int index) {
        if (items == null || items.isEmpty()) {
            toast("Nada para reproduzir.");
            return;
        }
        PlayerActivity.start(this, items, index, profileId);
    }

    public Media liveMedia(Stream s) {
        Repository repo = Repository.get(this);
        Media m = new Media();
        m.kind = Media.KIND_LIVE;
        m.id = s.id;
        m.title = s.name;
        m.image = s.icon;
        m.url = repo.api().liveUrl(s.id, s.extension);
        m.mime = Media.mimeFor(s.extension, "ts");
        return m;
    }

    public Media movieMedia(Stream s) {
        Repository repo = Repository.get(this);
        Media m = new Media();
        m.kind = Media.KIND_MOVIE;
        m.id = s.id;
        m.title = s.name;
        m.subtitle = s.year == null ? "" : s.year;
        m.image = s.icon;
        m.url = repo.api().vodUrl(s.id, s.extension);
        m.mime = Media.mimeFor(s.extension, "mp4");
        return m;
    }

    public Media episodeMedia(Series series, Episode e) {
        Repository repo = Repository.get(this);
        Media m = new Media();
        m.kind = Media.KIND_EPISODE;
        m.id = e.id;
        m.parentId = series.id;
        m.title = e.title;
        m.subtitle = series.name;
        m.image = e.cover == null || e.cover.length() == 0 ? series.cover : e.cover;
        m.url = repo.api().episodeUrl(e.id, e.extension);
        m.mime = Media.mimeFor(e.extension, "mp4");
        return m;
    }

    // ------------------------------------------------------------------ profile

    private String activeProfileId() {
        Profile p = new ProfileStore(this).active();
        return p == null ? "" : p.id;
    }

    /** Drops every cached list so the pages reload from the server. */
    public void reloadAll() {
        Repository.get(this).invalidate();
        if (homePage != null) {
            homePage.onProfileChanged();
        }
        if (live != null) {
            live.onProfileChanged();
        }
        if (movies != null) {
            movies.onProfileChanged();
        }
        if (seriesPage != null) {
            seriesPage.onProfileChanged();
        }
        if (search != null) {
            search.onProfileChanged();
        }
        if (settings != null) {
            settings.onProfileChanged();
        }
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
            if (homePage != null) {
                homePage.onProfileChanged();
            }
            if (live != null) {
                live.onProfileChanged();
            }
            if (movies != null) {
                movies.onProfileChanged();
            }
            if (seriesPage != null) {
                seriesPage.onProfileChanged();
            }
            if (search != null) {
                search.onProfileChanged();
            }
            if (settings != null) {
                settings.onProfileChanged();
            }
        }
        if (current == null || current == settings) {
            goHome();
        } else {
            current.onShow();
        }
        maybeCheckForUpdates();
    }

    @Override
    protected void onBack() {
        if (detail != null) {
            closeDetail();
            return;
        }
        if (current != null && current != homePage && current.onBack()) {
            return;
        }
        if (current != null && current != homePage) {
            goHome();
            return;
        }
        finish();
    }

    // ------------------------------------------------------------------ updates

    public void maybeCheckForUpdates() {
        if (!Settings.autoUpdate(this)) {
            return;
        }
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

    public void showUpdateDialog(String name, String notes, final String url) {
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
