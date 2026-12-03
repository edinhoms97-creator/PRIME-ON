package androidx.media3.common;

/** Compile-time stub. */
public final class VideoSize {
    public static final VideoSize UNKNOWN = null;

    public final int width;
    public final int height;
    public final float pixelWidthHeightRatio;
    public final int unappliedRotationDegrees;

    public VideoSize(int width, int height) { this(width, height, 1f, 0); }

    public VideoSize(int width, int height, float pixelWidthHeightRatio) {
        this(width, height, pixelWidthHeightRatio, 0);
    }

    public VideoSize(int width, int height, float pixelWidthHeightRatio,
                     int unappliedRotationDegrees) {
        this.width = width;
        this.height = height;
        this.pixelWidthHeightRatio = pixelWidthHeightRatio;
        this.unappliedRotationDegrees = unappliedRotationDegrees;
    }
}
