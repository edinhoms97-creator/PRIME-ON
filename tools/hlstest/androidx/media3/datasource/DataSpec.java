package androidx.media3.datasource;

import android.net.Uri;

import java.util.Collections;
import java.util.Map;

public final class DataSpec {
    public final Uri uri;
    public final long position;
    public final long length;
    public final Map<String, String> httpRequestHeaders;

    public DataSpec(Uri uri) { this(uri, 0, -1); }

    public DataSpec(Uri uri, long position, long length) {
        this(uri, position, length, Collections.<String, String>emptyMap());
    }

    private DataSpec(Uri uri, long position, long length, Map<String, String> headers) {
        this.uri = uri;
        this.position = position;
        this.length = length;
        this.httpRequestHeaders = headers;
    }

    public DataSpec withRequestHeaders(Map<String, String> httpRequestHeaders) {
        return new DataSpec(uri, position, length, httpRequestHeaders);
    }

    public DataSpec withUri(Uri uri) {
        return new DataSpec(uri, position, length, httpRequestHeaders);
    }
}
