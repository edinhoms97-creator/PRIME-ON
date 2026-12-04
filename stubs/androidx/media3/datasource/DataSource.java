package androidx.media3.datasource;

import android.net.Uri;
import androidx.media3.common.DataReader;

import java.io.IOException;
import java.util.Map;

/** Compile-time stub. */
public interface DataSource extends DataReader {
    interface Factory {
        DataSource createDataSource();
    }

    void addTransferListener(TransferListener transferListener);

    long open(DataSpec dataSpec) throws IOException;

    @Override
    int read(byte[] buffer, int offset, int length) throws IOException;

    Uri getUri();

    Map<String, java.util.List<String>> getResponseHeaders();

    void close() throws IOException;
}
