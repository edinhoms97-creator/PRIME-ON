package com.primeon.app.ui;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.Tracks;
import androidx.media3.common.VideoSize;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import com.primeon.app.App;
import com.primeon.app.model.Category;
import com.primeon.app.model.History;
import com.primeon.app.model.Media;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Programme;
import com.primeon.app.model.Settings;
import com.primeon.app.model.Stream;
import com.primeon.app.model.WatchList;
import com.primeon.app.net.ImageLoader;
import com.primeon.app.net.Repository;
import com.primeon.app.util.Times;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Live channel screen (reference image 3), restyled with the palette of image 1.
 * <p>
 * Left: the channel list (number, logo, name and the programme that is on now; the channel
 * being watched is a white block with black text). Middle: the playback window with the
 * "Tela cheia", "Watch List" and "Guia" buttons. Right: the channel logo and name, the
 * current programme (title, time range, progress and description) and the next programmes.
 * <p>
 * The window plays the channel with the same native player used in full screen, so the
 * picture is real: choosing another channel switches the stream at once, and "Tela cheia"
 * hands the channel list over to the full-screen player.
 */
public class LivePage extends Page {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private static final float ROW_HEIGHT = 27f;
    private static final float LIST_WIDTH = 232f;
    private static final float VIDEO_WIDTH = 164f;
    private static final float VIDEO_HEIGHT = 92.25f;
    private static final int MAX_RECONNECTS = 3;
    private static final long RECONNECT_MS = 3000L;
    private static final int GUIDE_ROWS = 10;
    private static final int NEXT_ROWS = 4;

    private final FrameLayout body;
    private final Handler handler = new Handler();
    private final String categoryId;
    private final List<Stream> channels = new ArrayList<Stream>();
    private final Map<Integer, Programme> now = new HashMap<Integer, Programme>();
    private final Map<Integer, List<Programme>> guide = new HashMap<Integer, List<Programme>>();
    private final Set<Integer> requested = new HashSet<Integer>();
    private final Set<Integer> guideRequested = new HashSet<Integer>();

    private final ListView list;
    private final ChannelAdapter adapter;
    private final ProgressBar listSpinner;
    private final PlayerView playerView;
    private final ProgressBar buffer;
    private final LinearLayout errorBox;
    private final TextView errorText;
    private TextView clockView;
    private ImageView topLogo;
    private TextView topName;
    private final ImageView logoView;
    private final TextView channelName;
    private final TextView positionView;
    private final ImageView watchIcon;
    private final TextView watchLabel;
    private final TextView nowTitle;
    private final TextView nowTime;
    private final FrameLayout nowTrack;
    private final View nowBar;
    private final TextView nowDescription;
    private final LinearLayout nextBox;

    private Stream current;
    private int currentIndex = -1;
    private ExoPlayer player;
    private MediaItem mediaItem;
    private WatchList watchList;
    private String profileId = "";
    private String categoryName = "";
    private boolean loaded;
    private boolean loading;
    private boolean userPaused;
    private int reconnects;
    /** 0..1: how much of the current programme has already been shown. */
    private float nowFraction;

    private final Runnable clock = new Runnable() {
        public void run() {
            handler.postDelayed(this, 30000L);
            clockView.setText(Times.clock(System.currentTimeMillis()));
            if (current != null && guide.containsKey(current.id)) {
                bindGuide();
            }
        }
    };

    private final Runnable reconnect = new Runnable() {
        public void run() {
            if (player == null || mediaItem == null) {
                return;
            }
            try {
                player.clearMediaItems();
                player.setMediaItem(mediaItem);
                player.prepare();
                player.setPlayWhenReady(!userPaused);
                buffer.setVisibility(View.VISIBLE);
            } catch (Throwable t) {
                playerFailed(t);
            }
        }
    };

    private final Player.Listener listener = new Player.Listener() {
        public void onPlayerError(PlaybackException error) {
            try {
                if (Settings.autoReconnect(home) && reconnects < MAX_RECONNECTS) {
                    reconnects++;
                    buffer.setVisibility(View.VISIBLE);
                    handler.removeCallbacks(reconnect);
                    handler.postDelayed(reconnect, RECONNECT_MS);
                    return;
                }
                showError("Não foi possível reproduzir este canal.");
            } catch (Throwable t) {
                playerFailed(t);
            }
        }

        public void onPlaybackStateChanged(int state) {
            try {
                if (state == Player.STATE_BUFFERING) {
                    buffer.setVisibility(View.VISIBLE);
                } else if (state == Player.STATE_READY) {
                    buffer.setVisibility(View.GONE);
                    errorBox.setVisibility(View.GONE);
                    reconnects = 0;
                } else if (state == Player.STATE_ENDED) {
                    buffer.setVisibility(View.VISIBLE);
                    handler.removeCallbacks(reconnect);
                    handler.postDelayed(reconnect, RECONNECT_MS);
                }
            } catch (Throwable t) {
                playerFailed(t);
            }
        }

        public void onIsPlayingChanged(boolean isPlaying) {
        }

        public void onPlayerErrorChanged(PlaybackException error) {
        }

        public void onTracksChanged(Tracks tracks) {
        }

        public void onVideoSizeChanged(VideoSize videoSize) {
        }
    };

    /**
     * The preview must never close the app: a failure of the player is logged and shown in
     * the error box of the page, and the player is released.
     */
    private void playerFailed(Throwable error) {
        try {
            android.util.Log.e("PrimeOn", "live preview", error);
        } catch (Throwable ignored) {
            // logging must not fail
        }
        try {
            releasePlayer();
        } catch (Throwable ignored) {
            // already released
        }
        try {
            showError("Não foi possível reproduzir este canal. "
                    + "Use o botão de tela cheia para tentar novamente.");
        } catch (Throwable ignored) {
            // the page is not on screen any more
        }
    }

    public LivePage(HomeActivity home, Stream channel, String categoryId) {
        super(home);
        this.current = channel;
        this.categoryId = categoryId == null ? "" : categoryId;

        body = new FrameLayout(home);
        addView(body, new FrameLayout.LayoutParams(MATCH, MATCH));
        body.addView(Backdrop.view(home, Backdrop.KIND_DARK), new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout column = Ui.column(home);
        body.addView(column, new FrameLayout.LayoutParams(MATCH, MATCH));
        column.addView(buildTopBar(), Ui.lp(MATCH, Ui.px(TopBar.HEIGHT)));

        LinearLayout row = Ui.row(home);
        row.setGravity(Gravity.TOP);
        row.setPadding(Ui.px(30), Ui.px(2), Ui.px(12), Ui.px(8));
        column.addView(row, Ui.lp(MATCH, 0, 1f));

        // ---- channel list
        FrameLayout listBox = new FrameLayout(home);
        adapter = new ChannelAdapter();
        list = new ListView(home);
        list.setAdapter(adapter);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setSelector(new ColorDrawable(0x00000000));
        list.setItemsCanFocus(true);
        list.setFocusable(false);
        list.setFocusableInTouchMode(false);
        list.setVerticalScrollBarEnabled(true);
        list.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        list.setClipToPadding(false);
        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView view, int scrollState) {
            }

            public void onScroll(AbsListView view, int firstVisibleItem, int visibleItemCount,
                                 int totalItemCount) {
                requestVisibleEpg();
            }
        });
        listBox.addView(list, new FrameLayout.LayoutParams(MATCH, MATCH));
        listSpinner = Ui.spinner(home);
        FrameLayout.LayoutParams spinnerParams = new FrameLayout.LayoutParams(Ui.px(24), Ui.px(24));
        spinnerParams.gravity = Gravity.CENTER;
        listBox.addView(listSpinner, spinnerParams);
        row.addView(listBox, Ui.lp(Ui.px(LIST_WIDTH), MATCH));

        // ---- playback window
        LinearLayout middle = Ui.column(home);
        LinearLayout.LayoutParams middleParams = Ui.lp(Ui.px(VIDEO_WIDTH), WRAP);
        middleParams.leftMargin = Ui.px(6);
        row.addView(middle, middleParams);

        FrameLayout video = new FrameLayout(home);
        video.setBackgroundColor(Color.BLACK);
        playerView = new PlayerView(home);
        playerView.setUseController(false);
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        playerView.setKeepContentOnPlayerReset(true);
        playerView.setShutterBackgroundColor(Color.BLACK);
        playerView.setUseArtwork(false);
        video.addView(playerView, new FrameLayout.LayoutParams(MATCH, MATCH));

        buffer = Ui.spinner(home);
        FrameLayout.LayoutParams bufferParams = new FrameLayout.LayoutParams(Ui.px(22), Ui.px(22));
        bufferParams.gravity = Gravity.CENTER;
        video.addView(buffer, bufferParams);

        errorBox = Ui.column(home);
        errorBox.setGravity(Gravity.CENTER);
        errorBox.setPadding(Ui.px(8), Ui.px(6), Ui.px(8), Ui.px(6));
        errorBox.setBackgroundColor(0xE6000000);
        errorBox.setVisibility(View.GONE);
        errorText = Ui.label(home, "", 7f, Ui.TEXT_DIM, false);
        errorText.setGravity(Gravity.CENTER);
        Ui.ellipsize(errorText, 3);
        errorBox.addView(errorText, Ui.lp(MATCH, WRAP));
        errorBox.addView(Ui.button(home, "TENTAR", true, new View.OnClickListener() {
            public void onClick(View v) {
                retry();
            }
        }), Ui.pillParams(WRAP, 18));
        video.addView(errorBox, new FrameLayout.LayoutParams(MATCH, MATCH));
        middle.addView(video, Ui.lp(Ui.px(VIDEO_WIDTH), Ui.px(VIDEO_HEIGHT)));

        LinearLayout buttons = Ui.row(home);
        LinearLayout.LayoutParams buttonsParams = Ui.lp(MATCH, Ui.px(30));
        buttonsParams.topMargin = Ui.px(5);
        middle.addView(buttons, buttonsParams);
        buttons.addView(actionButton(IconDrawable.FULLSCREEN, "TELA CHEIA",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        openFullscreen();
                    }
                }), Ui.lp(0, MATCH, 1f));
        LinearLayout watch = actionButton(IconDrawable.BOOKMARK, "WATCH LIST",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        toggleWatchList();
                    }
                });
        watchIcon = (ImageView) watch.getChildAt(0);
        watchLabel = (TextView) watch.getChildAt(1);
        buttons.addView(watch, Ui.lp(0, MATCH, 1f));
        buttons.addView(actionButton(IconDrawable.CLOCK, "GUIA", new View.OnClickListener() {
            public void onClick(View v) {
                openGuide();
            }
        }), Ui.lp(0, MATCH, 1f));

        positionView = Ui.label(home, "", 6.8f, Ui.TEXT_FAINT, false);
        positionView.setGravity(Gravity.CENTER);
        Ui.ellipsize(positionView, 1);
        LinearLayout.LayoutParams positionParams = Ui.lp(MATCH, WRAP);
        positionParams.topMargin = Ui.px(5);
        middle.addView(positionView, positionParams);

        // ---- programme information
        ScrollView scroll = new ScrollView(home);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFocusable(false);
        LinearLayout info = Ui.column(home);
        scroll.addView(info, new FrameLayout.LayoutParams(MATCH, WRAP));

        LinearLayout head = Ui.row(home);
        logoView = new ImageView(home);
        logoView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        head.addView(logoView, Ui.lp(Ui.px(46), Ui.px(18)));
        channelName = Ui.label(home, "", 10f, Ui.TEXT, true);
        Ui.ellipsize(channelName, 2);
        LinearLayout.LayoutParams channelNameParams = Ui.lp(0, WRAP, 1f);
        channelNameParams.leftMargin = Ui.px(6);
        head.addView(channelName, channelNameParams);
        info.addView(head, Ui.lp(MATCH, WRAP));

        TextView nowLabel = Ui.caps(home, "AGORA", 6.2f, Ui.TEXT_FAINT, true, 0.12f);
        LinearLayout.LayoutParams nowLabelParams = Ui.lp(MATCH, WRAP);
        nowLabelParams.topMargin = Ui.px(10);
        info.addView(nowLabel, nowLabelParams);

        nowTitle = Ui.label(home, "", 11.5f, Ui.TEXT, true);
        Ui.ellipsize(nowTitle, 2);
        LinearLayout.LayoutParams nowTitleParams = Ui.lp(MATCH, WRAP);
        nowTitleParams.topMargin = Ui.px(3);
        info.addView(nowTitle, nowTitleParams);

        nowTime = Ui.label(home, "", 7.6f, Ui.TEXT_DIM, false);
        LinearLayout.LayoutParams nowTimeParams = Ui.lp(MATCH, WRAP);
        nowTimeParams.topMargin = Ui.px(3);
        info.addView(nowTime, nowTimeParams);

        nowTrack = new FrameLayout(home);
        nowTrack.setBackgroundColor(0x40FFFFFF);
        nowBar = new View(home);
        nowBar.setBackgroundColor(Color.WHITE);
        nowTrack.addView(nowBar, new FrameLayout.LayoutParams(0, MATCH));
        nowTrack.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                applyProgress();
            }
        });
        LinearLayout.LayoutParams trackParams = Ui.lp(MATCH, Math.max(1, Ui.px(1.6f)));
        trackParams.topMargin = Ui.px(5);
        trackParams.bottomMargin = Ui.px(6);
        info.addView(nowTrack, trackParams);

        nowDescription = Ui.label(home, "", 7.6f, Ui.TEXT_DIM, false);
        nowDescription.setLineSpacing(0f, 1.1f);
        Ui.ellipsize(nowDescription, 9);
        info.addView(nowDescription, Ui.lp(MATCH, WRAP));

        TextView nextLabel = Ui.caps(home, "A SEGUIR", 6.2f, Ui.TEXT_FAINT, true, 0.12f);
        LinearLayout.LayoutParams nextLabelParams = Ui.lp(MATCH, WRAP);
        nextLabelParams.topMargin = Ui.px(12);
        nextLabelParams.bottomMargin = Ui.px(4);
        info.addView(nextLabel, nextLabelParams);

        nextBox = Ui.column(home);
        info.addView(nextBox, Ui.lp(MATCH, WRAP));

        LinearLayout.LayoutParams infoParams = Ui.lp(0, MATCH, 1f);
        infoParams.leftMargin = Ui.px(8);
        row.addView(scroll, infoParams);

        bindChannel();
    }

    protected FrameLayout body() {
        return body;
    }

    // ------------------------------------------------------------------ top bar

    private View buildTopBar() {
        FrameLayout bar = new FrameLayout(home);

        ImageView back = Ui.iconButton(home, IconDrawable.BACK, 12, 22, Color.WHITE);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                home.closeDetail();
            }
        });
        FrameLayout.LayoutParams backParams = new FrameLayout.LayoutParams(Ui.px(22), Ui.px(22));
        backParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        backParams.leftMargin = Ui.px(10);
        bar.addView(back, backParams);

        LinearLayout center = Ui.row(home);
        center.setGravity(Gravity.CENTER);
        topLogo = new ImageView(home);
        topLogo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        center.addView(topLogo, Ui.lp(Ui.px(40), Ui.px(14)));
        topName = Ui.label(home, "", 9.5f, Ui.TEXT, true);
        Ui.ellipsize(topName, 1);
        LinearLayout.LayoutParams nameParams = Ui.lp(WRAP, WRAP);
        nameParams.leftMargin = Ui.px(5);
        center.addView(topName, nameParams);
        FrameLayout.LayoutParams centerParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        centerParams.gravity = Gravity.CENTER;
        bar.addView(center, centerParams);

        LinearLayout right = Ui.row(home);
        TextView live = Ui.caps(home, "AO VIVO", 6.4f, Ui.TEXT_INVERSE, true, 0.1f);
        live.setBackground(Ui.shape(Ui.ACCENT, 2, 0, 0));
        live.setPadding(Ui.px(4), Ui.px(1.5f), Ui.px(4), Ui.px(1.5f));
        right.addView(live, Ui.lp(WRAP, WRAP));
        clockView = Ui.label(home, Times.clock(System.currentTimeMillis()), 8f, Ui.TEXT_DIM,
                false);
        LinearLayout.LayoutParams clockParams = Ui.lp(WRAP, WRAP);
        clockParams.leftMargin = Ui.px(6);
        right.addView(clockView, clockParams);
        FrameLayout.LayoutParams rightParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        rightParams.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        rightParams.rightMargin = Ui.px(12);
        bar.addView(right, rightParams);
        return bar;
    }

    private LinearLayout actionButton(int icon, String label, View.OnClickListener click) {
        LinearLayout b = Ui.column(home);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.px(2), Ui.px(2), Ui.px(2), Ui.px(2));
        b.setBackground(Ui.navBackground());
        b.setFocusable(true);
        b.setFocusableInTouchMode(false);
        b.setClickable(true);
        Ui.hover(b);
        ImageView image = new ImageView(home);
        image.setImageDrawable(new IconDrawable(icon, Ui.TEXT, Ui.px(1.6f)));
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.addView(image, Ui.lp(Ui.px(12), Ui.px(12)));
        TextView text = Ui.caps(home, label, 5.2f, Ui.TEXT_DIM, true, 0.04f);
        LinearLayout.LayoutParams textParams = Ui.lp(WRAP, WRAP);
        textParams.topMargin = Ui.px(2);
        b.addView(text, textParams);
        b.setOnClickListener(click);
        return b;
    }

    // ------------------------------------------------------------------ lifecycle

    public void onShow() {
        Profile p = Repository.get(home).profile();
        profileId = p == null ? "" : p.id;
        watchList = new WatchList(home, profileId);
        updateWatchButton();
        handler.removeCallbacks(clock);
        handler.post(clock);
        if (!loaded && !loading) {
            loadChannels();
        }
        if (player == null) {
            initPlayer();
            startPlayback();
        } else if (!userPaused) {
            try {
                player.play();
            } catch (Throwable t) {
                playerFailed(t);
            }
        }
    }

    public void onHide() {
        handler.removeCallbacks(clock);
        if (player != null) {
            try {
                player.pause();
            } catch (Throwable t) {
                playerFailed(t);
            }
        }
    }

    @Override
    public void onProfileChanged() {
        // the guide and the channel list belong to the previous profile
        now.clear();
        guide.clear();
        requested.clear();
        guideRequested.clear();
        channels.clear();
        loaded = false;
        loading = false;
        adapter.notifyDataSetChanged();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        handler.removeCallbacksAndMessages(null);
        releasePlayer();
    }

    private void initPlayer() {
        try {
            DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                    .setUserAgent(App.USER_AGENT)
                    .setAllowCrossProtocolRedirects(true)
                    .setConnectTimeoutMs(15000)
                    .setReadTimeoutMs(30000);
            player = new ExoPlayer.Builder(home)
                    .setMediaSourceFactory(new DefaultMediaSourceFactory(http))
                    .setHandleAudioBecomingNoisy(true)
                    .build();
            player.addListener(listener);
            playerView.setPlayer(player);
            String audio = Settings.audioLanguage(home);
            if (audio.length() > 0) {
                player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                        .setPreferredAudioLanguage(audio)
                        .build());
            }
        } catch (Throwable t) {
            playerFailed(t);
        }
    }

    private void releasePlayer() {
        if (player == null) {
            return;
        }
        try {
            player.removeListener(listener);
        } catch (Throwable ignored) {
            // already released
        }
        try {
            // detach the surface before releasing the player
            playerView.setPlayer(null);
        } catch (Throwable ignored) {
            // the view is already gone
        }
        try {
            player.release();
        } catch (Throwable ignored) {
            // already released
        }
        player = null;
    }

    // ------------------------------------------------------------------ channels

    private void loadChannels() {
        loading = true;
        listSpinner.setVisibility(View.VISIBLE);
        final Repository repo = Repository.get(home);
        final List<Stream> streams = new ArrayList<Stream>();
        final List<Category> categories = new ArrayList<Category>();
        final String[] error = {null};
        final int[] pending = {2};
        Runnable done = new Runnable() {
            public void run() {
                if (--pending[0] > 0) {
                    return;
                }
                loading = false;
                listSpinner.setVisibility(View.GONE);
                if (error[0] != null) {
                    toast(error[0]);
                    return;
                }
                Set<String> locked = new HashSet<String>();
                categoryName = "";
                for (Category c : categories) {
                    if (c.id.equals(categoryId)) {
                        categoryName = c.name;
                    }
                    if (c.locked && Settings.hideAdult(home)) {
                        locked.add(c.id);
                    }
                }
                channels.clear();
                for (Stream s : streams) {
                    if (categoryId.length() > 0 && !categoryId.equals(s.categoryId)) {
                        continue;
                    }
                    if (locked.contains(s.categoryId)) {
                        continue;
                    }
                    channels.add(s);
                }
                currentIndex = indexOf(current.id);
                if (currentIndex < 0) {
                    // the chosen channel is not in this list: keep it at the top
                    channels.add(0, current);
                    currentIndex = 0;
                }
                loaded = true;
                adapter.notifyDataSetChanged();
                list.setSelection(currentIndex);
                bindChannel();
                focusCurrent();
                requestVisibleEpg();
            }
        };
        repo.liveCategories(new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                categories.clear();
                categories.addAll(result);
                done.run();
            }

            public void onError(String message) {
                done.run();
            }
        });
        repo.liveStreams(new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                streams.clear();
                streams.addAll(result);
                done.run();
            }

            public void onError(String message) {
                error[0] = message;
                done.run();
            }
        });
    }

    private int indexOf(int id) {
        for (int i = 0; i < channels.size(); i++) {
            if (channels.get(i).id == id) {
                return i;
            }
        }
        return -1;
    }

    private void focusCurrent() {
        list.post(new Runnable() {
            public void run() {
                int index = currentIndex - list.getFirstVisiblePosition();
                View child = index >= 0 ? list.getChildAt(index) : null;
                if (child != null) {
                    child.requestFocus();
                } else {
                    Ui.focusFirst(list);
                }
            }
        });
    }

    /** Switches to the channel at {@code index} (wrapping around) and plays it. */
    private void select(int index) {
        if (index < 0 || index >= channels.size()) {
            return;
        }
        current = channels.get(index);
        currentIndex = index;
        refreshVisibleRows();
        startPlayback();
        bindChannel();
    }

    private void bindChannel() {
        if (current == null) {
            return;
        }
        ImageLoader.load(topLogo, current.icon);
        ImageLoader.load(logoView, current.icon);
        topName.setText(current.name);
        channelName.setText(current.name);
        StringBuilder position = new StringBuilder();
        if (loaded) {
            position.append("Canal ").append(currentIndex + 1).append(" de ")
                    .append(channels.size());
            if (categoryName.length() > 0) {
                position.append("  ·  ").append(categoryName);
            }
        }
        positionView.setText(position.toString());
        updateWatchButton();
        bindGuide();
        loadGuide();
    }

    // ------------------------------------------------------------------ guide

    private static Programme currentOf(List<Programme> list) {
        if (list == null) {
            return null;
        }
        long time = System.currentTimeMillis();
        for (Programme p : list) {
            if (p.isCurrent(time)) {
                return p;
            }
        }
        for (Programme p : list) {
            if (p.nowPlaying) {
                return p;
            }
        }
        return null;
    }

    /** Asks the server for the programme of every row that is on screen. */
    private void requestVisibleEpg() {
        if (!loaded) {
            return;
        }
        int first = list.getFirstVisiblePosition();
        int last = list.getLastVisiblePosition();
        for (int i = first; i <= last && i < channels.size(); i++) {
            if (i < 0) {
                continue;
            }
            final int id = channels.get(i).id;
            if (!requested.add(id)) {
                continue;
            }
            Repository.get(home).shortEpg(id, new Call<List<Programme>>() {
                public void onResult(List<Programme> result) {
                    Programme programme = currentOf(result);
                    if (programme != null) {
                        now.put(id, programme);
                        refreshVisibleRows();
                    }
                }

                public void onError(String message) {
                    // channels without guide: the row shows only the name
                }
            });
        }
    }

    private void loadGuide() {
        final int id = current.id;
        if (guide.containsKey(id) || !guideRequested.add(id)) {
            // already loaded (or being loaded) for this channel
            return;
        }
        Repository.get(home).epg(id, new Call<List<Programme>>() {
            public void onResult(List<Programme> result) {
                guide.put(id, result);
                Programme programme = currentOf(result);
                if (programme != null) {
                    now.put(id, programme);
                    refreshVisibleRows();
                }
                if (current != null && current.id == id) {
                    bindGuide();
                }
            }

            public void onError(String message) {
                guide.put(id, new ArrayList<Programme>());
                if (current != null && current.id == id) {
                    bindGuide();
                }
            }
        });
    }

    private void bindGuide() {
        List<Programme> list = guide.get(current.id);
        long time = System.currentTimeMillis();
        Programme playing = null;
        List<Programme> next = new ArrayList<Programme>();
        if (list != null) {
            int index = -1;
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).isCurrent(time)) {
                    index = i;
                    break;
                }
            }
            if (index < 0) {
                for (int i = 0; i < list.size(); i++) {
                    if (list.get(i).nowPlaying) {
                        index = i;
                        break;
                    }
                }
            }
            if (index >= 0) {
                playing = list.get(index);
                for (int i = index + 1; i < list.size() && next.size() < NEXT_ROWS; i++) {
                    next.add(list.get(i));
                }
            } else {
                for (int i = 0; i < list.size() && next.size() < NEXT_ROWS; i++) {
                    next.add(list.get(i));
                }
            }
        }

        if (playing != null) {
            nowTitle.setText(playing.title);
            nowTime.setText(Times.range(playing.start, playing.stop));
            nowTime.setVisibility(View.VISIBLE);
            nowDescription.setText(playing.description);
            nowDescription.setVisibility(playing.description.length() > 0 ? View.VISIBLE : View.GONE);
            nowTrack.setVisibility(View.VISIBLE);
            nowFraction = playing.hasTimes()
                    ? Math.max(0f, Math.min(1f,
                    (time - playing.start) / (float) (playing.stop - playing.start)))
                    : 0f;
            applyProgress();
        } else {
            nowTitle.setText(list == null ? "Carregando programação…" : "Programação indisponível");
            nowTime.setVisibility(View.GONE);
            nowDescription.setVisibility(View.GONE);
            nowTrack.setVisibility(View.GONE);
        }

        nextBox.removeAllViews();
        for (Programme p : next) {
            LinearLayout item = Ui.column(home);
            LinearLayout line = Ui.row(home);
            TextView hour = Ui.label(home, Times.clock(p.start), 7.2f, Ui.TEXT_FAINT, false);
            line.addView(hour, Ui.lp(Ui.px(26), WRAP));
            TextView title = Ui.label(home, p.title, 8f, Ui.TEXT, true);
            Ui.ellipsize(title, 1);
            line.addView(title, Ui.lp(0, WRAP, 1f));
            item.addView(line, Ui.lp(MATCH, WRAP));
            if (p.description.length() > 0) {
                TextView description = Ui.label(home, p.description, 6.8f, Ui.TEXT_DIM, false);
                Ui.ellipsize(description, 2);
                LinearLayout.LayoutParams descriptionParams = Ui.lp(MATCH, WRAP);
                descriptionParams.leftMargin = Ui.px(26);
                descriptionParams.topMargin = Ui.px(1);
                item.addView(description, descriptionParams);
            }
            LinearLayout.LayoutParams itemParams = Ui.lp(MATCH, WRAP);
            itemParams.bottomMargin = Ui.px(5);
            nextBox.addView(item, itemParams);
        }
    }

    /** Sizes the white bar that shows how far the current programme has gone. */
    private void applyProgress() {
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) nowBar.getLayoutParams();
        params.width = Math.round(nowTrack.getWidth() * nowFraction);
        nowBar.setLayoutParams(params);
    }

    private void openGuide() {
        List<Programme> list = guide.get(current.id);
        if (list == null || list.isEmpty()) {
            toast("Programação indisponível para este canal.");
            return;
        }
        long time = System.currentTimeMillis();
        int first = 0;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).isCurrent(time) || list.get(i).nowPlaying) {
                first = i;
                break;
            }
        }
        final List<Programme> shown = new ArrayList<Programme>();
        String[] labels = new String[Math.min(GUIDE_ROWS, list.size() - first)];
        for (int i = 0; i < labels.length; i++) {
            Programme p = list.get(first + i);
            shown.add(p);
            labels[i] = Times.clock(p.start) + "   " + p.title;
        }
        home.showMenu("Guia • " + current.name, labels, 0, new BaseActivity.MenuCallback() {
            public void onSelect(int index) {
                Programme p = shown.get(index);
                StringBuilder message = new StringBuilder();
                if (p.description.length() > 0) {
                    message.append(p.description).append("\n\n");
                }
                message.append(Times.range(p.start, p.stop));
                home.showDialog(p.title, message.toString(), "OK", null, null);
            }
        });
    }

    // ------------------------------------------------------------------ playback

    private void startPlayback() {
        if (player == null || current == null) {
            return;
        }
        reconnects = 0;
        userPaused = false;
        handler.removeCallbacks(reconnect);
        try {
            Media m = home.liveMedia(current);
            if (m == null || m.url == null || m.url.length() == 0) {
                showError("Este canal não tem um endereço de reprodução.");
                return;
            }
            MediaItem.Builder item = new MediaItem.Builder()
                    .setUri(m.url)
                    .setMediaId(m.type() + ":" + m.id);
            if (m.mime != null && m.mime.length() > 0) {
                item.setMimeType(m.mime);
            }
            mediaItem = item.build();
            player.setMediaItem(mediaItem);
            player.prepare();
            player.setPlayWhenReady(true);
            buffer.setVisibility(View.VISIBLE);
            errorBox.setVisibility(View.GONE);
            History.record(home, profileId, m, 0, 0);
        } catch (Throwable t) {
            playerFailed(t);
        }
    }

    private void showError(String message) {
        errorText.setText(message);
        errorBox.setVisibility(View.VISIBLE);
        buffer.setVisibility(View.GONE);
    }

    private void retry() {
        errorBox.setVisibility(View.GONE);
        reconnects = 0;
        if (player == null) {
            // the preview was released after a failure: build it again
            initPlayer();
            startPlayback();
            return;
        }
        reconnect.run();
    }

    private void togglePlay() {
        if (player == null) {
            return;
        }
        try {
            if (player.isPlaying()) {
                player.pause();
                userPaused = true;
            } else {
                player.play();
                userPaused = false;
            }
        } catch (Throwable t) {
            playerFailed(t);
        }
    }

    /** Hands the channel list over to the full-screen player, on the current channel. */
    private void openFullscreen() {
        if (current == null || channels.isEmpty()) {
            return;
        }
        try {
            List<Media> playlist = new ArrayList<Media>(channels.size());
            int start = 0;
            for (Stream s : channels) {
                if (s.id == current.id) {
                    start = playlist.size();
                }
                Media m = home.liveMedia(s);
                if (m != null) {
                    playlist.add(m);
                }
            }
            if (playlist.isEmpty()) {
                toast("Nenhum canal desta lista pode ser reproduzido.");
                return;
            }
            home.play(playlist, Math.min(start, playlist.size() - 1));
        } catch (Throwable t) {
            android.util.Log.e("PrimeOn", "open fullscreen", t);
            toast("Não foi possível abrir o reprodutor.");
        }
    }

    private void toggleWatchList() {
        if (current == null || watchList == null) {
            return;
        }
        boolean added = watchList.toggle(WatchList.TYPE_LIVE, current.id);
        updateWatchButton();
        toast(added ? "Canal adicionado à Watch List" : "Canal removido da Watch List");
    }

    private void updateWatchButton() {
        boolean inList = current != null && watchList != null
                && watchList.has(WatchList.TYPE_LIVE, current.id);
        watchIcon.setImageDrawable(new IconDrawable(
                inList ? IconDrawable.BOOKMARK_FILLED : IconDrawable.BOOKMARK, Ui.TEXT, Ui.px(1.6f)));
        watchLabel.setText(inList ? "NA WATCH LIST" : "WATCH LIST");
    }

    /** Keys that work anywhere on this screen (remote control and keyboard). */
    public boolean handleKey(int keyCode) {
        if (channels.isEmpty()) {
            return false;
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_CHANNEL_UP:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                select((currentIndex + 1) % channels.size());
                return true;
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                select((currentIndex - 1 + channels.size()) % channels.size());
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                togglePlay();
                return true;
            case KeyEvent.KEYCODE_GUIDE:
            case KeyEvent.KEYCODE_INFO:
                openGuide();
                return true;
            case KeyEvent.KEYCODE_F:
                openFullscreen();
                return true;
            default:
                return false;
        }
    }

    // ------------------------------------------------------------------ channel rows

    private void refreshVisibleRows() {
        int first = list.getFirstVisiblePosition();
        for (int i = 0; i < list.getChildCount(); i++) {
            int position = first + i;
            View child = list.getChildAt(i);
            if (child != null && position >= 0 && position < channels.size()) {
                adapter.bind(child, position);
            }
        }
    }

    private static final class Holder {
        FrameLayout root;
        View box;
        TextView number;
        ImageView logo;
        TextView name;
        TextView programme;
        View border;
        boolean selected;

        void apply(boolean focused) {
            box.setBackgroundColor(selected ? Ui.ACCENT : (focused ? 0xFF1E1E1E : 0x00000000));
            number.setTextColor(selected ? 0xFF3A3A3A : Ui.TEXT_FAINT);
            name.setTextColor(selected ? Ui.TEXT_INVERSE : Ui.TEXT);
            programme.setTextColor(selected ? 0xFF3A3A3A : Ui.TEXT_DIM);
            border.setVisibility(focused ? View.VISIBLE : View.GONE);
        }
    }

    private final class ChannelAdapter extends BaseAdapter {

        public int getCount() {
            return channels.size();
        }

        public Object getItem(int position) {
            return channels.get(position);
        }

        public long getItemId(int position) {
            return position;
        }

        public View getView(int position, View convertView, ViewGroup parent) {
            Holder h;
            if (convertView == null) {
                h = new Holder();
                h.root = new FrameLayout(home);
                h.root.setLayoutParams(new AbsListView.LayoutParams(MATCH, Ui.px(ROW_HEIGHT)));

                h.box = new View(home);
                FrameLayout.LayoutParams boxParams = new FrameLayout.LayoutParams(MATCH, MATCH);
                boxParams.rightMargin = Ui.px(5);
                boxParams.topMargin = Ui.px(1.5f);
                boxParams.bottomMargin = Ui.px(1.5f);
                h.root.addView(h.box, boxParams);

                h.number = Ui.label(home, "", 7.6f, Ui.TEXT_FAINT, false);
                h.number.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                FrameLayout.LayoutParams numberParams = new FrameLayout.LayoutParams(Ui.px(22), MATCH);
                numberParams.leftMargin = Ui.px(4);
                h.root.addView(h.number, numberParams);

                h.logo = new ImageView(home);
                h.logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
                FrameLayout.LayoutParams logoParams = new FrameLayout.LayoutParams(Ui.px(32),
                        Ui.px(18));
                logoParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
                logoParams.leftMargin = Ui.px(30);
                h.root.addView(h.logo, logoParams);

                h.name = Ui.label(home, "", 8.4f, Ui.TEXT, true);
                Ui.ellipsize(h.name, 1);
                FrameLayout.LayoutParams nameParams = new FrameLayout.LayoutParams(MATCH, WRAP);
                nameParams.gravity = Gravity.START | Gravity.TOP;
                nameParams.leftMargin = Ui.px(67);
                nameParams.rightMargin = Ui.px(9);
                nameParams.topMargin = Ui.px(5);
                h.root.addView(h.name, nameParams);

                h.programme = Ui.label(home, "", 6.8f, Ui.TEXT_DIM, false);
                Ui.ellipsize(h.programme, 1);
                FrameLayout.LayoutParams programmeParams = new FrameLayout.LayoutParams(MATCH, WRAP);
                programmeParams.gravity = Gravity.START | Gravity.BOTTOM;
                programmeParams.leftMargin = Ui.px(67);
                programmeParams.rightMargin = Ui.px(9);
                programmeParams.bottomMargin = Ui.px(5);
                h.root.addView(h.programme, programmeParams);

                h.border = new View(home);
                h.border.setBackground(Ui.shape(0x00000000, 1.5f, Color.WHITE, 1.2f));
                h.border.setVisibility(View.GONE);
                FrameLayout.LayoutParams borderParams = new FrameLayout.LayoutParams(MATCH, MATCH);
                borderParams.rightMargin = Ui.px(3.5f);
                h.root.addView(h.border, borderParams);

                h.root.setFocusable(true);
                h.root.setFocusableInTouchMode(false);
                h.root.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                    public void onFocusChange(View v, boolean hasFocus) {
                        ((Holder) v.getTag()).apply(hasFocus);
                    }
                });
                Ui.hover(h.root);
                convertView = h.root;
                convertView.setTag(h);
            } else {
                h = (Holder) convertView.getTag();
            }
            bind(convertView, position);
            return convertView;
        }

        void bind(View convertView, final int position) {
            Holder h = (Holder) convertView.getTag();
            Stream s = channels.get(position);
            h.selected = current != null && s.id == current.id;
            h.number.setText(String.valueOf(s.num > 0 ? s.num : position + 1));
            h.name.setText(s.name);
            Programme programme = now.get(s.id);
            h.programme.setText(programme == null ? "" : programme.title);
            h.programme.setVisibility(programme == null ? View.GONE : View.VISIBLE);
            ImageLoader.load(h.logo, s.icon);
            h.apply(convertView.isFocused());
            convertView.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (channels.get(position).id == current.id) {
                        // clicking the channel that is already playing opens it full screen
                        openFullscreen();
                    } else {
                        select(position);
                    }
                }
            });
        }
    }
}
