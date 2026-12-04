package androidx.media3.common;

/** Compile-time stub. */
public class TrackSelectionParameters {
    public Builder buildUpon() { return null; }

    public static final class Builder {
        public Builder() {}
        public Builder setOverrideForType(TrackSelectionOverride override) { return this; }
        public Builder clearOverridesOfType(int trackType) { return this; }
        public Builder setTrackTypeDisabled(int trackType, boolean disabled) { return this; }
        public Builder setMaxVideoBitrate(int maxVideoBitrate) { return this; }
        public Builder setPreferredAudioLanguage(String language) { return this; }
        public Builder setPreferredTextLanguage(String language) { return this; }
        public Builder setSelectUndeterminedTextLanguage(boolean select) { return this; }
        public TrackSelectionParameters build() { return null; }
    }
}
