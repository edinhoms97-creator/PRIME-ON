package androidx.media3.datasource;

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
}
