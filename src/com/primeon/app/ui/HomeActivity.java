package com.primeon.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.primeon.app.App;
import com.primeon.app.model.Episode;
import com.primeon.app.model.History;
import com.primeon.app.model.Media;
import com.primeon.app.model.Profile;
import com.primeon.app.model.ProfileStore;
import com.primeon.app.model.Season;
import com.primeon.app.model.Series;
import com.primeon.app.model.SeriesInfo;
import com.primeon.app.model.Settings;
import com.primeon.app.model.Stream;
import com.primeon.app.net.Repository;
import com.primeon.app.net.UpdateChecker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Single host activity. It shows one page at a time inside a 16:9 frame:
 * <ul>
 * <li>Home (image 1), TV (image 2), Filmes (image 4), Series (image 5), Novos &amp; Recentes,
 * Watch List, Busca and Config;</li>
 * <li>and, on top of the current page, a detail overlay: the movie details or the series
 * seasons / episodes (opened by "Mais informações" on the home screen).</li>
 * <p>
 * Selecting an item (click or OK) opens the native player straight away, in landscape.</p>
 * </ul>
 * The pages are created once and kept, so going back to a screen keeps its scroll position,
 * its filters and its search text.
 */
public class HomeActivity extends BaseActivity {

    private static final int REQUEST_PROFILE = 1;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    private FrameLayout content;
    private HomePage homePage;
    private BrowsePage live;
    private BrowsePage movies;
    private BrowsePage seriesPage;
    private NewReleasesPage newReleases;
    private WatchListPage watchList;
    private SearchPage search;
    private SettingsPage settings;
    private Page current;
    private Page overlay;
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
        // coming back from the player: refresh progress bars, history and Watch List
        if (overlay != null) {
            overlay.onShow();
        } else if (current != null) {
            current.onShow();
        }
    }

    @Override
    protected void onPause() {
        // the live screen has its own player: it must stop when another activity opens
        if (overlay != null) {
            overlay.onHide();
        }
        super.onPause();
    }

    // ------------------------------------------------------------------ pages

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

    private NewReleasesPage newReleasesPage() {
        if (newReleases == null) {
            newReleases = new NewReleasesPage(this);
        }
        return newReleases;
    }

    private WatchListPage watchListPage() {
        if (watchList == null) {
            watchList = new WatchListPage(this);
        }
        return watchList;
    }

    private SearchPage searchPage() {
        if (search == null) {
            search = new SearchPage(this);
        }
        return search;
    }

    private SettingsPage settingsPage() {
        if (settings == null) {
            settings = new SettingsPage(this);
        }
        return settings;
    }

    private void show(Page page) {
        closeOverlay(false);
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

    private void openOverlay(Page page) {
        closeOverlay(false);
        overlay = page;
        if (current != null) {
            current.setVisibility(View.GONE);
        }
        content.addView(page, new FrameLayout.LayoutParams(MATCH, MATCH));
        page.onShow();
    }

    /** Closes the detail overlay and shows the page that was underneath. */
    public void closeDetail() {
        closeOverlay(true);
    }

    private void closeOverlay(boolean refocus) {
        if (overlay == null) {
            return;
        }
        overlay.onHide();
        content.removeView(overlay);
        overlay = null;
        if (current != null) {
            current.setVisibility(View.VISIBLE);
            if (refocus) {
                current.onShow();
            }
        }
    }

    // ------------------------------------------------------------------ navigation

    public void goHome() {
        show(homePage());
    }

    /** Opens the section of the top bar. */
    public void navigate(int section) {
        switch (section) {
            case TopBar.SECTION_TV:
                show(browsePage(BrowsePage.MODE_LIVE));
                break;
            case TopBar.SECTION_MOVIES:
                show(browsePage(BrowsePage.MODE_MOVIES));
                break;
            case TopBar.SECTION_SERIES:
                show(browsePage(BrowsePage.MODE_SERIES));
                break;
            case TopBar.SECTION_NEW:
                show(newReleasesPage());
                break;
            case TopBar.SECTION_WATCHLIST:
                show(watchListPage());
                break;
            default:
                goHome();
                break;
        }
    }

    public void openSearch() {
        show(searchPage());
    }

    public void openSettings() {
        show(settingsPage());
    }

    public void openProfiles() {
        startActivityForResult(new Intent(this, ProfileActivity.class), REQUEST_PROFILE);
    }

    /** Opens the HTML view: the reference page bundled in the app, in a 16:9 WebView. */
    public void openWeb() {
        try {
            startActivity(new Intent(this, WebActivity.class));
        } catch (Throwable error) {
            toast("A interface HTML não está disponível neste aparelho.");
        }
    }

    /** Opens the details of a movie. */
    public void openMovie(Stream movie) {
        if (movie == null) {
            return;
        }
        openOverlay(new MovieDetailPage(this, movie));
    }

    /** Opens the seasons / episodes of a series. */
    public void openSeries(Series series) {
        if (series == null) {
            return;
        }
        openOverlay(new SeriesDetailPage(this, series));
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

    public void playMovie(Stream movie) {
        if (movie == null) {
            return;
        }
        play(Collections.singletonList(movieMedia(movie)), 0);
    }

    /**
     * Opens the player on a live channel. The playlist is made of the channels of the given
     * category (every channel when it is unknown), so CH+ / CH- walk through that list.
     */
    public void playChannel(final Stream channel, final String categoryId) {
        if (channel == null) {
            return;
        }
        Repository.get(this).liveStreams(new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                List<Stream> list = new ArrayList<Stream>();
                if (categoryId != null && categoryId.length() > 0) {
                    for (Stream s : result) {
                        if (categoryId.equals(s.categoryId)) {
                            list.add(s);
                        }
                    }
                }
                int index = indexOf(list, channel.id);
                if (index < 0) {
                    // the channel is not in that category any more: play it among all channels
                    list = new ArrayList<Stream>(result);
                    index = indexOf(list, channel.id);
                }
                List<Media> playlist = new ArrayList<Media>();
                if (index < 0) {
                    playlist.add(liveMedia(channel));
                    index = 0;
                } else {
                    for (Stream s : list) {
                        playlist.add(liveMedia(s));
                    }
                }
                play(playlist, index);
            }

            public void onError(String message) {
                toast(message);
            }
        });
    }

    private static int indexOf(List<Stream> list, int id) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == id) {
                return i;
            }
        }
        return -1;
    }

    /** Plays a series from the last watched episode (or from the first one). */
    public void playSeries(final Series series) {
        if (series == null) {
            return;
        }
        Repository.get(this).seriesInfo(series.id, new Call<SeriesInfo>() {
            public void onResult(SeriesInfo info) {
                List<Media> playlist = new ArrayList<Media>();
                for (Season season : info.seasons) {
                    for (Episode episode : info.episodesOf(season.number)) {
                        playlist.add(episodeMedia(series, episode));
                    }
                }
                if (playlist.isEmpty()) {
                    toast("Esta série ainda não tem episódios.");
                    openSeries(series);
                    return;
                }
                int start = 0;
                for (History.Entry entry : History.load(HomeActivity.this, profileId)) {
                    if (!"e".equals(entry.type) || entry.parentId != series.id) {
                        continue;
                    }
                    for (int i = 0; i < playlist.size(); i++) {
                        if (playlist.get(i).id == entry.id) {
                            start = i;
                            break;
                        }
                    }
                    break;
                }
                play(playlist, start);
            }

            public void onError(String message) {
                toast(message);
                openSeries(series);
            }
        });
    }

    /** Plays one episode with the whole series as playlist (so "next" works). */
    public void playEpisode(final Series series, final int episodeId) {
        if (series == null) {
            return;
        }
        Repository.get(this).seriesInfo(series.id, new Call<SeriesInfo>() {
            public void onResult(SeriesInfo info) {
                List<Media> playlist = new ArrayList<Media>();
                int start = -1;
                for (Season season : info.seasons) {
                    for (Episode episode : info.episodesOf(season.number)) {
                        if (episode.id == episodeId) {
                            start = playlist.size();
                        }
                        playlist.add(episodeMedia(series, episode));
                    }
                }
                if (playlist.isEmpty()) {
                    toast("Esta série ainda não tem episódios.");
                    return;
                }
                play(playlist, start < 0 ? 0 : start);
            }

            public void onError(String message) {
                toast(message);
            }
        });
    }

    /** Replays an item of the history (movie, episode or channel). */
    public void playEntry(final History.Entry entry) {
        if (entry == null || entry.id == 0) {
            return;
        }
        if ("l".equals(entry.type)) {
            Repository.get(this).liveStreams(new Call<List<Stream>>() {
                public void onResult(List<Stream> result) {
                    Stream channel = findStream(result, entry.id);
                    if (channel == null) {
                        toast("Este canal não está mais disponível.");
                        return;
                    }
                    playChannel(channel, "");
                }

                public void onError(String message) {
                    toast(message);
                }
            });
        } else if ("m".equals(entry.type)) {
            Repository.get(this).vodStreams(new Call<List<Stream>>() {
                public void onResult(List<Stream> result) {
                    Stream movie = findStream(result, entry.id);
                    if (movie == null) {
                        toast("Este filme não está mais disponível.");
                        return;
                    }
                    playMovie(movie);
                }

                public void onError(String message) {
                    toast(message);
                }
            });
        } else if ("e".equals(entry.type)) {
            Repository.get(this).series(new Call<List<Series>>() {
                public void onResult(List<Series> result) {
                    Series series = null;
                    for (Series s : result) {
                        if (s.id == entry.parentId) {
                            series = s;
                            break;
                        }
                    }
                    if (series == null) {
                        toast("Esta série não está mais disponível.");
                        return;
                    }
                    playEpisode(series, entry.id);
                }

                public void onError(String message) {
                    toast(message);
                }
            });
        }
    }

    private static Stream findStream(List<Stream> list, int id) {
        if (list == null) {
            return null;
        }
        for (Stream s : list) {
            if (s.id == id) {
                return s;
            }
        }
        return null;
    }

    public Media liveMedia(Stream s) {
        Repository repo = Repository.get(this);
        Media m = new Media();
        m.kind = Media.KIND_LIVE;
        m.id = s.id;
        m.title = s.name;
        m.image = s.icon;
        m.urls = repo.api().liveUrls(s.id, s.extension);
        m.url = m.urls.isEmpty() ? "" : m.urls.get(0);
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
        m.urls = repo.api().vodUrls(s.id, s.extension);
        m.url = m.urls.isEmpty() ? "" : m.urls.get(0);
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
        m.urls = repo.api().episodeUrls(e.id, e.extension);
        m.url = m.urls.isEmpty() ? "" : m.urls.get(0);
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
        profileChanged();
        if (current != null) {
            current.onShow();
        }
    }

    private void profileChanged() {
        // a detail screen belongs to the profile that opened it
        closeOverlay(false);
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
        if (newReleases != null) {
            newReleases.onProfileChanged();
        }
        if (watchList != null) {
            watchList.onProfileChanged();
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
            profileChanged();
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
        if (overlay != null) {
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

    /** Bell button: checks GitHub now and tells the user what it found. */
    public void showNotifications() {
        toast("Verificando atualizações…");
        UpdateChecker.check(new UpdateChecker.Callback() {
            public void onResult(boolean available, String name, int code, String notes, String url) {
                if (isFinishing()) {
                    return;
                }
                if (available) {
                    showUpdateDialog(name, notes, url);
                } else {
                    showDialog("Notificações", "Você está usando a versão mais recente ("
                            + App.VERSION_NAME + ").", "OK", null, null);
                }
            }

            public void onError(String message) {
                if (isFinishing()) {
                    return;
                }
                showDialog("Notificações", "Não foi possível verificar agora.\n\n" + message,
                        "OK", null, null);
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
