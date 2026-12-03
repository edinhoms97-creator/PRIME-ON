package androidx.media3.ui;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.widget.FrameLayout;
import androidx.media3.common.Player;

/** Compile-time stub. */
public class PlayerView extends FrameLayout {
    public static final int SHOW_BUFFERING_NEVER = 0;
    public static final int SHOW_BUFFERING_WHEN_PLAYING = 1;
    public static final int SHOW_BUFFERING_ALWAYS = 2;

    public PlayerView(Context context) { super(context); }

    public void setPlayer(Player player) {}
    public Player getPlayer() { return null; }
    public void setUseController(boolean useController) {}
    public void setShowBuffering(int showBuffering) {}
    public void setResizeMode(int resizeMode) {}
    public void setControllerShowTimeoutMs(int timeoutMs) {}
    public void setControllerAutoShow(boolean autoShow) {}
    public void setControllerHideOnTouch(boolean hideOnTouch) {}
    public void setKeepContentOnPlayerReset(boolean keep) {}
    public void setShowNextButton(boolean show) {}
    public void setShowPreviousButton(boolean show) {}
    public void setShowFastForwardButton(boolean show) {}
    public void setShowRewindButton(boolean show) {}
    public void setShutterBackgroundColor(int color) {}
    public void setUseArtwork(boolean useArtwork) {}
    public void setDefaultArtwork(Drawable artwork) {}
    public void showController() {}
    public void hideController() {}
    public boolean isControllerFullyVisible() { return false; }
}
