package com.primeon.app.ui;

import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import com.primeon.app.App;

/** Full-screen player (live channels, movies and episodes). */
public class PlayerActivity extends BaseActivity {

    public static final String EXTRA_URL = "url";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_MIME = "mime";
    public static final String EXTRA_RESUME_KEY = "resume_key";
    public static final String EXTRA_LIVE = "live";

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Handler handler = new Handler();

    private PlayerView playerView;
    private ExoPlayer player;
    private MediaItem mediaItem;
    private TextView titleView;
    private ProgressBar buffer;
    private LinearLayout errorBox;
    private TextView errorText;

    private String url;
    private String title;
    private String mime;
    private String resumeKey;
    private boolean isLive;
    private boolean wasPlaying;
    private long titleUntil;

    private final Player.Listener listener = new Player.Listener() {
        public void onPlayerError(PlaybackException error) {
            showError(error);
        }

        public void onPlaybackStateChanged(int state) {
            buffer.setVisibility(state == Player.STATE_BUFFERING ? View.VISIBLE : View.GONE);
            if (state == Player.STATE_ENDED) {
                if (resumeKey != null) {
                    App.prefs(PlayerActivity.this).edit().remove(resumeKey).apply();
                }
                if (!isLive) {
                    finish();
                }
            }
        }

        public void onIsPlayingChanged(boolean playing) {
        }

        public void onPlayerErrorChanged(PlaybackException error) {
        }
    };

    private final Runnable ticker = new Runnable() {
        public void run() {
            boolean show = System.currentTimeMillis() < titleUntil
                    || (playerView != null && playerView.isControllerFullyVisible());
            titleView.setVisibility(show ? View.VISIBLE : View.GONE);
            handler.postDelayed(this, 400);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        url = getIntent().getStringExtra(EXTRA_URL);
        title = getIntent().getStringExtra(EXTRA_TITLE);
        mime = getIntent().getStringExtra(EXTRA_MIME);
        resumeKey = getIntent().getStringExtra(EXTRA_RESUME_KEY);
        isLive = getIntent().getBooleanExtra(EXTRA_LIVE, false);
        if (url == null || url.length() == 0) {
            finish();
            return;
        }
        if (title == null) {
            title = "";
        }

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.BLACK);

        playerView = new PlayerView(this);
        playerView.setBackgroundColor(Color.BLACK);
        playerView.setUseController(true);
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        playerView.setControllerShowTimeoutMs(4000);
        playerView.setKeepContentOnPlayerReset(true);
        playerView.setShutterBackgroundColor(Color.BLACK);
        playerView.setUseArtwork(false);
        playerView.setShowNextButton(false);
        playerView.setShowPreviousButton(false);
        frame.addView(playerView, new FrameLayout.LayoutParams(MATCH, MATCH));

        buffer = new ProgressBar(this);
        FrameLayout.LayoutParams bufferParams = new FrameLayout.LayoutParams(Ui.px(40), Ui.px(40));
        bufferParams.gravity = Gravity.CENTER;
        frame.addView(buffer, bufferParams);

        titleView = Ui.label(this, title, 13, Color.WHITE, true);
        titleView.setBackground(Ui.shape(0x99000000, 4, 0, 0));
        titleView.setPadding(Ui.px(10), Ui.px(5), Ui.px(10), Ui.px(5));
        Ui.ellipsize(titleView, 1);
        FrameLayout.LayoutParams titleParams = new FrameLayout.LayoutParams(WRAP, WRAP);
        titleParams.gravity = Gravity.TOP | Gravity.START;
        titleParams.setMargins(Ui.px(12), Ui.px(10), 0, 0);
        frame.addView(titleView, titleParams);

        errorBox = Ui.column(this);
        errorBox.setGravity(Gravity.CENTER);
        errorBox.setBackground(Ui.shape(0xE0101016, 8, Ui.DIVIDER, 1));
        errorBox.setPadding(Ui.px(18), Ui.px(16), Ui.px(18), Ui.px(16));
        errorBox.setVisibility(View.GONE);
        FrameLayout.LayoutParams errorParams = new FrameLayout.LayoutParams(Ui.px(380), WRAP);
        errorParams.gravity = Gravity.CENTER;
        frame.addView(errorBox, errorParams);

        errorText = Ui.label(this, "", 12, Ui.TEXT, false);
        errorText.setGravity(Gravity.CENTER);
        Ui.ellipsize(errorText, 5);
        errorBox.addView(errorText, Ui.lp(MATCH, WRAP));

        LinearLayout errorButtons = Ui.row(this);
        errorButtons.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams errorButtonsParams = Ui.lp(MATCH, WRAP);
        errorButtonsParams.topMargin = Ui.px(12);
        errorBox.addView(errorButtons, errorButtonsParams);

        TextView retry = Ui.button(this, "TENTAR NOVAMENTE", Ui.ACCENT, new View.OnClickListener() {
            public void onClick(View v) {
                retry();
            }
        });
        LinearLayout.LayoutParams retryParams = Ui.lp(WRAP, WRAP);
        retryParams.rightMargin = Ui.px(8);
        errorButtons.addView(retry, retryParams);
        errorButtons.addView(Ui.button(this, "VOLTAR", 0xFF3A3A44, new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        }), Ui.lp(WRAP, WRAP));

        setupContent(frame);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        startPlayback();
        handler.post(ticker);
    }

    private void startPlayback() {
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent(App.USER_AGENT)
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(30000);
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(http))
                .setHandleAudioBecomingNoisy(true)
                .build();
        player.addListener(listener);
        playerView.setPlayer(player);

        MediaItem.Builder builder = new MediaItem.Builder().setUri(url);
        if (mime != null && mime.length() > 0) {
            builder.setMimeType(mime);
        }
        mediaItem = builder.build();

        long start = resumeKey == null ? 0 : App.prefs(this).getLong(resumeKey, 0);
        player.setMediaItem(mediaItem, start);
        player.setPlayWhenReady(true);
        player.prepare();
        titleUntil = System.currentTimeMillis() + 5000;
    }

    private void retry() {
        if (player == null) {
            return;
        }
        errorBox.setVisibility(View.GONE);
        long position = player.getCurrentPosition();
        player.clearMediaItems();
        player.setMediaItem(mediaItem, position > 0 ? position : 0);
        player.prepare();
        player.setPlayWhenReady(true);
    }

    private void showError(PlaybackException error) {
        StringBuilder message = new StringBuilder("Não foi possível reproduzir este conteúdo.");
        Throwable cause = error.getCause();
        if (cause != null && cause.getMessage() != null && cause.getMessage().length() > 0) {
            message.append("\n").append(cause.getMessage());
        }
        errorText.setText(message.toString());
        errorBox.setVisibility(View.VISIBLE);
        buffer.setVisibility(View.GONE);
    }

    private void savePosition() {
        if (resumeKey == null || player == null) {
            return;
        }
        long position = player.getCurrentPosition();
        long duration = player.getDuration();
        if (duration > 0 && position >= duration - 15000) {
            App.prefs(this).edit().remove(resumeKey).apply();
        } else if (position > 10000) {
            App.prefs(this).edit().putLong(resumeKey, position).apply();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null) {
            wasPlaying = player.isPlaying();
            savePosition();
            player.pause();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (player != null && wasPlaying) {
            player.play();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(ticker);
        if (player != null) {
            savePosition();
            player.removeListener(listener);
            player.release();
            player = null;
        }
        super.onDestroy();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (player == null) {
            return super.onKeyDown(keyCode, event);
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                if (player.isPlaying()) {
                    player.pause();
                } else {
                    player.play();
                }
                playerView.showController();
                return true;
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                seekBy(-10000);
                return true;
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                seekBy(10000);
                return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
    }

    private void seekBy(long deltaMs) {
        if (player == null || isLive) {
            return;
        }
        long position = player.getCurrentPosition() + deltaMs;
        long duration = player.getDuration();
        if (position < 0) {
            position = 0;
        }
        if (duration > 0 && position > duration) {
            position = duration;
        }
        player.seekTo(position);
        playerView.showController();
    }
}
