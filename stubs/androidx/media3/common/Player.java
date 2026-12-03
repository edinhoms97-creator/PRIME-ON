package androidx.media3.common;

/** Compile-time stub (only the members used by PRIME ON). */
public interface Player {
    int STATE_IDLE = 1;
    int STATE_BUFFERING = 2;
    int STATE_READY = 3;
    int STATE_ENDED = 4;

    int REPEAT_MODE_OFF = 0;
    int REPEAT_MODE_ONE = 1;
    int REPEAT_MODE_ALL = 2;

    void setMediaItem(MediaItem mediaItem);
    void setMediaItem(MediaItem mediaItem, long startPositionMs);
    void prepare();
    void play();
    void pause();
    void stop();
    void release();
    void seekTo(long positionMs);
    void setPlayWhenReady(boolean playWhenReady);
    boolean getPlayWhenReady();
    boolean isPlaying();
    int getPlaybackState();
    long getCurrentPosition();
    long getDuration();
    long getBufferedPosition();
    void addListener(Listener listener);
    void removeListener(Listener listener);
    void clearMediaItems();
    PlaybackException getPlayerError();
    Tracks getCurrentTracks();
    VideoSize getVideoSize();
    TrackSelectionParameters getTrackSelectionParameters();
    void setTrackSelectionParameters(TrackSelectionParameters parameters);

    interface Listener {
        void onPlayerError(PlaybackException error);
        void onPlaybackStateChanged(int playbackState);
        void onIsPlayingChanged(boolean isPlaying);
        void onPlayerErrorChanged(PlaybackException error);
        void onTracksChanged(Tracks tracks);
        void onVideoSizeChanged(VideoSize videoSize);
    }
}
