package androidx.media3.common;

import i7.p0;

/** Compile-time stub. */
public final class Tracks {
    public static final Tracks EMPTY = null;

    /** The real return type is the obfuscated list class {@code i7.p0}. */
    public p0<Group> getGroups() { return null; }

    public boolean isEmpty() { return true; }

    public boolean containsType(int trackType) { return false; }

    public boolean isTypeSupported(int trackType) { return false; }

    public static final class Group {
        public int length;

        public TrackGroup getMediaTrackGroup() { return null; }

        public Format getTrackFormat(int trackIndex) { return null; }

        public int getTrackSupport(int trackIndex) { return 0; }

        public int getType() { return 0; }

        public boolean isSelected() { return false; }

        public boolean isSupported() { return false; }

        public boolean isTrackSelected(int trackIndex) { return false; }

        public boolean isTrackSupported(int trackIndex) { return false; }
    }
}
