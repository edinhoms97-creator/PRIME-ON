package com.primeon.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.KeyEvent;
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
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import com.primeon.app.App;
import com.primeon.app.model.WatchList;
import com.primeon.app.model.History;
import com.primeon.app.model.Media;
import com.primeon.app.model.Settings;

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
    private LinearLayout timeRow;
    private LinearLayout liveRow;
    private LinearLayout optionsPanel;
    private LinearLayout optionsList;
    private LinearLayout errorBox;
    private TextView errorText;
    private FrameLayout retryButton;
    private FrameLayout nextChannelButton;

    private final Player.Listener listener = new Player.Listener() {
        public void onPlayerError(PlaybackException error) {
            handleError(error);
        }

        public void onPlaybackStateChanged(int state) {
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
                applyAspect();
            } else if (state == Player.STATE_ENDED) {
                bufferingSince = 0;
                hideBuffer();
                if (isLive) {
                    scheduleReconnect("A transmissão terminou. Reconectando…");
                } else {
                    ended = true;
                    userPaused = true;
                    History.remove(PlayerActivity.this, profileId, current.type(), current.id);
                    showControls();
                    updatePlayIcon();
                }
            }
        }

        public void onIsPlayingChanged(boolean playing) {
            if (playing) {
                lastPlayingAt = System.currentTimeMillis();
            }
            updatePlayIcon();
        }

        public void onTracksChanged(Tracks newTracks) {
            tracks = newTracks;
            if (optionsOpen) {
                rebuildOptions();
            }
        }

        public void onVideoSizeChanged(VideoSize videoSize) {
            applyAspect();
        }

        public void onPlayerErrorChanged(PlaybackException error) {
        }
    };

    private final Runnable reconnectRunnable = new Runnable() {
        public void run() {
            reconnect();
        }
    };

    private final Runnable tick = new Runnable() {
        public void run() {
            handler.postDelayed(this, 500L);
            if (player == null) {
                return;
            }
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
                    && now - bufferingSince > BUFFER_TIMEOUT_MS) {
                scheduleReconnect("A conexão travou. Reconectando…");
            } else if (state == Player.STATE_READY && player.getPlayWhenReady()
                    && !player.isPlaying() && !userPaused && now - lastPlayingAt > STALL_TIMEOUT_MS) {
                scheduleReconnect("A reprodução parou. Reconectando…");
            }
        }
    };

    /** Opens the player with a playlist; the list is passed in memory, not through the Intent. */
    public static void start(Activity from, List<Media> playlist, int startIndex, String profile) {
        pendingPlaylist = playlist;
        Intent intent = new Intent(from, PlayerActivity.class);
        intent.putExtra(EXTRA_INDEX, startIndex);
        intent.putExtra(EXTRA_PROFILE, profile);
        from.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);

        List<Media> playlist = pendingPlaylist;
        pendingPlaylist = null;
        index = getIntent().getIntExtra(EXTRA_INDEX, 0);
        profileId = getIntent().getStringExtra(EXTRA_PROFILE);
        profileId = profileId == null ? "" : profileId;
        if (playlist == null || playlist.isEmpty()) {
            finish();
            return;
        }
        items.addAll(playlist);
        if (index < 0 || index >= items.size()) {
            index = 0;
        }
        watchList = new WatchList(this, profileId);
        aspectMode = Settings.aspect(this);

        setupContent(buildUi());
        root.post(new Runnable() {
            public void run() {
                applyAspect();
            }
        });
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        initPlayer();
        load();
        handler.post(tick);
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
                if (optionsOpen) {
                    closeOptions();
                } else {
                    toggleControls();
                }
            }
        });
        frame.addView(touchLayer, new FrameLayout.LayoutParams(MATCH, MATCH));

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

        // top bar: title, subtitle, live badge
        topBar = Ui.column(this);
        topBar.setBackground(Backdrop.fadeTop(205));
        topBar.setPadding(Ui.px(14), Ui.px(10), Ui.px(14), Ui.px(20));
        LinearLayout titleRow = Ui.row(this);
        LinearLayout titles = Ui.column(this);
        titleView = Ui.label(this, "", 13, Color.WHITE, true);
        Ui.ellipsize(titleView, 1);
        titles.addView(titleView, Ui.lp(MATCH, WRAP));
        subtitleView = Ui.label(this, "", 9, Ui.TEXT_DIM, false);
        Ui.ellipsize(subtitleView, 1);
        titles.addView(subtitleView, Ui.lp(MATCH, WRAP));
        titleRow.addView(titles, Ui.lp(0, WRAP, 1f));
        liveBadge = Ui.caps(this, "AO VIVO", 7, Ui.TEXT_INVERSE, true, 0.1f);
        liveBadge.setBackground(Ui.shape(Ui.ACCENT, 3, 0, 0));
        liveBadge.setPadding(Ui.px(5), Ui.px(2), Ui.px(5), Ui.px(2));
        titleRow.addView(liveBadge, Ui.lp(WRAP, WRAP));
        topBar.addView(titleRow, Ui.lp(MATCH, WRAP));
        FrameLayout.LayoutParams topParams = new FrameLayout.LayoutParams(MATCH, WRAP);
        topParams.gravity = Gravity.TOP;
        frame.addView(topBar, topParams);

        // bottom bar: progress (VOD) or channel position (live) + buttons
        bottomBar = Ui.column(this);
        bottomBar.setBackground(Backdrop.fadeBottom(220));
        bottomBar.setGravity(Gravity.BOTTOM);
        bottomBar.setPadding(Ui.px(14), Ui.px(18), Ui.px(14), Ui.px(8));

        timeRow = Ui.row(this);
        positionView = Ui.label(this, "0:00", 8.5f, Color.WHITE, false);
        timeRow.addView(positionView, Ui.lp(Ui.px(34), WRAP));
        seekBar = new SeekBar(this);
        seekBar.setMax(1000);
        seekBar.setFocusable(false);
        seekBar.setPadding(0, 0, 0, 0);
        GradientDrawable back = Ui.shape(0x55FFFFFF, 1, 0, 0);
        GradientDrawable front = Ui.shape(Color.WHITE, 1, 0, 0);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{back, front});
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        seekBar.setProgressDrawable(layers);
        GradientDrawable thumb = Ui.circle(Color.WHITE);
        thumb.setSize(Ui.px(9), Ui.px(9));
        seekBar.setThumb(thumb);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser && player != null) {
                    long duration = player.getDuration();
                    if (duration > 0) {
                        positionView.setText(formatTime(duration * progress / 1000L));
                    }
                }
            }

            public void onStartTrackingTouch(SeekBar bar) {
                dragging = true;
                showControls();
            }

            public void onStopTrackingTouch(SeekBar bar) {
                dragging = false;
                if (player != null) {
                    long duration = player.getDuration();
                    if (duration > 0) {
                        player.seekTo(duration * bar.getProgress() / 1000L);
                    }
                }
                showControls();
            }
        });
        timeRow.addView(seekBar, Ui.lp(0, Ui.px(14), 1f));
        durationView = Ui.label(this, "0:00", 8.5f, Ui.TEXT_DIM, false);
        durationView.setGravity(Gravity.END);
        timeRow.addView(durationView, Ui.lp(Ui.px(34), WRAP));
        LinearLayout.LayoutParams timeParams = Ui.lp(MATCH, Ui.px(16));
        timeParams.bottomMargin = Ui.px(4);
        bottomBar.addView(timeRow, timeParams);

        liveRow = Ui.row(this);
        TextView liveText = Ui.caps(this, "AO VIVO", 8.5f, Ui.TEXT, true, 0.1f);
        liveRow.addView(liveText, Ui.lp(WRAP, WRAP));
        channelPosition = Ui.label(this, "", 8.5f, Ui.TEXT_DIM, false);
        LinearLayout.LayoutParams channelParams = Ui.lp(0, WRAP, 1f);
        channelParams.leftMargin = Ui.px(8);
        channelPosition.setLayoutParams(channelParams);
        liveRow.addView(channelPosition);
        LinearLayout.LayoutParams liveParams = Ui.lp(MATCH, Ui.px(16));
        liveParams.bottomMargin = Ui.px(4);
        bottomBar.addView(liveRow, liveParams);

        LinearLayout buttons = Ui.row(this);
        LinearLayout prev = controlButton(IconDrawable.PREV, null, new View.OnClickListener() {
            public void onClick(View v) {
                onPrev();
            }
        });
        prevIcon = (ImageView) prev.getChildAt(0);
        buttons.addView(prev, Ui.lp(WRAP, Ui.px(30)));
        LinearLayout play = controlButton(IconDrawable.PLAY, null, new View.OnClickListener() {
            public void onClick(View v) {
                togglePlay();
            }
        });
        playIcon = (ImageView) play.getChildAt(0);
        LinearLayout.LayoutParams playParams = Ui.lp(WRAP, Ui.px(30));
        playParams.leftMargin = Ui.px(4);
        buttons.addView(play, playParams);
        LinearLayout next = controlButton(IconDrawable.NEXT, null, new View.OnClickListener() {
            public void onClick(View v) {
                onNext();
            }
        });
        nextIcon = (ImageView) next.getChildAt(0);
        LinearLayout.LayoutParams nextParams = Ui.lp(WRAP, Ui.px(30));
        nextParams.leftMargin = Ui.px(4);
        buttons.addView(next, nextParams);

        TextView hint = Ui.caps(this, "MENU • OPÇÕES", 6.2f, Ui.TEXT_FAINT, true, 0.08f);
        hint.setGravity(Gravity.CENTER);
        buttons.addView(hint, Ui.lp(0, WRAP, 1f));

        LinearLayout fav = controlButton(IconDrawable.BOOKMARK, "WATCH LIST",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        toggleWatchList();
                    }
                });
        favIcon = (ImageView) fav.getChildAt(0);
        buttons.addView(fav, Ui.lp(WRAP, Ui.px(30)));
        buttons.addView(controlButton(IconDrawable.AUDIO, "ÁUDIO", optionClick(SECTION_AUDIO)),
                Ui.lp(WRAP, Ui.px(30)));
        buttons.addView(controlButton(IconDrawable.SUBTITLE, "LEGENDA",
                optionClick(SECTION_SUBTITLES)), Ui.lp(WRAP, Ui.px(30)));
        buttons.addView(controlButton(IconDrawable.QUALITY, "QUALIDADE",
                optionClick(SECTION_QUALITY)), Ui.lp(WRAP, Ui.px(30)));
        buttons.addView(controlButton(IconDrawable.ASPECT, "TELA", optionClick(SECTION_ASPECT)),
                Ui.lp(WRAP, Ui.px(30)));
        bottomBar.addView(buttons, Ui.lp(MATCH, Ui.px(30)));

        FrameLayout.LayoutParams bottomParams = new FrameLayout.LayoutParams(MATCH, WRAP);
        bottomParams.gravity = Gravity.BOTTOM;
        frame.addView(bottomBar, bottomParams);

        // transient message
        infoView = Ui.label(this, "", 9.5f, Color.WHITE, true);
        infoView.setGravity(Gravity.CENTER);
        infoView.setBackground(Ui.shape(0xCC000000, 4, 0, 0));
        infoView.setPadding(Ui.px(10), Ui.px(5), Ui.px(10), Ui.px(5));
        infoView.setVisibility(View.GONE);
        FrameLayout.LayoutParams infoParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        infoParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        infoParams.topMargin = Ui.px(52);
        frame.addView(infoView, infoParams);

        // options panel (right side)
        optionsPanel = Ui.column(this);
        optionsPanel.setBackgroundColor(0xF20A0A0A);
        optionsPanel.setPadding(Ui.px(12), Ui.px(12), Ui.px(12), Ui.px(10));
        optionsPanel.setVisibility(View.GONE);
        TextView optionsTitle = Ui.caps(this, "Opções", 10f, Ui.TEXT_DIM, true, 0.12f);
        LinearLayout.LayoutParams optionsTitleParams = Ui.lp(MATCH, WRAP);
        optionsTitleParams.bottomMargin = Ui.px(4);
        optionsPanel.addView(optionsTitle, optionsTitleParams);
        ScrollView optionsScroll = new ScrollView(this);
        optionsScroll.setVerticalScrollBarEnabled(false);
        optionsList = Ui.column(this);
        optionsScroll.addView(optionsList, new FrameLayout.LayoutParams(MATCH, WRAP));
        optionsPanel.addView(optionsScroll, Ui.lp(MATCH, 0, 1f));
        FrameLayout.LayoutParams optionsParams = new FrameLayout.LayoutParams(Ui.px(236), MATCH);
        optionsParams.gravity = Gravity.END;
        frame.addView(optionsPanel, optionsParams);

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
                retry();
            }
        });
        LinearLayout.LayoutParams retryParams = Ui.lp(WRAP, WRAP);
        retryParams.rightMargin = Ui.px(8);
        errorButtons.addView(retryButton, retryParams);
        nextChannelButton = Ui.button(this, "PRÓXIMO CANAL", false, new View.OnClickListener() {
            public void onClick(View v) {
                errorBox.setVisibility(View.GONE);
                dropFocus();
                switchChannel(1);
            }
        });
        LinearLayout.LayoutParams nextChannelParams = Ui.lp(WRAP, WRAP);
        nextChannelParams.rightMargin = Ui.px(8);
        errorButtons.addView(nextChannelButton, nextChannelParams);
        errorButtons.addView(Ui.button(this, "VOLTAR", false, new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        }), Ui.lp(WRAP, WRAP));
        FrameLayout.LayoutParams errorParams = new FrameLayout.LayoutParams(Ui.px(400), WRAP);
        errorParams.gravity = Gravity.CENTER;
        frame.addView(errorBox, errorParams);

        return frame;
    }

    private View.OnClickListener optionClick(final int section) {
        return new View.OnClickListener() {
            public void onClick(View v) {
                openOptions(section);
            }
        };
    }

    private LinearLayout controlButton(int icon, String label, View.OnClickListener click) {
        LinearLayout b = Ui.column(this);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.px(5), Ui.px(3), Ui.px(5), Ui.px(3));
        b.setBackground(Ui.iconBackground());
        b.setClickable(true);
        b.setFocusable(false);
        ImageView image = new ImageView(this);
        image.setImageDrawable(new IconDrawable(icon, Color.WHITE, Ui.px(1.8f)));
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.addView(image, Ui.lp(Ui.px(15), Ui.px(15)));
        if (label != null) {
            TextView text = Ui.caps(this, label, 5.4f, Ui.TEXT_DIM, true, 0.05f);
            LinearLayout.LayoutParams textParams = Ui.lp(WRAP, WRAP);
            textParams.topMargin = Ui.px(2);
            b.addView(text, textParams);
        }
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
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(http))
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
        handler.removeCallbacks(reconnectRunnable);
        long now = System.currentTimeMillis();
        bufferingSince = now;
        lastPlayingAt = now;

        titleView.setText(m.title);
        subtitleView.setText(m.subtitle);
        liveBadge.setVisibility(isLive ? View.VISIBLE : View.GONE);
        timeRow.setVisibility(isLive ? View.GONE : View.VISIBLE);
        liveRow.setVisibility(isLive ? View.VISIBLE : View.GONE);
        channelPosition.setText("Canal " + (index + 1) + " de " + items.size());
        prevIcon.setImageDrawable(new IconDrawable(isLive ? IconDrawable.PREV : IconDrawable.REWIND,
                Color.WHITE, Ui.px(1.8f)));
        nextIcon.setImageDrawable(new IconDrawable(isLive ? IconDrawable.NEXT : IconDrawable.FORWARD,
                Color.WHITE, Ui.px(1.8f)));

        MediaItem.Builder item = new MediaItem.Builder()
                .setUri(m.url)
                .setMediaId(m.type() + ":" + m.id);
        if (m.mime != null && m.mime.length() > 0) {
            item.setMimeType(m.mime);
        }
        mediaItem = item.build();

        long start = 0;
        if (!isLive && Settings.resume(this)) {
            start = History.position(this, profileId, m.type(), m.id);
            if (start > 0) {
                info("Retomando de " + formatTime(start));
            }
        }
        if (isLive) {
            // no position: the player starts at the live edge
            player.setMediaItem(mediaItem);
        } else {
            player.setMediaItem(mediaItem, start);
        }
        player.setPlayWhenReady(true);
        player.prepare();

        errorBox.setVisibility(View.GONE);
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
        if (player == null || current == null) {
            return;
        }
        long position = Math.max(0, player.getCurrentPosition());
        reconnecting = false;
        player.clearMediaItems();
        if (isLive) {
            player.setMediaItem(mediaItem);
        } else {
            player.setMediaItem(mediaItem, position);
        }
        player.prepare();
        player.setPlayWhenReady(true);
        bufferingSince = System.currentTimeMillis();
        lastPlayingAt = bufferingSince;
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
        int code = error.errorCode;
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
            return "O servidor recusou o conteúdo. Verifique se a assinatura está ativa.";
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
        retryButton.requestFocus();
    }

    private void retry() {
        errorBox.setVisibility(View.GONE);
        dropFocus();
        reconnects = 0;
        reconnecting = false;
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
        if (player == null || isLive) {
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
        if (current == null || player == null || isLive || !Settings.resume(this)) {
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
        favIcon.setImageDrawable(new IconDrawable(
                saved ? IconDrawable.BOOKMARK_FILLED : IconDrawable.BOOKMARK,
                Color.WHITE, Ui.px(1.8f)));
    }

    private void updatePlayIcon() {
        boolean playing = player != null && player.isPlaying();
        playIcon.setImageDrawable(new IconDrawable(playing ? IconDrawable.PAUSE : IconDrawable.PLAY,
                Color.WHITE, 0));
    }

    private void updateProgress() {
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
        focusSection(section);
        showControls();
    }

    private void closeOptions() {
        if (!optionsOpen) {
            return;
        }
        optionsOpen = false;
        optionsPanel.setVisibility(View.GONE);
        dropFocus();
        showControls();
    }

    private void focusSection(int section) {
        for (int i = 0; i < optionsList.getChildCount(); i++) {
            View child = optionsList.getChildAt(i);
            Object tag = child.getTag();
            if (tag instanceof Integer && (Integer) tag == section) {
                child.requestFocus();
                return;
            }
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
        TextView header = Ui.caps(this, title, 8f, Ui.KEY, true, 0.1f);
        LinearLayout.LayoutParams params = Ui.lp(MATCH, WRAP);
        params.topMargin = Ui.px(7);
        params.bottomMargin = Ui.px(2);
        optionsList.addView(header, params);
    }

    /** Selected rows are a white block with black text; the focused row gets a white ring. */
    private android.graphics.drawable.StateListDrawable optionBackground(boolean selected) {
        android.graphics.drawable.StateListDrawable d =
                new android.graphics.drawable.StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused},
                Ui.shape(selected ? Ui.ACCENT : 0xFF2C2C2C, 3, Color.WHITE, 1.2f));
        d.addState(new int[0], Ui.shape(selected ? Ui.ACCENT : 0x00000000, 3, 0, 0));
        return d;
    }

    private void addOption(int section, String label, boolean selected, final Runnable action) {
        TextView row = Ui.label(this, label, 9.6f, selected ? Ui.TEXT_INVERSE : Ui.TEXT, false);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setSingleLine(true);
        Ui.ellipsize(row, 1);
        row.setPadding(Ui.px(8), 0, Ui.px(8), 0);
        row.setBackground(optionBackground(selected));
        row.setFocusable(true);
        row.setFocusableInTouchMode(false);
        row.setClickable(true);
        Ui.hover(row);
        row.setTag(section);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (action != null) {
                    action.run();
                    rebuildOptions();
                    focusSection(optionsSection);
                }
            }
        });
        optionsList.addView(row, Ui.lp(MATCH, Ui.px(24)));
    }

    private void rebuildOptions() {
        optionsList.removeAllViews();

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
            longPressArmed = false;
            if (!optionsOpen && errorBox.getVisibility() != View.VISIBLE) {
                openOptions(SECTION_AUDIO);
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
                    applyAspect();
                }
            });
        }
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null) {
            wasPlaying = player.isPlaying();
            saveProgress();
            player.pause();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (player != null && wasPlaying && !userPaused) {
            player.play();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tick);
        handler.removeCallbacks(reconnectRunnable);
        handler.removeCallbacks(longPress);
        if (player != null) {
            saveProgress();
            player.removeListener(listener);
            player.release();
            player = null;
        }
        super.onDestroy();
    }
}
