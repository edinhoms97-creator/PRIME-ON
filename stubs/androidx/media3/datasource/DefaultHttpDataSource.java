package androidx.media3.datasource;

import android.net.Uri;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/** Compile-time stub. */
public class DefaultHttpDataSource implements DataSource {
    public static final class Factory implements DataSource.Factory {
        public Factory() {}
        public Factory setUserAgent(String userAgent) { return this; }
        public Factory setAllowCrossProtocolRedirects(boolean allow) { return this; }
        public Factory setConnectTimeoutMs(int connectTimeoutMs) { return this; }
        public Factory setReadTimeoutMs(int readTimeoutMs) { return this; }
        public DefaultHttpDataSource createDataSource() { return null; }
    }

    public void addTransferListener(TransferListener transferListener) {}

    public long open(DataSpec dataSpec) throws IOException { return 0; }

    public int read(byte[] buffer, int offset, int length) throws IOException { return -1; }

    public Uri getUri() { return null; }

    public Map<String, List<String>> getResponseHeaders() { return null; }

    public void close() throws IOException {}
}
