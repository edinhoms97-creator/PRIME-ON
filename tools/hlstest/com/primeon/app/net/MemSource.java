package com.primeon.app.net;

import android.net.Uri;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.TransferListener;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** In-memory stand-in for the HTTP data source: url -> bytes, with an optional hook per open. */
public final class MemSource implements DataSource {
    public interface Hook {
        void onOpen(String url);
    }

    public final Map<String, byte[]> files = new HashMap<String, byte[]>();
    public Hook hook;
    public int opens;
    public String redirect;
    private Uri current;
    private byte[] data;
    private int pos;
    private int end;

    public DataSource createDataSource() { return new MemSource(); }

    public void addTransferListener(TransferListener transferListener) { }

    public long open(DataSpec spec) throws IOException {
        String url = spec.uri.toString();
        opens++;
        if (hook != null) {
            hook.onOpen(url);
        }
        data = files.get(url);
        if (data == null) {
            throw new IOException("404 " + url);
        }
        current = Uri.parse(redirect != null && url.endsWith(".m3u8") ? redirect : url);
        pos = (int) spec.position;
        end = spec.length < 0 ? data.length : (int) Math.min(data.length, spec.position + spec.length);
        if (pos > data.length) {
            throw new IOException("range");
        }
        return end - pos;
    }

    public int read(byte[] buffer, int offset, int length) {
        if (pos >= end) {
            return -1;
        }
        int n = Math.min(length, end - pos);
        System.arraycopy(data, pos, buffer, offset, n);
        pos += n;
        return n;
    }

    public Uri getUri() { return current; }

    public Map<String, List<String>> getResponseHeaders() { return null; }

    public void close() { data = null; }
}
