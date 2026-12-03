package androidx.media3.datasource;

import android.net.Uri;

import java.util.Map;

/** Compile-time stub. */
public final class DataSpec {
    public final Uri uri;
    public final long position;
    public final long length;
    public final Map<String, String> httpRequestHeaders;

    public DataSpec(Uri uri) {
        this(uri, 0, -1);
    }

    public DataSpec(Uri uri, long position, long length) {
        this.uri = uri;
        this.position = position;
        this.length = length;
        this.httpRequestHeaders = java.util.Collections.emptyMap();
    }

    public DataSpec withRequestHeaders(Map<String, String> httpRequestHeaders) {
        return this;
    }

    public DataSpec withUri(Uri uri) {
        return this;
    }
}
