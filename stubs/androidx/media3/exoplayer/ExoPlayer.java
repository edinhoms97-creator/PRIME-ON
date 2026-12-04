package androidx.media3.exoplayer;

import android.content.Context;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.source.MediaSource;

/** Compile-time stub. */
public interface ExoPlayer extends Player {
    final class Builder {
        public Builder(Context context) {}
        public ExoPlayer build() { return null; }
        public Builder setMediaSourceFactory(MediaSource.Factory factory) { return this; }
        public Builder setHandleAudioBecomingNoisy(boolean handle) { return this; }
        public Builder setSeekBackIncrementMs(long seekBackIncrementMs) { return this; }
        public Builder setSeekForwardIncrementMs(long seekForwardIncrementMs) { return this; }
    }
}
