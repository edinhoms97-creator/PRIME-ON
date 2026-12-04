package com.primeon.app.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.TrackGroup;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.media3.common.VideoSize;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import com.primeon.app.App;
import com.primeon.app.model.WatchList;
import com.primeon.app.model.History;
import com.primeon.app.model.Media;
import com.primeon.app.model.Settings;
import com.primeon.app.net.HlsStream;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Native player (Media3 / ExoPlayer, no WebView and no external app).
 * <p>
 * Live TV: D-pad up/down or CH+/CH- switch channels. Movies and episodes: D-pad left/right
 * seek 10 s, the progress bar can be dragged by touch, the position is saved and resumed.
 * MENU (or a long press on OK, or the on-screen buttons) opens the options panel with audio
 * tracks, subtitles, quality / bitrate limit and the aspect modes Fit, Fill, Zoom, 16:9, 4:3.
 * <p>
 * Every item carries a list of addresses (the container the panel announced, then the usual
 * Xtream outputs); the player moves to the next one by itself when a format fails or the
 * server takes too long to answer. HLS playlists are played through {@link HlsStream}.
 * <p>
 * Nothing in this screen may close the app: the playlist is kept in memory and in a file (so
 * it survives a process restart), every call to the player is checked against its state and
 * every callback, key and lifecycle method is guarded. A stream, network or decoder failure
 * shows a message with "Tentar novamente", "Próximo canal" and "Voltar"; an unexpected
 * failure is logged and shown the same way instead of crashing.
 */
public class PlayerActivity extends BaseActivity {

    public static final String EXTRA_INDEX = "index";
    public static final String EXTRA_PROFILE = "profile";

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private static final long SEEK_MS = 10000L;
    private static final long CONTROLS_MS = 4500L;
    private static final long INFO_MS = 1800L;
    private static final long LONG_PRESS_MS = 650L;
    private static final long BUFFER_TIMEOUT_MS = 25000L;
    private static final long STALL_TIMEOUT_MS = 15000L;
    private static final int MAX_RECONNECTS = 4;
    /** A failure this soon after an address was opened means the format itself is refused. */
    private static final long CANDIDATE_WINDOW_MS = 20000L;
    /** An address that buffers for this long is dropped in favour of the next one. */
    private static final long CANDIDATE_TIMEOUT_MS = 12000L;
    /** Upper bound of the playlist written to the cache (keeps the file small). */
    private static final int MAX_SAVED = 3000;
    private static final String CACHE_VERSION = "v";
    private static final String PLAYLIST_FILE = "player_playlist.json";
    private static final String TAG = "PrimeOn";

    private static final int[] BITRATES = {-1, 2000000, 4000000, 8000000, 16000000};
    private static final String[] BITRATE_NAMES = {
            "Sem limite", "2 Mbps", "4 Mbps", "8 Mbps", "16 Mbps"
    };

    private static final int SECTION_AUDIO = 0;
    private static final int SECTION_SUBTITLES = 1;
    private static final int SECTION_QUALITY = 2;
    private static final int SECTION_BITRATE = 3;
    private static final int SECTION_ASPECT = 4;
    private static final int SECTION_COUNT = 5;

    /** Playlist handed over by the caller (the list can hold thousands of channels). */
    private static List<Media> pendingPlaylist;

    private final Handler handler = new Handler();
    private final List<Media> items = new ArrayList<Media>();

    private int index;
    private String profileId = "";
    private WatchList watchList;
    private ExoPlayer player;
    private PlayerView playerView;
    private MediaItem mediaItem;
    private Media current;
    private Tracks tracks;
    private boolean isLive;
    private boolean wasPlaying;
    private boolean userPaused;
    private boolean ended;
    private boolean reconnecting;
    private boolean optionsOpen;
    private boolean videoAuto = true;
    private boolean dragging;
    private int maxBitrate = -1;
    private int aspectMode;
    private int reconnects;
    /** Addresses of the current item, best first, and the one being played. */
    private final List<String> candidates = new ArrayList<String>();
    private int attempt;
    private long attemptStartedAt;
    private int optionsSection;
    private long controlsUntil;
    private long infoUntil;
    private long bufferingSince;
    private long lastPlayingAt;
    private long lastSave;
    private int consumedKey = -1;
    private boolean longPressArmed;

    private View touchLayer;
    private LinearLayout topBar;
    private LinearLayout bottomBar;
    private LinearLayout bufferBox;
    private TextView statusView;
    private TextView titleView;
    private TextView subtitleView;
    private TextView liveBadge;
    private TextView positionView;
    private TextView durationView;
    private TextView channelPosition;
    private TextView infoView;
    private SeekBar seekBar;
    private ImageView playIcon;
    private ImageView prevIcon;
    private ImageView nextIcon;
    private ImageView favIcon;
    private View prevButton;
    private View nextButton;
    private View back10Button;
    private View fwd10Button;
    private View favButton;
    private FrameLayout bigPlay;
    private LinearLayout timeRow;
    private LinearLayout liveRow;
    private LinearLayout optionsPanel;
    private LinearLayout optionsList;
    private LinearLayout errorBox;
    private TextView errorText;
    private FrameLayout retryButton;
    private FrameLayout nextChannelButton;
    private FrameLayout backButton;
    /** Position a movie or episode was resumed from; cleared once it has been checked. */
    private long resumeStart;

    private final Player.Listener listener = new Player.Listener() {
        public void onPlayerError(PlaybackException error) {
            try {
                handleError(error);
            } catch (Throwable t) {
                recover(t);
            }
        }

        public void onPlaybackStateChanged(int state) {
            try {
                if (state == Player.STATE_BUFFERING) {
                    if (bufferingSince == 0) {
                        bufferingSince = System.currentTimeMillis();
                    }
                    showBuffer("Carregando…");
                } else if (state == Player.STATE_READY) {
                    bufferingSince = 0;
                    reconnects = 0;
                    reconnecting = false;
                    hideBuffer();
                    lastPlayingAt = System.currentTimeMillis();
                    dropStaleResume();
                    applyAspect();
                } else if (state == Player.STATE_ENDED) {
                    bufferingSince = 0;
                    hideBuffer();
                    if (isLive) {
                        if (System.currentTimeMillis() - attemptStartedAt < CANDIDATE_WINDOW_MS
                                && nextCandidate("A transmissão encerrou. Tentando outro formato…")) {
                            return;
                        }
                        scheduleReconnect("A transmissão terminou. Reconectando…");
                    } else {
                        ended = true;
                        userPaused = true;
                        if (current != null) {
                            History.remove(PlayerActivity.this, profileId, current.type(),
                                    current.id);
                        }
                        showControls();
                        updatePlayIcon();
                    }
                }
            } catch (Throwable t) {
                recover(t);
            }
        }

        public void onIsPlayingChanged(boolean playing) {
            try {
                if (playing) {
                    lastPlayingAt = System.currentTimeMillis();
                }
                updatePlayIcon();
            } catch (Throwable t) {
                recover(t);
            }
        }

        public void onTracksChanged(Tracks newTracks) {
            try {
                tracks = newTracks;
                if (optionsOpen) {
                    rebuildOptions();
                }
            } catch (Throwable t) {
                recover(t);
            }
        }

        public void onVideoSizeChanged(VideoSize videoSize) {
            try {
                applyAspect();
            } catch (Throwable t) {
                recover(t);
            }
        }

        public void onPlayerErrorChanged(PlaybackException error) {
        }
    };

    private final Runnable reconnectRunnable = new Runnable() {
        public void run() {
            try {
                reconnect();
            } catch (Throwable t) {
                recover(t);
            }
        }
    };

    private final Runnable tick = new Runnable() {
        public void run() {
            handler.postDelayed(this, 500L);
            if (player == null) {
                return;
            }
            try {
                long now = System.currentTimeMillis();
                boolean error = errorBox.getVisibility() == View.VISIBLE;
                refreshControls();
                if (now > infoUntil) {
                    infoView.setVisibility(View.GONE);
                }
                if (!isLive && !dragging) {
                    updateProgress();
                }
                if (now - lastSave > 5000L) {
                    lastSave = now;
                    saveProgress();
                }
                if (error || optionsOpen) {
                    return;
                }
                int state = player.getPlaybackState();
                if (state == Player.STATE_BUFFERING && bufferingSince > 0
                        && now - bufferingSince > CANDIDATE_TIMEOUT_MS
                        && attempt + 1 < candidates.size() && !reconnecting) {
                    nextCandidate("O servidor demorou. Tentando outro formato…");
                } else if (state == Player.STATE_BUFFERING && bufferingSince > 0
                        && now - bufferingSince > BUFFER_TIMEOUT_MS) {
                    scheduleReconnect("A conexão travou. Reconectando…");
                } else if (state == Player.STATE_READY && player.getPlayWhenReady()
                        && !player.isPlaying() && !userPaused
                        && now - lastPlayingAt > STALL_TIMEOUT_MS) {
                    scheduleReconnect("A reprodução parou. Reconectando…");
                }
            } catch (Throwable t) {
                recover(t);
            }
        }
    };

    /** Opens the player with a playlist; the list is passed in memory, not through the Intent. */
    public static void start(Activity from, List<Media> playlist, int startIndex, String profile) {
        pendingPlaylist = playlist;
        savePlaylist(from, playlist, startIndex);
        Intent intent = new Intent(from, PlayerActivity.class);
        intent.putExtra(EXTRA_INDEX, startIndex);
        intent.putExtra(EXTRA_PROFILE, profile);
        try {
            from.startActivity(intent);
        } catch (Throwable t) {
            pendingPlaylist = null;
            Log.e(TAG, "start", t);
            if (from instanceof BaseActivity) {
                ((BaseActivity) from).toast("Não foi possível abrir o reprodutor.");
            }
        }
    }

    /**
     * The playlist is also written to the cache, so the player can be rebuilt after the
     * process was restarted by the system (the Intent cannot carry thousands of channels).
     */
    private static void savePlaylist(Context context, List<Media> playlist, int startIndex) {
        try {
            if (playlist == null || context == null) {
                return;
            }
            // a very long list is cut around the item being played
            int size = playlist.size();
            int from = 0;
            if (size > MAX_SAVED) {
                from = Math.max(0, Math.min(size - MAX_SAVED, startIndex - MAX_SAVED / 2));
            }
            int count = Math.min(size - from, MAX_SAVED);
            JSONArray array = new JSONArray();
            for (int i = from; i < from + count; i++) {
                Media m = playlist.get(i);
                if (m == null) {
                    continue;
                }
                JSONObject o = new JSONObject();
                o.put("k", m.kind);
                o.put("i", m.id);
                o.put("p", m.parentId);
                o.put("t", m.title == null ? "" : m.title);
                o.put("s", m.subtitle == null ? "" : m.subtitle);
                o.put("u", m.url == null ? "" : m.url);
                JSONArray urls = new JSONArray();
                if (m.urls != null) {
                    for (int u = 0; u < m.urls.size(); u++) {
                        String url = m.urls.get(u);
                        if (url != null && url.length() > 0) {
                            urls.put(url);
                        }
                    }
                }
                o.put("a", urls);
                o.put("m", m.mime == null ? "" : m.mime);
                o.put("g", m.image == null ? "" : m.image);
                array.put(o);
            }
            JSONObject root = new JSONObject();
            root.put(CACHE_VERSION, 1);
            root.put("o", from);
            root.put("l", array);
            FileOutputStream out = new FileOutputStream(new File(context.getCacheDir(),
                    PLAYLIST_FILE));
            try {
                out.write(root.toString().getBytes("UTF-8"));
            } finally {
                out.close();
            }
        } catch (Throwable t) {
            // the in-memory copy is enough for this session
            Log.w(TAG, "playlist not saved: " + t);
        }
    }

    /** The playlist read back from the cache and the position its first item had. */
    private static final class Restored {
        final List<Media> items;
        final int offset;

        Restored(List<Media> items, int offset) {
            this.items = items;
            this.offset = offset;
        }
    }

    private static Restored readPlaylist(Context context) {
        try {
            File file = new File(context.getCacheDir(), PLAYLIST_FILE);
            if (!file.exists()) {
                return null;
            }
            StringBuilder sb = new StringBuilder();
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(new FileInputStream(file), "UTF-8"));
            try {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            } finally {
                reader.close();
            }
            String raw = sb.toString();
            JSONArray array;
            int offset = 0;
            if (raw.startsWith("[")) {
                array = new JSONArray(raw);
            } else {
                JSONObject root = new JSONObject(raw);
                array = root.optJSONArray("l");
                offset = root.optInt("o", 0);
                if (array == null) {
                    return null;
                }
            }
            List<Media> list = new ArrayList<Media>(array.length());
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Media m = new Media();
                m.kind = o.optInt("k");
                m.id = o.optInt("i");
                m.parentId = o.optInt("p");
                m.title = o.optString("t", "");
                m.subtitle = o.optString("s", "");
                m.url = o.optString("u", "");
                JSONArray urls = o.optJSONArray("a");
                if (urls != null) {
                    for (int u = 0; u < urls.length(); u++) {
                        String url = urls.optString(u, "");
                        if (url.length() > 0 && !m.urls.contains(url)) {
                            m.urls.add(url);
                        }
                    }
                }
                if (m.urls.isEmpty() && m.url.length() > 0) {
                    m.urls.add(m.url);
                }
                m.mime = o.optString("m", "");
                if (m.mime.length() == 0) {
                    m.mime = null;
                }
                m.image = o.optString("g", "");
                list.add(m);
            }
            return list.isEmpty() ? null : new Restored(list, offset);
        } catch (Throwable t) {
            Log.w(TAG, "playlist not restored: " + t);
            return null;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            Ui.init(this);

            List<Media> playlist = pendingPlaylist;
            pendingPlaylist = null;
            index = getIntent().getIntExtra(EXTRA_INDEX, 0);
            profileId = getIntent().getStringExtra(EXTRA_PROFILE);
            profileId = profileId == null ? "" : profileId;
            boolean restored = false;
            if (playlist == null || playlist.isEmpty()) {
                // the process was restarted: the list comes back from the file
                Restored cached = readPlaylist(this);
                if (cached != null) {
                    playlist = cached.items;
                    index -= cached.offset;
                    restored = true;
                }
            }

            setupContent(buildUi());
            root.post(new Runnable() {
                public void run() {
                    try {
                        applyAspect();
                    } catch (Throwable t) {
                        recover(t);
                    }
                }
            });
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

            if (playlist == null || playlist.isEmpty()) {
                // nothing to play: explain it instead of closing the screen
                showError("Não foi possível recuperar a lista de reprodução. "
                        + "Volte e abra o item novamente.");
                retryButton.setVisibility(View.GONE);
                nextChannelButton.setVisibility(View.GONE);
                backButton.requestFocus();
                return;
            }
            items.addAll(playlist);
            if (index < 0 || index >= items.size()) {
                index = 0;
            }
            watchList = new WatchList(this, profileId);
            aspectMode = Settings.aspect(this);

            initPlayer();
            load();
            handler.post(tick);
            if (restored) {
                info("Lista de reprodução restaurada.");
            }
        } catch (Throwable t) {
            fail(t);
        }
    }

    // ------------------------------------------------------------------ safety

    /** Runs {@code action}; a failure is contained and shown in the error panel. */
    private void safe(Runnable action) {
        try {
            action.run();
        } catch (Throwable t) {
            recover(t);
        }
    }

    /** A failure inside the player: log it and show the friendly panel (never crash). */
    private void recover(Throwable error) {
        try {
            Log.e(TAG, "player", error);
        } catch (Throwable ignored) {
            // logging must not fail either
        }
        if (errorBox != null && errorBox.getVisibility() != View.VISIBLE) {
            try {
                showError("Ocorreu um erro inesperado no reprodutor. "
                        + "Tente novamente ou volte.");
            } catch (Throwable ignored) {
                // the panel could not be shown: the screen stays as it is
            }
        }
    }

    /** A failure while the screen was being built: free the player and explain it. */
    private void fail(Throwable error) {
        try {
            Log.e(TAG, "player start", error);
            if (player != null) {
                try {
                    player.release();
                } catch (Throwable ignored) {
                    // already released
                }
                player = null;
            }
        } catch (Throwable ignored) {
            // nothing else to do
        }
        if (errorBox != null) {
            try {
                showError("Ocorreu um erro inesperado ao abrir o reprodutor.");
                retryButton.setVisibility(View.GONE);
                nextChannelButton.setVisibility(View.GONE);
                backButton.requestFocus();
            } catch (Throwable ignored) {
                finish();
            }
        } else {
            try {
                toast("Não foi possível abrir o reprodutor.");
            } catch (Throwable ignored) {
                // no window yet
            }
            finish();
        }
    }

    /** True when the player has a media item and can report position and duration. */
    private boolean ready() {
        return player != null && player.getPlaybackState() != Player.STATE_IDLE;
    }

    /**
     * A saved position that is past the end of the file (the file changed, or the position
     * belongs to another item) would end the playback at once: start over instead.
     */
    private void dropStaleResume() {
        long start = resumeStart;
        resumeStart = 0;
        if (start <= 0 || player == null || isLive) {
            return;
        }
        long duration = player.getDuration();
        if (duration > 0 && start >= duration - 10000L) {
            player.seekTo(0);
            info("A posição salva não existe mais. Recomeçando.");
        }
    }

    // ------------------------------------------------------------------ UI

    private FrameLayout buildUi() {
        final FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.BLACK);

        playerView = new PlayerView(this);
        playerView.setBackgroundColor(Color.BLACK);
        playerView.setUseController(false);
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        playerView.setKeepContentOnPlayerReset(true);
        playerView.setShutterBackgroundColor(Color.BLACK);
        playerView.setUseArtwork(false);
        frame.addView(playerView, new FrameLayout.LayoutParams(MATCH, MATCH));

        touchLayer = new View(this);
        touchLayer.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                safe(new Runnable() {
                    public void run() {
                        if (optionsOpen) {
                            closeOptions();
                        } else {
                            toggleControls();
                        }
                    }
                });
            }
        });
        frame.addView(touchLayer, new FrameLayout.LayoutParams(MATCH, MATCH));

        // big play button, shown in the middle of the picture while the video is paused
        bigPlay = new FrameLayout(this);
        ImageView bigGlyph = new ImageView(this);
        bigGlyph.setImageDrawable(new IconDrawable(IconDrawable.PLAY, Color.WHITE, 0));
        bigGlyph.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        bigGlyph.setPadding(Ui.px(11), Ui.px(11), Ui.px(11), Ui.px(11));
        bigPlay.addView(bigGlyph, new FrameLayout.LayoutParams(MATCH, MATCH));
        bigPlay.setBackground(Ui.shape(0xAA000000, 21f, Color.WHITE, 1f));
        bigPlay.setVisibility(View.GONE);
        FrameLayout.LayoutParams bigParams = new FrameLayout.LayoutParams(Ui.px(42), Ui.px(42));
        bigParams.gravity = Gravity.CENTER;
        frame.addView(bigPlay, bigParams);

        // buffering / reconnect indicator
        bufferBox = Ui.column(this);
        bufferBox.setGravity(Gravity.CENTER);
        bufferBox.setVisibility(View.GONE);
        ProgressBar buffer = new ProgressBar(this);
        bufferBox.addView(buffer, Ui.lp(Ui.px(30), Ui.px(30)));
        statusView = Ui.label(this, "", 8.5f, Ui.TEXT_DIM, false);
        statusView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusParams = Ui.lp(WRAP, WRAP);
        statusParams.topMargin = Ui.px(5);
        bufferBox.addView(statusView, statusParams);
        FrameLayout.LayoutParams bufferParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        bufferParams.gravity = Gravity.CENTER;
        frame.addView(bufferBox, bufferParams);

        // top bar: back button, title, subtitle, live badge
        topBar = Ui.column(this);
        topBar.setBackground(Ui.overlay(new int[]{0xDD000000, 0x00000000},
                new float[]{0f, 1f}, false, false));
        topBar.setPadding(Ui.px(13), Ui.px(10), Ui.px(13), Ui.px(20));
        LinearLayout titleRow = Ui.row(this);
        titleRow.addView(controlButton(IconDrawable.CHEVRON_LEFT, new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        }), Ui.lp(Ui.px(22), Ui.px(22)));
        LinearLayout titles = Ui.column(this);
        LinearLayout.LayoutParams titlesParams = Ui.lp(0, WRAP, 1f);
        titlesParams.leftMargin = Ui.px(8);
        titleRow.addView(titles, titlesParams);
        titleView = Ui.text(this, "", 12f, Color.WHITE, Ui.inter(700));
        Ui.ellipsize(titleView, 1);
        titles.addView(titleView, Ui.lp(MATCH, WRAP));
        subtitleView = Ui.text(this, "", 6.5f, 0xFFBBBBBB, Ui.inter(400));
        Ui.ellipsize(subtitleView, 1);
        LinearLayout.LayoutParams subtitleParams = Ui.lp(MATCH, WRAP);
        subtitleParams.topMargin = Ui.px(1);
        titles.addView(subtitleView, subtitleParams);
        liveBadge = Ui.text(this, "AO VIVO", 6f, Color.BLACK, Ui.inter(800));
        liveBadge.setLetterSpacing(0.05f);
        liveBadge.setBackground(Ui.shape(Ui.ACCENT, 20, 0, 0));
        liveBadge.setPadding(Ui.px(6), Ui.px(2.5f), Ui.px(6), Ui.px(2.5f));
        liveBadge.setSingleLine(true);
        liveBadge.setGravity(Gravity.CENTER);
        GradientDrawable liveDot = Ui.circle(Color.BLACK);
        int liveDotSize = Ui.px(3.5f);
        liveDot.setBounds(0, 0, liveDotSize, liveDotSize);
        liveBadge.setCompoundDrawables(liveDot, null, null, null);
        liveBadge.setCompoundDrawablePadding(Ui.px(3.5f));
        LinearLayout.LayoutParams badgeParams = Ui.lp(WRAP, WRAP);
        badgeParams.rightMargin = Ui.px(28);
        titleRow.addView(liveBadge, badgeParams);
        topBar.addView(titleRow, Ui.lp(MATCH, WRAP));
        FrameLayout.LayoutParams topParams = new FrameLayout.LayoutParams(MATCH, WRAP);
        topParams.gravity = Gravity.TOP;
        frame.addView(topBar, topParams);

        // bottom bar: progress (VOD) or channel position (live) + buttons
        bottomBar = Ui.column(this);
        bottomBar.setBackground(Ui.overlay(new int[]{0xEE000000, 0x00000000},
                new float[]{0f, 1f}, false, true));
        bottomBar.setGravity(Gravity.BOTTOM);
        bottomBar.setPadding(Ui.px(13), Ui.px(25), Ui.px(13), Ui.px(10));

        timeRow = Ui.row(this);
        positionView = Ui.text(this, "0:00", 6.5f, 0xFFDDDDDD, Ui.inter(400));
        timeRow.addView(positionView, Ui.lp(Ui.px(20), WRAP));
        seekBar = new SeekBar(this);
        seekBar.setMax(1000);
        seekBar.setFocusable(false);
        seekBar.setPadding(0, 0, 0, 0);
        GradientDrawable back = Ui.shape(0x38FFFFFF, 1.25f, 0, 0);
        GradientDrawable front = Ui.shape(Color.WHITE, 1.25f, 0, 0);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{back, front});
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        seekBar.setProgressDrawable(layers);
        GradientDrawable thumb = Ui.circle(Color.WHITE);
        thumb.setSize(Ui.px(7.5f), Ui.px(7.5f));
        seekBar.setThumb(thumb);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, final int progress, boolean fromUser) {
                if (!fromUser || !ready()) {
                    return;
                }
                safe(new Runnable() {
                    public void run() {
                        long duration = player.getDuration();
                        if (duration > 0) {
                            positionView.setText(formatTime(duration * progress / 1000L));
                        }
                    }
                });
            }

            public void onStartTrackingTouch(SeekBar bar) {
                dragging = true;
                safe(new Runnable() {
                    public void run() {
                        showControls();
                    }
                });
            }

            public void onStopTrackingTouch(SeekBar bar) {
                dragging = false;
                final int progress = bar.getProgress();
                safe(new Runnable() {
                    public void run() {
                        if (ready()) {
                            long duration = player.getDuration();
                            if (duration > 0) {
                                player.seekTo(duration * progress / 1000L);
                            }
                        }
                        showControls();
                    }
                });
            }
        });
        LinearLayout.LayoutParams seekParams = Ui.lp(0, Ui.px(14), 1f);
        seekParams.leftMargin = Ui.px(7);
        seekParams.rightMargin = Ui.px(7);
        timeRow.addView(seekBar, seekParams);
        durationView = Ui.text(this, "0:00", 6.5f, 0xFFDDDDDD, Ui.inter(400));
        durationView.setGravity(Gravity.END);
        timeRow.addView(durationView, Ui.lp(Ui.px(20), WRAP));
        LinearLayout.LayoutParams timeParams = Ui.lp(MATCH, Ui.px(14));
        bottomBar.addView(timeRow, timeParams);

        liveRow = Ui.row(this);
        TextView liveText = Ui.caps(this, "AO VIVO", 6f, Ui.TEXT, true, 0.05f);
        liveRow.addView(liveText, Ui.lp(WRAP, WRAP));
        channelPosition = Ui.text(this, "", 6.5f, 0xFFBBBBBB, Ui.inter(400));
        LinearLayout.LayoutParams channelParams = Ui.lp(0, WRAP, 1f);
        channelParams.leftMargin = Ui.px(8);
        channelPosition.setLayoutParams(channelParams);
        liveRow.addView(channelPosition);
        LinearLayout.LayoutParams liveParams = Ui.lp(MATCH, Ui.px(14));
        liveParams.bottomMargin = Ui.px(2);
        bottomBar.addView(liveRow, liveParams);

        // transport on the left, list actions on the right (44px round buttons)
        LinearLayout buttons = Ui.row(this);
        prevButton = controlButton(IconDrawable.PREV, new View.OnClickListener() {
            public void onClick(View v) {
                safe(new Runnable() {
                    public void run() {
                        onPrev();
                    }
                });
            }
        });
        prevIcon = (ImageView) ((FrameLayout) prevButton).getChildAt(0);
        buttons.addView(prevButton, Ui.lp(Ui.px(22), Ui.px(22)));
        back10Button = controlButton(IconDrawable.REWIND, new View.OnClickListener() {
            public void onClick(View v) {
                safe(new Runnable() {
                    public void run() {
                        seekBy(-SEEK_MS);
                    }
                });
            }
        });
        buttons.addView(back10Button, Ui.lp(Ui.px(22), Ui.px(22)));
        FrameLayout play = controlButton(IconDrawable.PLAY, new View.OnClickListener() {
            public void onClick(View v) {
                safe(new Runnable() {
                    public void run() {
                        togglePlay();
                    }
                });
            }
        });
        playIcon = (ImageView) play.getChildAt(0);
        buttons.addView(play, Ui.lp(Ui.px(22), Ui.px(22)));
        fwd10Button = controlButton(IconDrawable.FORWARD, new View.OnClickListener() {
            public void onClick(View v) {
                safe(new Runnable() {
                    public void run() {
                        seekBy(SEEK_MS);
                    }
                });
            }
        });
        buttons.addView(fwd10Button, Ui.lp(Ui.px(22), Ui.px(22)));
        nextButton = controlButton(IconDrawable.NEXT, new View.OnClickListener() {
            public void onClick(View v) {
                safe(new Runnable() {
                    public void run() {
                        onNext();
                    }
                });
            }
        });
        nextIcon = (ImageView) ((FrameLayout) nextButton).getChildAt(0);
        buttons.addView(nextButton, Ui.lp(Ui.px(22), Ui.px(22)));

        buttons.addView(new View(this), Ui.lp(0, 1, 1f));

        favButton = controlButton(IconDrawable.PLUS, new View.OnClickListener() {
            public void onClick(View v) {
                safe(new Runnable() {
                    public void run() {
                        toggleWatchList();
                    }
                });
            }
        });
        favIcon = (ImageView) ((FrameLayout) favButton).getChildAt(0);
        buttons.addView(favButton, Ui.lp(Ui.px(22), Ui.px(22)));
        buttons.addView(controlButton(IconDrawable.AUDIO, optionClick(SECTION_AUDIO)),
                Ui.lp(Ui.px(22), Ui.px(22)));
        buttons.addView(controlButton(IconDrawable.SUBTITLE, optionClick(SECTION_SUBTITLES)),
                Ui.lp(Ui.px(22), Ui.px(22)));
        buttons.addView(controlButton(IconDrawable.QUALITY, optionClick(SECTION_QUALITY)),
                Ui.lp(Ui.px(22), Ui.px(22)));
        buttons.addView(controlButton(IconDrawable.ASPECT, optionClick(SECTION_ASPECT)),
                Ui.lp(Ui.px(22), Ui.px(22)));
        // 4px between the round buttons (the last one of each group has none)
        for (int i = 0; i < buttons.getChildCount() - 1; i++) {
            View child = buttons.getChildAt(i);
            if (child instanceof FrameLayout) {
                LinearLayout.LayoutParams childParams =
                        (LinearLayout.LayoutParams) child.getLayoutParams();
                childParams.rightMargin = Ui.px(2);
                child.setLayoutParams(childParams);
            }
        }
        LinearLayout.LayoutParams buttonsParams = Ui.lp(MATCH, Ui.px(22));
        buttonsParams.topMargin = Ui.px(4);
        bottomBar.addView(buttons, buttonsParams);

        FrameLayout.LayoutParams bottomParams = new FrameLayout.LayoutParams(MATCH, WRAP);
        bottomParams.gravity = Gravity.BOTTOM;
        frame.addView(bottomBar, bottomParams);

        // transient message
        infoView = Ui.text(this, "", 6.5f, 0xFFDDDDDD, Ui.inter(400));
        infoView.setGravity(Gravity.CENTER);
        infoView.setBackground(Ui.shape(0xBB000000, 20, 0x2AFFFFFF, 0.5f));
        infoView.setPadding(Ui.px(9), Ui.px(4), Ui.px(9), Ui.px(4));
        infoView.setVisibility(View.GONE);
        FrameLayout.LayoutParams infoParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        infoParams.gravity = Gravity.CENTER;
        frame.addView(infoView, infoParams);

        // options panel (right side)
        optionsPanel = Ui.column(this);
        optionsPanel.setBackgroundColor(0xF20B0B0C);
        optionsPanel.setFocusable(true);
        optionsPanel.setPadding(Ui.px(7), Ui.px(38), Ui.px(7), Ui.px(48));
        optionsPanel.setVisibility(View.GONE);
        TextView optionsTitle = Ui.caps(this, "Opções", 6.5f, Ui.TEXT_DIM, true, 0.1f);
        LinearLayout.LayoutParams optionsTitleParams = Ui.lp(MATCH, WRAP);
        optionsTitleParams.leftMargin = Ui.px(3);
        optionsTitleParams.bottomMargin = Ui.px(5);
        optionsPanel.addView(optionsTitle, optionsTitleParams);
        ScrollView optionsScroll = new ScrollView(this);
        optionsScroll.setVerticalScrollBarEnabled(false);
        optionsList = Ui.column(this);
        optionsScroll.addView(optionsList, new FrameLayout.LayoutParams(MATCH, WRAP));
        optionsPanel.addView(optionsScroll, Ui.lp(MATCH, 0, 1f));
        FrameLayout.LayoutParams optionsParams = new FrameLayout.LayoutParams(Ui.px(175), MATCH);
        optionsParams.gravity = Gravity.END;
        frame.addView(optionsPanel, optionsParams);
        View panelEdge = new View(this);
        panelEdge.setBackgroundColor(0x1FFFFFFF);
        FrameLayout.LayoutParams edgeParams = new FrameLayout.LayoutParams(1, MATCH);
        edgeParams.gravity = Gravity.END;
        edgeParams.rightMargin = Ui.px(175);
        panelEdge.setVisibility(View.GONE);
        frame.addView(panelEdge, edgeParams);
        optionsPanel.setTag(panelEdge);

        // error panel
        errorBox = Ui.column(this);
        errorBox.setGravity(Gravity.CENTER);
        errorBox.setBackground(Ui.shape(0xF0101010, 8, Ui.LINE, 1));
        errorBox.setPadding(Ui.px(18), Ui.px(16), Ui.px(18), Ui.px(14));
        errorBox.setVisibility(View.GONE);
        TextView errorTitle = Ui.label(this, "Não foi possível reproduzir", 13, Color.WHITE, true);
        errorTitle.setGravity(Gravity.CENTER);
        errorBox.addView(errorTitle, Ui.lp(MATCH, WRAP));
        errorText = Ui.label(this, "", 10, Ui.TEXT_DIM, false);
        errorText.setGravity(Gravity.CENTER);
        errorText.setLineSpacing(0f, 1.1f);
        Ui.ellipsize(errorText, 4);
        LinearLayout.LayoutParams errorTextParams = Ui.lp(MATCH, WRAP);
        errorTextParams.topMargin = Ui.px(7);
        errorBox.addView(errorText, errorTextParams);
        LinearLayout errorButtons = Ui.row(this);
        errorButtons.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams errorButtonsParams = Ui.lp(MATCH, WRAP);
        errorButtonsParams.topMargin = Ui.px(13);
        errorBox.addView(errorButtons, errorButtonsParams);
        retryButton = Ui.button(this, "TENTAR NOVAMENTE", true, new View.OnClickListener() {
            public void onClick(View v) {
                safe(new Runnable() {
                    public void run() {
                        retry();
                    }
                });
            }
        });
        LinearLayout.LayoutParams retryParams = Ui.lp(WRAP, WRAP);
        retryParams.rightMargin = Ui.px(8);
        errorButtons.addView(retryButton, retryParams);
        nextChannelButton = Ui.button(this, "PRÓXIMO CANAL", false, new View.OnClickListener() {
            public void onClick(View v) {
                safe(new Runnable() {
                    public void run() {
                        errorBox.setVisibility(View.GONE);
                        dropFocus();
                        switchChannel(1);
                    }
                });
            }
        });
        LinearLayout.LayoutParams nextChannelParams = Ui.lp(WRAP, WRAP);
        nextChannelParams.rightMargin = Ui.px(8);
        errorButtons.addView(nextChannelButton, nextChannelParams);
        backButton = Ui.button(this, "VOLTAR", false, new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        errorButtons.addView(backButton, Ui.lp(WRAP, WRAP));
        FrameLayout.LayoutParams errorParams = new FrameLayout.LayoutParams(Ui.px(400), WRAP);
        errorParams.gravity = Gravity.CENTER;
        frame.addView(errorBox, errorParams);

        return frame;
    }

    private View.OnClickListener optionClick(final int section) {
        return new View.OnClickListener() {
            public void onClick(View v) {
                safe(new Runnable() {
                    public void run() {
                        openOptions(section);
                    }
                });
            }
        };
    }

    /** Round 22-unit button of the player bars (no focus: the keys are handled globally). */
    private FrameLayout controlButton(int icon, View.OnClickListener click) {
        final FrameLayout b = new FrameLayout(this);
        ImageView image = new ImageView(this);
        image.setImageDrawable(new IconDrawable(icon, Color.WHITE, Ui.px(1.6f)));
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setPadding(Ui.px(4.5f), Ui.px(4.5f), Ui.px(4.5f), Ui.px(4.5f));
        b.addView(image, new FrameLayout.LayoutParams(MATCH, MATCH));
        b.setBackground(Ui.circle(0x00000000));
        b.setClickable(true);
        b.setFocusable(false);
        b.setOnHoverListener(new View.OnHoverListener() {
            public boolean onHover(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_HOVER_ENTER) {
                    b.setBackground(Ui.circle(0x26FFFFFF));
                } else if (event.getAction() == MotionEvent.ACTION_HOVER_EXIT) {
                    b.setBackground(Ui.circle(0x00000000));
                }
                return false;
            }
        });
        b.setOnClickListener(click);
        return b;
    }

    // ------------------------------------------------------------------ player

    private void initPlayer() {
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent(App.USER_AGENT)
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(30000);
        // Everything goes through the progressive pipeline. The build of Media3 inside the
        // app has no HLS module, so playlists are turned into a continuous stream first.
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new ProgressiveMediaSource.Factory(
                        new HlsStream.Factory(http)))
                .setHandleAudioBecomingNoisy(true)
                .setSeekBackIncrementMs(SEEK_MS)
                .setSeekForwardIncrementMs(SEEK_MS)
                .build();
        player.addListener(listener);
        playerView.setPlayer(player);

        TrackSelectionParameters.Builder builder = player.getTrackSelectionParameters().buildUpon();
        String audio = Settings.audioLanguage(this);
        if (audio.length() > 0) {
            builder.setPreferredAudioLanguage(audio);
        }
        String subtitles = Settings.subtitleLanguage(this);
        if (subtitles.length() > 0) {
            builder.setPreferredTextLanguage(subtitles);
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false);
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true);
        }
        player.setTrackSelectionParameters(builder.build());
    }

    private void load() {
        if (items.isEmpty()) {
            showError("A lista de reprodução está vazia.");
            return;
        }
        Media m = items.get(index);
        current = m;
        isLive = m.isLive();
        reconnects = 0;
        reconnecting = false;
        ended = false;
        userPaused = false;
        videoAuto = true;
        maxBitrate = -1;
        tracks = null;
        mediaItem = null;
        resumeStart = 0;
        handler.removeCallbacks(reconnectRunnable);
        long now = System.currentTimeMillis();
        bufferingSince = now;
        lastPlayingAt = now;

        titleView.setText(m.title == null ? "" : m.title);
        subtitleView.setText(m.subtitle == null ? "" : m.subtitle);
        liveBadge.setVisibility(isLive ? View.VISIBLE : View.GONE);
        timeRow.setVisibility(isLive ? View.GONE : View.VISIBLE);
        liveRow.setVisibility(isLive ? View.VISIBLE : View.GONE);
        channelPosition.setText("Canal " + (index + 1) + " de " + items.size());
        // live: previous / next channel; VOD: 10 seconds back and forward
        prevButton.setVisibility(isLive ? View.VISIBLE : View.GONE);
        nextButton.setVisibility(isLive ? View.VISIBLE : View.GONE);
        back10Button.setVisibility(isLive ? View.GONE : View.VISIBLE);
        fwd10Button.setVisibility(isLive ? View.GONE : View.VISIBLE);
        if (!isLive) {
            positionView.setText("0:00");
            durationView.setText("0:00");
            seekBar.setProgress(0);
        }

        errorBox.setVisibility(View.GONE);
        candidates.clear();
        if (m.urls != null) {
            for (int i = 0; i < m.urls.size(); i++) {
                String url = m.urls.get(i);
                if (url != null && url.length() > 0 && !candidates.contains(url)) {
                    candidates.add(url);
                }
            }
        }
        if (candidates.isEmpty() && m.url != null && m.url.length() > 0) {
            candidates.add(m.url);
        }
        attempt = 0;
        if (candidates.isEmpty()) {
            showError("Este item não tem um endereço de reprodução.");
            return;
        }

        long start = 0;
        if (!isLive && Settings.resume(this)) {
            start = Math.max(0, History.position(this, profileId, m.type(), m.id));
            if (start > 0) {
                resumeStart = start;
                info("Retomando de " + formatTime(start));
            }
        }
        startCurrent(isLive ? 0 : start);

        showBuffer("Carregando…");
        showControls();
        updatePlayIcon();
        updateWatchList();
        applyAspect();
        if (isLive) {
            History.record(this, profileId, m, 0, 0);
        }
    }

    private void reconnect() {
        if (player == null || current == null || candidates.isEmpty()) {
            return;
        }
        long position = 0;
        if (!isLive && ready()) {
            position = Math.max(0, player.getCurrentPosition());
        }
        reconnecting = false;
        player.clearMediaItems();
        startCurrent(position);
    }

    /** Hands the address being tried ({@link #attempt}) to the player. */
    private void startCurrent(long start) {
        if (player == null || current == null || candidates.isEmpty()) {
            return;
        }
        if (attempt < 0 || attempt >= candidates.size()) {
            attempt = 0;
        }
        String url = candidates.get(attempt);
        attemptStartedAt = System.currentTimeMillis();
        bufferingSince = attemptStartedAt;
        lastPlayingAt = attemptStartedAt;
        // no MIME type: the container is recognised from the content, and a playlist is
        // turned into a stream by HlsStream
        mediaItem = new MediaItem.Builder()
                .setUri(url)
                .setMediaId(current.type() + ":" + current.id)
                .build();
        try {
            if (isLive) {
                // no position: the player starts at the live edge
                player.setMediaItem(mediaItem);
            } else {
                player.setMediaItem(mediaItem, Math.max(0L, start));
            }
            player.setPlayWhenReady(true);
            player.prepare();
        } catch (Throwable t) {
            Log.w(TAG, "address " + attempt + " rejected: " + t);
            if (!nextCandidate("Formato não suportado. Tentando outro…")) {
                showError("Não foi possível abrir este item no reprodutor.");
            }
        }
    }

    /** Moves to the next address of the item; false when there is none left. */
    private boolean nextCandidate(String message) {
        if (player == null || attempt + 1 >= candidates.size()) {
            return false;
        }
        attempt++;
        handler.removeCallbacks(reconnectRunnable);
        reconnecting = false;
        reconnects = 0;
        long position = 0;
        if (!isLive && ready()) {
            position = Math.max(0L, player.getCurrentPosition());
        }
        if (message != null) {
            info(message);
        }
        showBuffer("Carregando…");
        startCurrent(position);
        return true;
    }

    private void scheduleReconnect(String message) {
        if (reconnecting) {
            return;
        }
        if (reconnects >= MAX_RECONNECTS) {
            showError("A conexão com o servidor não pôde ser restabelecida.");
            return;
        }
        reconnects++;
        reconnecting = true;
        long delay = Math.min(8000L, 1000L << (reconnects - 1));
        showBuffer(message + " (" + reconnects + "/" + MAX_RECONNECTS + ")");
        handler.removeCallbacks(reconnectRunnable);
        handler.postDelayed(reconnectRunnable, delay);
    }

    private void handleError(PlaybackException error) {
        bufferingSince = 0;
        if (error == null) {
            showError("Erro ao reproduzir.");
            return;
        }
        int code = error.errorCode;
        if (System.currentTimeMillis() - attemptStartedAt < CANDIDATE_WINDOW_MS
                && nextCandidate("Este formato falhou. Tentando outro…")) {
            return;
        }
        boolean network = code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                || code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                || code == PlaybackException.ERROR_CODE_IO_UNSPECIFIED
                || code == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
                || code == PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE
                || code == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
                || code == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
                || code == PlaybackException.ERROR_CODE_TIMEOUT;
        if (network && Settings.autoReconnect(this)) {
            scheduleReconnect("Falha de conexão. Reconectando…");
            return;
        }
        showError(describe(error));
    }

    private static String describe(PlaybackException error) {
        int code = error.errorCode;
        if (code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                || code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                || code == PlaybackException.ERROR_CODE_IO_UNSPECIFIED
                || code == PlaybackException.ERROR_CODE_TIMEOUT) {
            return "Falha de conexão com o servidor. Verifique a internet e tente novamente.";
        }
        if (code == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) {
            return "O servidor recusou o conteúdo. Tente novamente em instantes.";
        }
        if (code == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND) {
            return "Conteúdo não encontrado no servidor.";
        }
        if (code >= PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
                && code <= PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED) {
            return "Formato de vídeo não reconhecido pelo reprodutor.";
        }
        if (code >= PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
                && code <= PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED) {
            return "Não foi possível decodificar este vídeo neste aparelho.";
        }
        String message = error.getMessage();
        return "Erro ao reproduzir." + (message == null || message.length() == 0
                ? "" : "\n" + message);
    }

    private void showError(String message) {
        handler.removeCallbacks(reconnectRunnable);
        reconnecting = false;
        hideBuffer();
        closeOptions();
        errorText.setText(message);
        errorBox.setVisibility(View.VISIBLE);
        nextChannelButton.setVisibility(items.size() > 1 ? View.VISIBLE : View.GONE);
        refreshControls();
        View target = retryButton.getVisibility() == View.VISIBLE ? retryButton : backButton;
        if (target != null) {
            target.requestFocus();
        }
    }

    private void retry() {
        if (player == null || current == null || mediaItem == null) {
            showError("Não há nada para reproduzir. Volte e escolha outro item.");
            return;
        }
        errorBox.setVisibility(View.GONE);
        dropFocus();
        reconnects = 0;
        reconnecting = false;
        attempt = 0;
        reconnect();
        showBuffer("Carregando…");
        showControls();
    }

    private void showBuffer(String message) {
        statusView.setText(message);
        bufferBox.setVisibility(View.VISIBLE);
    }

    private void hideBuffer() {
        bufferBox.setVisibility(View.GONE);
    }

    // ------------------------------------------------------------------ transport

    private void togglePlay() {
        if (player == null) {
            return;
        }
        if (ended) {
            player.seekTo(0);
            ended = false;
            userPaused = false;
            player.play();
        } else if (player.isPlaying()) {
            player.pause();
            userPaused = true;
        } else {
            player.play();
            userPaused = false;
        }
        showControls();
        updatePlayIcon();
    }

    private void seekBy(long delta) {
        if (!ready() || isLive) {
            return;
        }
        long duration = player.getDuration();
        long position = player.getCurrentPosition() + delta;
        if (position < 0) {
            position = 0;
        }
        if (duration > 0 && position > duration) {
            position = duration;
        }
        player.seekTo(position);
        info(delta > 0 ? "Avançar 10 s" : "Voltar 10 s");
        showControls();
    }

    private void onPrev() {
        if (isLive) {
            switchChannel(-1);
        } else {
            seekBy(-SEEK_MS);
        }
    }

    private void onNext() {
        if (isLive) {
            switchChannel(1);
        } else {
            seekBy(SEEK_MS);
        }
    }

    private void switchChannel(int delta) {
        if (items.isEmpty()) {
            return;
        }
        if (items.size() <= 1) {
            info("Lista com um único item.");
            return;
        }
        saveProgress();
        index = (index + delta + items.size()) % items.size();
        load();
        info((delta > 0 ? "Próximo: " : "Anterior: ") + items.get(index).title);
    }

    private void saveProgress() {
        if (current == null || !ready() || isLive || !Settings.resume(this)) {
            return;
        }
        if (ended) {
            History.remove(this, profileId, current.type(), current.id);
            return;
        }
        long position = player.getCurrentPosition();
        long duration = player.getDuration();
        if (duration > 0 && position >= duration - 15000L) {
            History.remove(this, profileId, current.type(), current.id);
        } else {
            History.record(this, profileId, current, position, duration);
        }
    }

    /** Adds the current item to the Watch List (the series, for an episode) or removes it. */
    private void toggleWatchList() {
        if (current == null) {
            return;
        }
        boolean added = watchList.toggle(
                WatchList.key(current.favoriteType(), current.favoriteId()));
        updateWatchList();
        info(added ? "Adicionado à Watch List" : "Removido da Watch List");
        showControls();
    }

    private void updateWatchList() {
        boolean saved = current != null
                && watchList.has(WatchList.key(current.favoriteType(), current.favoriteId()));
        favIcon.setImageDrawable(new IconDrawable(saved ? IconDrawable.CHECK : IconDrawable.PLUS,
                saved ? Color.BLACK : Color.WHITE, Ui.px(1.6f)));
        favButton.setBackground(Ui.circle(saved ? Color.WHITE : 0x00000000));
    }

    private void updatePlayIcon() {
        boolean playing = false;
        try {
            playing = player != null && player.isPlaying();
        } catch (Throwable ignored) {
            // keep the previous icon
        }
        playIcon.setImageDrawable(new IconDrawable(playing ? IconDrawable.PAUSE : IconDrawable.PLAY,
                Color.WHITE, 0));
    }

    private void updateProgress() {
        if (!ready()) {
            return;
        }
        long position = player.getCurrentPosition();
        long duration = player.getDuration();
        positionView.setText(formatTime(position));
        if (duration > 0) {
            seekBar.setProgress((int) (1000L * position / duration));
            durationView.setText(formatTime(duration));
        }
    }

    private static String formatTime(long ms) {
        if (ms < 0) {
            ms = 0;
        }
        long total = ms / 1000L;
        long hours = total / 3600L;
        long minutes = (total % 3600L) / 60L;
        long seconds = total % 60L;
        if (hours > 0) {
            return hours + ":" + (minutes < 10 ? "0" : "") + minutes + ":"
                    + (seconds < 10 ? "0" : "") + seconds;
        }
        return minutes + ":" + (seconds < 10 ? "0" : "") + seconds;
    }

    // ------------------------------------------------------------------ controls

    /**
     * The top bar stays while the options panel is open; the bottom bar is hidden then so the
     * panel never covers its buttons. Nothing is shown while the error box is on screen.
     */
    private void refreshControls() {
        boolean error = errorBox.getVisibility() == View.VISIBLE;
        boolean visible = !error && (optionsOpen || userPaused
                || System.currentTimeMillis() < controlsUntil);
        int top = visible ? View.VISIBLE : View.GONE;
        int bottom = visible && !optionsOpen ? View.VISIBLE : View.GONE;
        if (topBar.getVisibility() != top) {
            topBar.setVisibility(top);
        }
        if (bottomBar.getVisibility() != bottom) {
            bottomBar.setVisibility(bottom);
        }
        int big = visible && userPaused && !optionsOpen ? View.VISIBLE : View.GONE;
        if (bigPlay.getVisibility() != big) {
            bigPlay.setVisibility(big);
        }
    }

    private void showControls() {
        controlsUntil = System.currentTimeMillis() + CONTROLS_MS;
        refreshControls();
    }

    private void toggleControls() {
        if (topBar.getVisibility() == View.VISIBLE) {
            controlsUntil = 0;
            if (!userPaused) {
                refreshControls();
            }
        } else {
            showControls();
        }
    }

    /** A hidden view keeps the focus and would swallow OK; always drop it explicitly. */
    private void dropFocus() {
        View focused = getCurrentFocus();
        if (focused != null) {
            focused.clearFocus();
        }
    }

    private void info(String message) {
        infoView.setText(message);
        infoView.setVisibility(View.VISIBLE);
        infoUntil = System.currentTimeMillis() + INFO_MS;
    }

    // ------------------------------------------------------------------ aspect

    /**
     * Fit, Fill and Zoom are the native resize modes. 16:9 and 4:3 put the whole PlayerView in a
     * box of that ratio (largest one that fits the screen) and stretch the picture into it.
     */
    private void applyAspect() {
        if (playerView == null) {
            return;
        }
        try {
            applyAspectNow();
        } catch (Throwable t) {
            recover(t);
        }
    }

    private void applyAspectNow() {
        // the app area is the 16:9 box of BaseActivity, not necessarily the whole window
        int screenW = root != null && root.getWidth() > 0 ? root.getWidth()
                : getResources().getDisplayMetrics().widthPixels;
        int screenH = root != null && root.getHeight() > 0 ? root.getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        int width = screenW;
        int height = screenH;
        int mode = AspectRatioFrameLayout.RESIZE_MODE_FIT;
        if (aspectMode == Settings.ASPECT_FILL) {
            mode = AspectRatioFrameLayout.RESIZE_MODE_FILL;
        } else if (aspectMode == Settings.ASPECT_ZOOM) {
            mode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM;
        } else if (aspectMode == Settings.ASPECT_16_9 || aspectMode == Settings.ASPECT_4_3) {
            float ratio = aspectMode == Settings.ASPECT_16_9 ? 16f / 9f : 4f / 3f;
            width = screenW;
            height = Math.round(screenW / ratio);
            if (height > screenH) {
                height = screenH;
                width = Math.round(screenH * ratio);
            }
            mode = AspectRatioFrameLayout.RESIZE_MODE_FILL;
        }
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(width, height);
        params.gravity = Gravity.CENTER;
        playerView.setLayoutParams(params);
        playerView.setResizeMode(mode);
    }

    // ------------------------------------------------------------------ options

    private void openOptions(int section) {
        optionsSection = section;
        optionsOpen = true;
        rebuildOptions();
        optionsPanel.setVisibility(View.VISIBLE);
        View edge = (View) optionsPanel.getTag();
        if (edge != null) {
            edge.setVisibility(View.VISIBLE);
        }
        focusSection(section);
        showControls();
    }

    private void closeOptions() {
        if (!optionsOpen) {
            return;
        }
        optionsOpen = false;
        optionsPanel.setVisibility(View.GONE);
        View edge = (View) optionsPanel.getTag();
        if (edge != null) {
            edge.setVisibility(View.GONE);
        }
        dropFocus();
        showControls();
    }

    private void focusSection(int section) {
        View fallback = null;
        for (int i = 0; i < optionsList.getChildCount(); i++) {
            View child = optionsList.getChildAt(i);
            Object tag = child.getTag();
            if (tag instanceof Integer && (Integer) tag == section) {
                child.requestFocus();
                return;
            }
            if (fallback == null && child.isFocusable()) {
                fallback = child;
            }
        }
        // no row for this section (the stream has no track of this kind): use the first row
        if (fallback != null) {
            fallback.requestFocus();
        } else {
            optionsPanel.requestFocus();
        }
    }

    private void jumpSection(int delta) {
        View focus = getCurrentFocus();
        Object tag = focus == null ? null : focus.getTag();
        int current = tag instanceof Integer ? (Integer) tag : optionsSection;
        int target = (current + delta + SECTION_COUNT) % SECTION_COUNT;
        optionsSection = target;
        focusSection(target);
    }

    private void addSection(String title) {
        TextView header = Ui.caps(this, title, 6.5f, Ui.TEXT_DIM, true, 0.1f);
        LinearLayout.LayoutParams params = Ui.lp(MATCH, WRAP);
        params.leftMargin = Ui.px(3);
        params.topMargin = Ui.px(5);
        params.bottomMargin = Ui.px(3);
        optionsList.addView(header, params);
    }

    /** Selected rows are a white pill with black text; the focused row gets a white ring. */
    private android.graphics.drawable.StateListDrawable optionBackground(boolean selected) {
        android.graphics.drawable.StateListDrawable d =
                new android.graphics.drawable.StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused},
                Ui.shape(selected ? Ui.ACCENT : Ui.FILL_HOVER, 6, Color.WHITE, 1f));
        d.addState(new int[0], Ui.shape(selected ? Ui.ACCENT : 0x00000000, 6, 0, 0));
        return d;
    }

    private void addOption(int section, String label, boolean selected, final Runnable action) {
        TextView row = Ui.text(this, label, 7f, selected ? Ui.TEXT_INVERSE : Ui.TEXT,
                Ui.inter(selected ? 700 : 400));
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setSingleLine(true);
        Ui.ellipsize(row, 1);
        row.setPadding(Ui.px(6), 0, Ui.px(6), 0);
        row.setBackground(optionBackground(selected));
        row.setFocusable(true);
        row.setFocusableInTouchMode(false);
        row.setClickable(true);
        Ui.hover(row);
        row.setTag(section);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (action == null) {
                    return;
                }
                safe(new Runnable() {
                    public void run() {
                        action.run();
                        rebuildOptions();
                        focusSection(optionsSection);
                    }
                });
            }
        });
        LinearLayout.LayoutParams params = Ui.lp(MATCH, Ui.px(17));
        params.bottomMargin = Ui.px(1);
        optionsList.addView(row, params);
    }

    private void rebuildOptions() {
        optionsList.removeAllViews();
        if (player == null) {
            addSection("Áudio");
            addOption(SECTION_AUDIO, "Nenhuma faixa disponível", false, null);
            return;
        }

        addSection("Áudio");
        boolean anyAudio = false;
        if (tracks != null) {
            List<Tracks.Group> groups = tracks.getGroups();
            for (Tracks.Group group : groups) {
                if (group.getType() != C.TRACK_TYPE_AUDIO) {
                    continue;
                }
                TrackGroup mediaGroup = group.getMediaTrackGroup();
                for (int i = 0; i < mediaGroup.length; i++) {
                    if (!group.isTrackSupported(i)) {
                        continue;
                    }
                    anyAudio = true;
                    final Tracks.Group g = group;
                    final int track = i;
                    addOption(SECTION_AUDIO, audioLabel(group.getTrackFormat(i), i),
                            group.isTrackSelected(i), new Runnable() {
                                public void run() {
                                    selectTrack(C.TRACK_TYPE_AUDIO, g, track);
                                    info("Áudio: " + audioLabel(g.getTrackFormat(track), track));
                                }
                            });
                }
            }
        }
        if (!anyAudio) {
            addOption(SECTION_AUDIO, "Nenhuma faixa disponível", false, null);
        }

        addSection("Legendas");
        boolean anyText = false;
        boolean textSelected = false;
        if (tracks != null) {
            List<Tracks.Group> groups = tracks.getGroups();
            for (Tracks.Group group : groups) {
                if (group.getType() != C.TRACK_TYPE_TEXT) {
                    continue;
                }
                TrackGroup mediaGroup = group.getMediaTrackGroup();
                for (int i = 0; i < mediaGroup.length; i++) {
                    if (!group.isTrackSupported(i)) {
                        continue;
                    }
                    anyText = true;
                    if (group.isTrackSelected(i)) {
                        textSelected = true;
                    }
                    final Tracks.Group g = group;
                    final int track = i;
                    addOption(SECTION_SUBTITLES, textLabel(group.getTrackFormat(i), i),
                            group.isTrackSelected(i), new Runnable() {
                                public void run() {
                                    selectTrack(C.TRACK_TYPE_TEXT, g, track);
                                    info("Legenda: " + textLabel(g.getTrackFormat(track), track));
                                }
                            });
                }
            }
        }
        addOption(SECTION_SUBTITLES, "Desativadas", !textSelected, new Runnable() {
            public void run() {
                TrackSelectionParameters.Builder builder = player.getTrackSelectionParameters()
                        .buildUpon();
                builder.clearOverridesOfType(C.TRACK_TYPE_TEXT);
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true);
                player.setTrackSelectionParameters(builder.build());
                info("Legendas desativadas");
            }
        });
        if (!anyText) {
            addOption(SECTION_SUBTITLES, "Nenhuma legenda disponível", false, null);
        }

        addSection("Qualidade");
        addOption(SECTION_QUALITY, "Automática", videoAuto, new Runnable() {
            public void run() {
                TrackSelectionParameters.Builder builder = player.getTrackSelectionParameters()
                        .buildUpon();
                builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO);
                player.setTrackSelectionParameters(builder.build());
                videoAuto = true;
                info("Qualidade automática");
            }
        });
        if (tracks != null) {
            List<Tracks.Group> groups = tracks.getGroups();
            for (Tracks.Group group : groups) {
                if (group.getType() != C.TRACK_TYPE_VIDEO) {
                    continue;
                }
                TrackGroup mediaGroup = group.getMediaTrackGroup();
                for (int i = 0; i < mediaGroup.length; i++) {
                    if (!group.isTrackSupported(i)) {
                        continue;
                    }
                    final Tracks.Group g = group;
                    final int track = i;
                    addOption(SECTION_QUALITY, videoLabel(group.getTrackFormat(i), i),
                            !videoAuto && group.isTrackSelected(i), new Runnable() {
                                public void run() {
                                    selectTrack(C.TRACK_TYPE_VIDEO, g, track);
                                    videoAuto = false;
                                    info("Qualidade: " + videoLabel(g.getTrackFormat(track), track));
                                }
                            });
                }
            }
        }

        addSection("Limite de bitrate");
        for (int i = 0; i < BITRATES.length; i++) {
            final int value = BITRATES[i];
            addOption(SECTION_BITRATE, BITRATE_NAMES[i], maxBitrate == value, new Runnable() {
                public void run() {
                    TrackSelectionParameters.Builder builder = player.getTrackSelectionParameters()
                            .buildUpon();
                    builder.setMaxVideoBitrate(value > 0 ? value : Integer.MAX_VALUE);
                    player.setTrackSelectionParameters(builder.build());
                    maxBitrate = value;
                    info("Bitrate: " + BITRATE_NAMES[indexOf(BITRATES, value)]);
                }
            });
        }

        addSection("Tela");
        for (int i = 0; i < Settings.ASPECT_NAMES.length; i++) {
            final int mode = i;
            addOption(SECTION_ASPECT, Settings.ASPECT_NAMES[i], aspectMode == mode, new Runnable() {
                public void run() {
                    aspectMode = mode;
                    applyAspect();
                    info("Tela: " + Settings.ASPECT_NAMES[mode]);
                }
            });
        }
    }

    private static int indexOf(int[] values, int value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == value) {
                return i;
            }
        }
        return 0;
    }

    private void selectTrack(int type, Tracks.Group group, int trackIndex) {
        TrackSelectionParameters.Builder builder = player.getTrackSelectionParameters().buildUpon();
        builder.setTrackTypeDisabled(type, false);
        builder.clearOverridesOfType(type);
        builder.setOverrideForType(new TrackSelectionOverride(group.getMediaTrackGroup(), trackIndex));
        player.setTrackSelectionParameters(builder.build());
    }

    private static String languageName(String code) {
        if (code == null || code.length() == 0 || "und".equalsIgnoreCase(code)) {
            return "";
        }
        try {
            String name = new Locale(code).getDisplayLanguage(Ui.PT_BR);
            return name == null || name.length() == 0 || name.equalsIgnoreCase(code)
                    ? code.toUpperCase(Locale.US) : name;
        } catch (Exception e) {
            return code;
        }
    }

    private static String append(StringBuilder sb, String part) {
        if (part == null || part.length() == 0) {
            return sb.toString();
        }
        if (sb.length() > 0) {
            sb.append(" • ");
        }
        return sb.append(part).toString();
    }

    private static String audioLabel(Format format, int index) {
        StringBuilder sb = new StringBuilder();
        append(sb, languageName(format.language));
        if (format.label != null && format.label.length() > 0
                && !format.label.equalsIgnoreCase(languageName(format.language))) {
            append(sb, format.label);
        }
        if (format.channelCount > 0) {
            append(sb, format.channelCount + " canais");
        }
        if (sb.length() == 0) {
            sb.append("Faixa ").append(index + 1);
        }
        return sb.toString();
    }

    private static String textLabel(Format format, int index) {
        StringBuilder sb = new StringBuilder();
        append(sb, languageName(format.language));
        if (format.label != null && format.label.length() > 0) {
            append(sb, format.label);
        }
        if ((format.selectionFlags & C.SELECTION_FLAG_FORCED) != 0) {
            append(sb, "forçada");
        }
        if ((format.roleFlags & C.ROLE_FLAG_CAPTION) != 0) {
            append(sb, "CC");
        }
        if (sb.length() == 0) {
            sb.append("Legenda ").append(index + 1);
        }
        return sb.toString();
    }

    private static String videoLabel(Format format, int index) {
        StringBuilder sb = new StringBuilder();
        if (format.height > 0) {
            append(sb, format.height + "p");
        } else if (format.width > 0) {
            append(sb, format.width + "×" + format.height);
        }
        int bitrate = format.averageBitrate > 0 ? format.averageBitrate : format.bitrate;
        if (bitrate > 0) {
            append(sb, String.format(Locale.US, "%.1f Mbps", bitrate / 1000000f));
        }
        if (format.frameRate > 0) {
            append(sb, Math.round(format.frameRate) + " fps");
        }
        if (format.label != null && format.label.length() > 0) {
            append(sb, format.label);
        }
        if (sb.length() == 0) {
            sb.append("Vídeo ").append(index + 1);
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ keys

    private static boolean isConfirm(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    private final Runnable longPress = new Runnable() {
        public void run() {
            try {
                longPressArmed = false;
                if (!optionsOpen && errorBox.getVisibility() != View.VISIBLE) {
                    openOptions(SECTION_AUDIO);
                }
            } catch (Throwable t) {
                recover(t);
            }
        }
    };

    private static boolean isNavigation(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                || keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                || keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    private boolean consume(int keyCode) {
        consumedKey = keyCode;
        return true;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        try {
            return onKeyDownSafe(keyCode, event);
        } catch (Throwable t) {
            recover(t);
            return true;
        }
    }

    private boolean onKeyDownSafe(int keyCode, KeyEvent event) {
        if (player == null) {
            return super.onKeyDown(keyCode, event);
        }
        boolean repeat = event.getRepeatCount() > 0;
        if (errorBox.getVisibility() == View.VISIBLE) {
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                if (!repeat) {
                    finish();
                }
                return consume(keyCode);
            }
            return isNavigation(keyCode) ? super.onKeyDown(keyCode, event) : consume(keyCode);
        }
        if (optionsOpen) {
            if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_MENU) {
                if (!repeat) {
                    closeOptions();
                }
                return consume(keyCode);
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                if (!repeat) {
                    jumpSection(-1);
                }
                return consume(keyCode);
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                if (!repeat) {
                    jumpSection(1);
                }
                return consume(keyCode);
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                    || keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                    || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                return super.onKeyDown(keyCode, event);
            }
            return consume(keyCode);
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_BACK:
                if (repeat) {
                    return consume(keyCode);
                }
                if (topBar.getVisibility() == View.VISIBLE) {
                    toggleControls();
                    return consume(keyCode);
                }
                return super.onKeyDown(keyCode, event);
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_INFO:
            case KeyEvent.KEYCODE_GUIDE:
                if (!repeat) {
                    openOptions(SECTION_AUDIO);
                }
                return consume(keyCode);
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (!repeat && !longPressArmed) {
                    longPressArmed = true;
                    handler.postDelayed(longPress, LONG_PRESS_MS);
                }
                return consume(keyCode);
            case KeyEvent.KEYCODE_SPACE:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (!repeat) {
                    togglePlay();
                }
                return consume(keyCode);
            case KeyEvent.KEYCODE_MEDIA_PLAY:
                if (!repeat && !player.isPlaying()) {
                    togglePlay();
                }
                return consume(keyCode);
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                if (!repeat && player.isPlaying()) {
                    togglePlay();
                }
                return consume(keyCode);
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                if (isLive) {
                    if (!repeat) {
                        switchChannel(-1);
                    }
                } else {
                    seekBy(-SEEK_MS);
                }
                return consume(keyCode);
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                if (isLive) {
                    if (!repeat) {
                        switchChannel(1);
                    }
                } else {
                    seekBy(SEEK_MS);
                }
                return consume(keyCode);
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_CHANNEL_UP:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                if (isLive) {
                    if (!repeat) {
                        switchChannel(1);
                    }
                } else {
                    showControls();
                }
                return consume(keyCode);
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                if (isLive) {
                    if (!repeat) {
                        switchChannel(-1);
                    }
                } else {
                    showControls();
                }
                return consume(keyCode);
            default:
                showControls();
                return super.onKeyDown(keyCode, event);
        }
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        try {
            return onKeyUpSafe(keyCode, event);
        } catch (Throwable t) {
            recover(t);
            return true;
        }
    }

    private boolean onKeyUpSafe(int keyCode, KeyEvent event) {
        if (longPressArmed && isConfirm(keyCode)) {
            longPressArmed = false;
            handler.removeCallbacks(longPress);
            togglePlay();
            return true;
        }
        if (keyCode == consumedKey) {
            consumedKey = -1;
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (root != null) {
            root.post(new Runnable() {
                public void run() {
                    safe(new Runnable() {
                        public void run() {
                            applyAspect();
                        }
                    });
                }
            });
        }
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void onPause() {
        super.onPause();
        try {
            if (player != null) {
                wasPlaying = player.isPlaying();
                saveProgress();
                player.pause();
            }
        } catch (Throwable t) {
            recover(t);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            if (player != null && wasPlaying && !userPaused && !ended) {
                player.play();
            }
        } catch (Throwable t) {
            recover(t);
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tick);
        handler.removeCallbacks(reconnectRunnable);
        handler.removeCallbacks(longPress);
        if (player != null) {
            try {
                saveProgress();
            } catch (Throwable t) {
                Log.w(TAG, "progress not saved: " + t);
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
            } catch (Throwable t) {
                Log.w(TAG, "release: " + t);
            }
            player = null;
        }
        super.onDestroy();
    }
}
