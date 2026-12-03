package com.primeon.app.net;

import android.net.Uri;

import androidx.media3.common.C;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.TransferListener;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Lets the progressive pipeline play HLS (.m3u8) streams.
 * <p>
 * The build of Media3 inside PRIME ON has no HLS module, and its media source factory throws
 * "Unrecognized contentType" for a playlist. This data source sits in front of the HTTP data
 * source: when it is asked for a playlist it reads the playlist, picks a variant, and then
 * hands the media segments to the player one after the other as one continuous byte stream,
 * so the regular MPEG-TS / fMP4 extractor plays them. Every other address is passed straight
 * through to the HTTP data source.
 * <p>
 * Supported: master playlists (one variant is chosen), media playlists, live windows that
 * move (the playlist is reloaded when its segments run out), byte ranges, fMP4 init segments
 * ({@code EXT-X-MAP}) and AES-128 encrypted segments. Other encryption methods are refused
 * with an error, which makes the player try the next address of the item.
 */
public final class HlsStream implements DataSource {

    /** Wraps a data source factory; every data source it creates goes through the bridge. */
    public static final class Factory implements DataSource.Factory {
        private final DataSource.Factory upstream;

        public Factory(DataSource.Factory upstream) {
            this.upstream = upstream;
        }

        public DataSource createDataSource() {
            return new HlsStream(upstream.createDataSource());
        }
    }

    /** Playlists and keys are small; anything bigger than this is refused. */
    private static final int MAX_TEXT_BYTES = 4 * 1024 * 1024;
    /** A live stream starts this many segments behind the edge of the window. */
    private static final int LIVE_BACK_SEGMENTS = 3;
    private static final long MIN_RELOAD_MS = 500L;
    private static final long MAX_RELOAD_MS = 5000L;
    /** A live window that does not move for this long is treated as finished. */
    private static final long RELOAD_TIMEOUT_MS = 45000L;
    /** Variants taller than this are only used when there is nothing else. */
    private static final int MAX_HEIGHT = 1080;

    private static final class Key {
        final String method;
        final String uri;
        final byte[] iv;

        Key(String method, String uri, byte[] iv) {
            this.method = method == null ? "NONE" : method;
            this.uri = uri;
            this.iv = iv;
        }
    }

    private static final class Segment {
        final String uri;
        final long offset;
        final long length;
        final long sequence;
        final Key key;
        final String map;
        final long mapOffset;
        final long mapLength;

        Segment(String uri, long offset, long length, long sequence, Key key, String map,
                long mapOffset, long mapLength) {
            this.uri = uri;
            this.offset = offset;
            this.length = length;
            this.sequence = sequence;
            this.key = key;
            this.map = map;
            this.mapOffset = mapOffset;
            this.mapLength = mapLength;
        }
    }

    private static final class Variant {
        final String uri;
        final long bandwidth;
        final int height;

        Variant(String uri, long bandwidth, int height) {
            this.uri = uri;
            this.bandwidth = bandwidth;
            this.height = height;
        }
    }

    private static final class Playlist {
        final List<Variant> variants = new ArrayList<Variant>();
        final List<Segment> segments = new ArrayList<Segment>();
        boolean endList;
        double targetDuration = 4;
    }

    private final DataSource upstream;
    private final byte[] one = new byte[1];

    private Map<String, String> headers = Collections.emptyMap();
    private Uri uri;
    private boolean passthrough;
    private volatile boolean closed;

    private String playlistUrl;
    private String variantUrl;
    private List<Segment> segments = Collections.emptyList();
    private int next;
    private long lastSequence = -1L;
    private boolean live;
    private double targetDuration = 4;
    private long skipRemaining;
    private InputStream in;
    private byte[] init;
    private int initOffset;
    private byte[] keyBytes;
    private String keyUri;
    /** Address the last request ended at (after redirects). */
    private String lastUri;

    public HlsStream(DataSource upstream) {
        this.upstream = upstream;
    }

    /** True when the address looks like a playlist (the bridge reads it itself). */
    public static boolean looksLikePlaylist(Uri uri) {
        if (uri == null) {
            return false;
        }
        String path = uri.getPath();
        if (path == null) {
            return false;
        }
        String lower = path.toLowerCase(Locale.US);
        return lower.endsWith(".m3u8") || lower.endsWith(".m3u");
    }

    // ------------------------------------------------------------------ DataSource

    public void addTransferListener(TransferListener transferListener) {
        if (transferListener != null) {
            upstream.addTransferListener(transferListener);
        }
    }

    public long open(DataSpec dataSpec) throws IOException {
        reset();
        closed = false;
        uri = dataSpec.uri;
        headers = dataSpec.httpRequestHeaders == null
                ? Collections.<String, String>emptyMap() : dataSpec.httpRequestHeaders;

        if (!looksLikePlaylist(uri)) {
            passthrough = true;
            return upstream.open(dataSpec);
        }
        passthrough = false;
        playlistUrl = uri.toString();
        // A VOD playlist never changes, so a seek can be answered by serving the stream from
        // its start and dropping the bytes the player already consumed.
        skipRemaining = Math.max(0L, dataSpec.position);

        Playlist playlist = load(playlistUrl);
        if (playlist.segments.isEmpty()) {
            if (playlist.variants.isEmpty()) {
                throw new IOException("HLS: playlist without segments");
            }
            variantUrl = choose(playlist.variants);
            if (variantUrl == null) {
                throw new IOException("HLS: playlist without a usable variant");
            }
            playlist = load(variantUrl);
            if (playlist.segments.isEmpty()) {
                throw new IOException("HLS: variant without segments");
            }
        }
        segments = playlist.segments;
        live = !playlist.endList;
        targetDuration = playlist.targetDuration;
        next = live ? Math.max(0, segments.size() - LIVE_BACK_SEGMENTS) : 0;
        Segment first = segments.get(next);
        if (first.map != null) {
            init = fetchBytes(first.map, first.mapOffset, first.mapLength);
        }
        return C.LENGTH_UNSET;
    }

    public int read(byte[] buffer, int offset, int length) throws IOException {
        if (passthrough) {
            return upstream.read(buffer, offset, length);
        }
        if (length == 0) {
            return 0;
        }
        while (true) {
            if (closed) {
                throw new IOException("HLS: stream closed");
            }
            if (init != null && initOffset < init.length) {
                int available = init.length - initOffset;
                int skip = (int) Math.min(skipRemaining, available);
                initOffset += skip;
                skipRemaining -= skip;
                available -= skip;
                if (available == 0) {
                    continue;
                }
                int n = Math.min(length, available);
                System.arraycopy(init, initOffset, buffer, offset, n);
                initOffset += n;
                return n;
            }
            if (in == null) {
                if (!advance()) {
                    return C.RESULT_END_OF_INPUT;
                }
                continue;
            }
            int n = in.read(buffer, offset, length);
            if (n < 0) {
                closeSegment();
                continue;
            }
            if (n == 0) {
                continue;
            }
            if (skipRemaining > 0) {
                int skip = (int) Math.min(skipRemaining, n);
                skipRemaining -= skip;
                n -= skip;
                if (n == 0) {
                    continue;
                }
                System.arraycopy(buffer, offset + skip, buffer, offset, n);
            }
            return n;
        }
    }

    public Uri getUri() {
        return uri;
    }

    public Map<String, List<String>> getResponseHeaders() {
        return passthrough ? upstream.getResponseHeaders()
                : Collections.<String, List<String>>emptyMap();
    }

    public void close() throws IOException {
        closed = true;
        closeSegment();
        if (passthrough) {
            upstream.close();
        }
    }

    // ------------------------------------------------------------------ segments

    /** Serves the next segment; false when the stream is over. */
    private boolean advance() throws IOException {
        if (live && lastSequence >= 0 && next >= segments.size() - 1) {
            // one segment is kept in reserve, so the window of the server cannot pass us
            if (!reload()) {
                return false;
            }
        }
        if (next >= segments.size()) {
            return false;
        }
        Segment segment = segments.get(next++);
        openSegment(segment);
        lastSequence = segment.sequence;
        return true;
    }

    /** Waits for the live window to move and returns true when there is something to serve. */
    private boolean reload() throws IOException {
        String url = variantUrl != null ? variantUrl : playlistUrl;
        long wait = (long) (targetDuration * 500);
        if (wait < MIN_RELOAD_MS) {
            wait = MIN_RELOAD_MS;
        } else if (wait > MAX_RELOAD_MS) {
            wait = MAX_RELOAD_MS;
        }
        long deadline = System.currentTimeMillis() + RELOAD_TIMEOUT_MS;
        while (!closed && System.currentTimeMillis() < deadline) {
            if (!sleep(wait)) {
                return false;
            }
            Playlist playlist = load(url);
            if (playlist.segments.isEmpty()) {
                continue;
            }
            segments = playlist.segments;
            targetDuration = playlist.targetDuration;
            live = !playlist.endList;
            int i = 0;
            while (i < segments.size() && segments.get(i).sequence <= lastSequence) {
                i++;
            }
            if (i < segments.size()) {
                next = i;
                return true;
            }
            if (segments.get(segments.size() - 1).sequence < lastSequence) {
                // the window of the server is behind what was served: take its last segment
                next = segments.size() - 1;
                return true;
            }
            // the window has not moved yet: keep waiting
        }
        return false;
    }

    private void openSegment(Segment segment) throws IOException {
        Key key = segment.key;
        byte[] secret = null;
        byte[] iv = null;
        if (key != null && !"NONE".equalsIgnoreCase(key.method)) {
            if (!"AES-128".equalsIgnoreCase(key.method)) {
                throw new IOException("HLS: unsupported encryption " + key.method);
            }
            // the key is fetched before the segment is opened: the upstream data source
            // serves one request at a time
            secret = secret(key.uri);
            iv = key.iv != null ? key.iv : sequenceIv(segment.sequence);
        }
        DataSpec spec = new DataSpec(Uri.parse(segment.uri), segment.offset, segment.length)
                .withRequestHeaders(headers);
        upstream.open(spec);
        InputStream raw = new SourceStream();
        if (secret == null) {
            in = raw;
            return;
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(secret, "AES"),
                    new IvParameterSpec(iv));
            in = new CipherInputStream(raw, cipher);
        } catch (Exception e) {
            closeQuietly();
            throw new IOException("HLS: cannot decrypt the segments (" + e + ")");
        }
    }

    private byte[] secret(String url) throws IOException {
        if (keyBytes == null || !url.equals(keyUri)) {
            keyBytes = fetchBytes(url, 0, C.LENGTH_UNSET);
            keyUri = url;
        }
        return keyBytes;
    }

    private void closeSegment() {
        InputStream stream = in;
        in = null;
        if (stream != null) {
            try {
                stream.close();
            } catch (IOException ignored) {
                // the connection is dropped anyway
            }
        }
    }

    private void closeQuietly() {
        try {
            upstream.close();
        } catch (IOException ignored) {
            // already closed
        }
    }

    private void reset() {
        closeSegment();
        closeQuietly();
        lastUri = null;
        passthrough = false;
        playlistUrl = null;
        variantUrl = null;
        segments = Collections.emptyList();
        next = 0;
        lastSequence = -1L;
        live = false;
        targetDuration = 4;
        skipRemaining = 0;
        init = null;
        initOffset = 0;
        keyBytes = null;
        keyUri = null;
    }

    /** @return false when the stream was closed while waiting */
    private boolean sleep(long millis) {
        long end = System.currentTimeMillis() + millis;
        while (!closed) {
            long left = end - System.currentTimeMillis();
            if (left <= 0) {
                return true;
            }
            try {
                Thread.sleep(Math.min(200L, left));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }

    /** Reads the upstream data source as a stream (so it can be wrapped by a cipher). */
    private final class SourceStream extends InputStream {
        public int read() throws IOException {
            int n = read(one, 0, 1);
            return n < 0 ? -1 : one[0] & 0xFF;
        }

        public int read(byte[] buffer, int offset, int length) throws IOException {
            int n;
            do {
                n = upstream.read(buffer, offset, length);
            } while (n == 0 && length > 0);
            return n;
        }

        public void close() throws IOException {
            upstream.close();
        }
    }

    // ------------------------------------------------------------------ HTTP helpers

    private Playlist load(String url) throws IOException {
        lastUri = url;
        byte[] data = fetchBytes(url, 0, C.LENGTH_UNSET);
        // relative addresses are resolved against the address the request ended at
        return parse(new String(data, "UTF-8"), lastUri == null ? url : lastUri);
    }

    private byte[] fetchBytes(String url, long offset, long length) throws IOException {
        DataSpec spec = new DataSpec(Uri.parse(url), offset, length).withRequestHeaders(headers);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        boolean opened = false;
        try {
            upstream.open(spec);
            opened = true;
            Uri finalUri = upstream.getUri();
            if (finalUri != null) {
                lastUri = finalUri.toString();
            }
            int n;
            while ((n = upstream.read(buffer, 0, buffer.length)) != -1) {
                out.write(buffer, 0, n);
                if (out.size() > MAX_TEXT_BYTES) {
                    throw new IOException("HLS: playlist too large");
                }
            }
        } finally {
            if (opened) {
                closeQuietly();
            }
        }
        return out.toByteArray();
    }

    // ------------------------------------------------------------------ playlist

    /** Parses a master or media playlist. {@code baseUrl} resolves the relative addresses. */
    static Playlist parse(String text, String baseUrl) {
        Playlist playlist = new Playlist();
        Key key = null;
        String map = null;
        long mapOffset = 0;
        long mapLength = C.LENGTH_UNSET;
        long rangeOffset = 0;
        long rangeLength = C.LENGTH_UNSET;
        long rangeEnd = 0;
        String rangeUri = null;
        long sequence = 0;
        boolean expectVariant = false;
        boolean expectSegment = false;
        long bandwidth = 0;
        int height = 0;

        String[] lines = text.split("\r\n|\n|\r");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.length() == 0) {
                continue;
            }
            if (line.charAt(0) == '#') {
                if (line.startsWith("#EXT-X-STREAM-INF:")) {
                    Map<String, String> a = attributes(line.substring(18));
                    bandwidth = parseLong(a.get("BANDWIDTH"), 0);
                    height = heightOf(a.get("RESOLUTION"));
                    expectVariant = true;
                } else if (line.startsWith("#EXT-X-TARGETDURATION:")) {
                    playlist.targetDuration = Math.max(1, parseDouble(line.substring(22), 4));
                } else if (line.startsWith("#EXT-X-MEDIA-SEQUENCE:")) {
                    sequence = parseLong(line.substring(22), 0);
                } else if (line.startsWith("#EXT-X-KEY:")) {
                    Map<String, String> a = attributes(line.substring(11));
                    key = new Key(a.get("METHOD"), resolve(baseUrl, a.get("URI")), hex(a.get("IV")));
                } else if (line.startsWith("#EXT-X-MAP:")) {
                    Map<String, String> a = attributes(line.substring(11));
                    map = resolve(baseUrl, a.get("URI"));
                    mapOffset = 0;
                    mapLength = C.LENGTH_UNSET;
                    long[] range = byteRange(a.get("BYTERANGE"), map, 0);
                    if (range != null) {
                        mapLength = range[0];
                        mapOffset = range[1];
                    }
                } else if (line.startsWith("#EXT-X-BYTERANGE:")) {
                    long[] range = byteRange(line.substring(17), rangeUri, rangeEnd);
                    if (range != null) {
                        rangeLength = range[0];
                        rangeOffset = range[1];
                    }
                } else if (line.startsWith("#EXTINF:")) {
                    expectSegment = true;
                } else if (line.startsWith("#EXT-X-ENDLIST")) {
                    playlist.endList = true;
                }
                continue;
            }
            if (expectVariant) {
                playlist.variants.add(new Variant(resolve(baseUrl, line), bandwidth, height));
                expectVariant = false;
            } else if (expectSegment) {
                String url = resolve(baseUrl, line);
                if (rangeLength == C.LENGTH_UNSET) {
                    rangeOffset = 0;
                }
                playlist.segments.add(new Segment(url, rangeOffset, rangeLength, sequence++, key,
                        map, mapOffset, mapLength));
                rangeEnd = rangeOffset + (rangeLength == C.LENGTH_UNSET ? 0 : rangeLength);
                rangeUri = url;
                rangeOffset = 0;
                rangeLength = C.LENGTH_UNSET;
                expectSegment = false;
            }
        }
        return playlist;
    }

    /** Picks a variant: the fastest one that is not taller than {@link #MAX_HEIGHT}. */
    private static String choose(List<Variant> variants) {
        Variant best = null;
        for (Variant v : variants) {
            if (v.height <= MAX_HEIGHT && (best == null || v.bandwidth > best.bandwidth)) {
                best = v;
            }
        }
        if (best == null) {
            for (Variant v : variants) {
                if (best == null || v.bandwidth > best.bandwidth) {
                    best = v;
                }
            }
        }
        return best == null ? null : best.uri;
    }

    /** Splits {@code KEY=VALUE,KEY="VALUE"} into a map (keys upper-cased). */
    private static Map<String, String> attributes(String text) {
        Map<String, String> out = new HashMap<String, String>();
        StringBuilder name = new StringBuilder();
        StringBuilder value = new StringBuilder();
        boolean inQuotes = false;
        boolean inValue = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    inQuotes = false;
                } else {
                    value.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
                inValue = true;
            } else if (c == '=' && !inValue) {
                inValue = true;
            } else if (c == ',' && inValue) {
                out.put(name.toString().trim().toUpperCase(Locale.US), value.toString().trim());
                name.setLength(0);
                value.setLength(0);
                inValue = false;
            } else if (inValue) {
                value.append(c);
            } else {
                name.append(c);
            }
        }
        if (name.length() > 0) {
            out.put(name.toString().trim().toUpperCase(Locale.US), value.toString().trim());
        }
        return out;
    }

    /** Makes a relative address of a playlist absolute and removes the "." / ".." parts. */
    static String resolve(String base, String ref) {
        if (ref == null) {
            return null;
        }
        String r = ref.trim();
        if (r.length() == 0) {
            return null;
        }
        if (r.startsWith("http://") || r.startsWith("https://")) {
            return normalize(r);
        }
        if (base == null) {
            return r;
        }
        int query = base.indexOf('?');
        String b = query >= 0 ? base.substring(0, query) : base;
        if (r.startsWith("/")) {
            int scheme = b.indexOf("://");
            int slash = scheme < 0 ? -1 : b.indexOf('/', scheme + 3);
            return normalize(slash < 0 ? b + r : b.substring(0, slash) + r);
        }
        int slash = b.lastIndexOf('/');
        return normalize(slash < 0 ? r : b.substring(0, slash + 1) + r);
    }

    /** Collapses the "." and ".." parts of the path of an absolute address. */
    private static String normalize(String url) {
        int scheme = url.indexOf("://");
        int start = scheme < 0 ? 0 : url.indexOf('/', scheme + 3);
        if (start < 0) {
            return url;
        }
        int query = url.indexOf('?', start);
        String prefix = url.substring(0, start);
        String path = query < 0 ? url.substring(start) : url.substring(start, query);
        String suffix = query < 0 ? "" : url.substring(query);
        String[] parts = path.split("/", -1);
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (".".equals(part)) {
                continue;
            }
            if ("..".equals(part) && out.size() > 1) {
                out.remove(out.size() - 1);
                continue;
            }
            out.add(part);
        }
        StringBuilder sb = new StringBuilder(prefix);
        for (int i = 0; i < out.size(); i++) {
            if (i > 0) {
                sb.append('/');
            }
            sb.append(out.get(i));
        }
        return sb.append(suffix).toString();
    }

    /** {@code length[@offset]}; without an offset the range follows the previous one. */
    private static long[] byteRange(String value, String uri, long previousEnd) {
        if (value == null || value.length() == 0) {
            return null;
        }
        int at = value.indexOf('@');
        try {
            long length = Long.parseLong(at < 0 ? value : value.substring(0, at));
            long offset = at < 0 ? previousEnd : Long.parseLong(value.substring(at + 1));
            return new long[]{length, offset};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int heightOf(String resolution) {
        if (resolution == null) {
            return 0;
        }
        int x = resolution.indexOf('x');
        if (x < 0) {
            return 0;
        }
        return (int) parseLong(resolution.substring(x + 1), 0);
    }

    private static long parseLong(String value, long fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double parseDouble(String value, double fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** {@code 0x...} into bytes; null when absent or malformed. */
    private static byte[] hex(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        if (v.startsWith("0x") || v.startsWith("0X")) {
            v = v.substring(2);
        }
        if (v.length() == 0 || v.length() % 2 != 0) {
            return null;
        }
        byte[] out = new byte[v.length() / 2];
        try {
            for (int i = 0; i < out.length; i++) {
                out[i] = (byte) Integer.parseInt(v.substring(i * 2, i * 2 + 2), 16);
            }
        } catch (NumberFormatException e) {
            return null;
        }
        return out;
    }

    /** Default IV of a segment: its media sequence number as a 16 byte big-endian number. */
    private static byte[] sequenceIv(long sequence) {
        byte[] iv = new byte[16];
        for (int i = 15; i >= 8; i--) {
            iv[i] = (byte) (sequence & 0xFF);
            sequence >>>= 8;
        }
        return iv;
    }
}
