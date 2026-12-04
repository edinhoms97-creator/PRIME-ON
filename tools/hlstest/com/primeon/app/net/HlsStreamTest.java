package com.primeon.app.net;

import androidx.media3.datasource.DataSpec;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class HlsStreamTest {

    private static int failures;

    private static void check(boolean ok, String what) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) {
            failures++;
        }
    }

    private static byte[] bytes(String s) {
        try {
            return s.getBytes("UTF-8");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static String text(byte[] b) {
        try {
            return new String(b, "UTF-8");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** Reads everything the bridge produces (up to limit bytes). */
    private static byte[] drain(HlsStream s, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[7];
        while (out.size() < limit) {
            int n = s.read(buf, 0, buf.length);
            if (n == -1) {
                break;
            }
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static byte[] join(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] p : parts) {
            out.write(p, 0, p.length);
        }
        return out.toByteArray();
    }

    private static byte[] seg(int i) {
        return bytes(String.format("SEG%02d-0123456789abcdef", i));
    }

    public static void main(String[] args) throws Exception {
        vod();
        master();
        live();
        liveStuck();
        encrypted();
        byteRange();
        initSegment();
        seek();
        passthrough();
        errors();
        redirected();
        System.out.println(failures == 0 ? "ALL PASS" : (failures + " FAILURE(S)"));
        if (failures > 0) {
            System.exit(1);
        }
    }

    private static void vod() throws Exception {
        MemSource up = new MemSource();
        up.files.put("http://h/live/u/p/1.m3u8", bytes(
                "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:4\n#EXT-X-MEDIA-SEQUENCE:0\n"
                        + "#EXTINF:4.0,\n0.ts\n#EXTINF:4.0,\nsub/1.ts\n#EXTINF:4.0,\nhttp://other/2.ts\n"
                        + "#EXT-X-ENDLIST\n"));
        up.files.put("http://h/live/u/p/0.ts", seg(0));
        up.files.put("http://h/live/u/p/sub/1.ts", seg(1));
        up.files.put("http://other/2.ts", seg(2));
        HlsStream s = new HlsStream(up);
        long len = s.open(new DataSpec(Uri.parse("http://h/live/u/p/1.m3u8")));
        check(len == -1, "vod: unknown length");
        byte[] all = drain(s, 1000);
        check(Arrays.equals(all, join(seg(0), seg(1), seg(2))), "vod: segments concatenated in order");
        s.close();
    }

    private static void master() throws Exception {
        MemSource up = new MemSource();
        up.files.put("http://h/m.m3u8", bytes(
                "#EXTM3U\n"
                        + "#EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360\nlow/index.m3u8\n"
                        + "#EXT-X-STREAM-INF:BANDWIDTH=6000000,RESOLUTION=1920x1080\nhigh/index.m3u8\n"
                        + "#EXT-X-STREAM-INF:BANDWIDTH=20000000,RESOLUTION=3840x2160\nuhd/index.m3u8\n"));
        up.files.put("http://h/high/index.m3u8", bytes(
                "#EXTM3U\n#EXT-X-TARGETDURATION:6\n#EXTINF:6.0,\na.ts\n#EXTINF:6.0,\nb.ts\n#EXT-X-ENDLIST\n"));
        up.files.put("http://h/low/index.m3u8", bytes("#EXTM3U\n#EXTINF:6.0,\nlow.ts\n#EXT-X-ENDLIST\n"));
        up.files.put("http://h/uhd/index.m3u8", bytes("#EXTM3U\n#EXTINF:6.0,\nuhd.ts\n#EXT-X-ENDLIST\n"));
        up.files.put("http://h/high/a.ts", seg(10));
        up.files.put("http://h/high/b.ts", seg(11));
        HlsStream s = new HlsStream(up);
        s.open(new DataSpec(Uri.parse("http://h/m.m3u8")));
        byte[] all = drain(s, 1000);
        check(Arrays.equals(all, join(seg(10), seg(11))), "master: 1080p variant chosen, not 4K");
        s.close();
    }

    private static void live() throws Exception {
        final MemSource up = new MemSource();
        final int window = 3;
        final int total = 12;
        for (int i = 0; i < total; i++) {
            up.files.put("http://h/live/" + i + ".ts", seg(i));
        }
        // the playlist moves one segment forward on every request
        final int[] base = {0};
        up.hook = new MemSource.Hook() {
            public void onOpen(String url) {
                if (!url.endsWith(".m3u8")) {
                    return;
                }
                StringBuilder sb = new StringBuilder("#EXTM3U\n#EXT-X-TARGETDURATION:1\n#EXT-X-MEDIA-SEQUENCE:"
                        + base[0] + "\n");
                for (int i = base[0]; i < Math.min(total, base[0] + window); i++) {
                    sb.append("#EXTINF:1.0,\n").append(i).append(".ts\n");
                }
                up.files.put(url, bytes(sb.toString()));
                base[0]++;
            }
        };
        HlsStream s = new HlsStream(up);
        s.open(new DataSpec(Uri.parse("http://h/live/x.m3u8")));
        byte[] all = drain(s, 26 * 6);
        String out = text(all);
        List<Integer> order = new ArrayList<Integer>();
        for (int i = 0; i < total; i++) {
            if (out.contains(String.format("SEG%02d", i))) {
                order.add(i);
            }
        }
        boolean increasing = true;
        for (int i = 1; i < order.size(); i++) {
            if (order.get(i) <= order.get(i - 1)) {
                increasing = false;
            }
        }
        check(increasing && order.size() >= 5 && order.get(order.size() - 1) >= 6,
                "live: window followed, segments served once and in order " + order);
        s.close();
    }

    private static void liveStuck() throws Exception {
        final MemSource up = new MemSource();
        for (int i = 0; i < 6; i++) {
            up.files.put("http://h/live/" + i + ".ts", seg(i));
        }
        final boolean[] moved = {false};
        up.hook = new MemSource.Hook() {
            public void onOpen(String url) {
                if (!url.endsWith(".m3u8") || !moved[0]) {
                    return;
                }
                up.files.put(url, bytes("#EXTM3U\n#EXT-X-TARGETDURATION:1\n#EXT-X-MEDIA-SEQUENCE:3\n"
                        + "#EXTINF:1.0,\n3.ts\n#EXTINF:1.0,\n4.ts\n#EXTINF:1.0,\n5.ts\n"));
            }
        };
        up.files.put("http://h/live/x.m3u8", bytes("#EXTM3U\n#EXT-X-TARGETDURATION:1\n"
                + "#EXT-X-MEDIA-SEQUENCE:0\n#EXTINF:1.0,\n0.ts\n#EXTINF:1.0,\n1.ts\n#EXTINF:1.0,\n2.ts\n"));
        final HlsStream s = new HlsStream(up);
        s.open(new DataSpec(Uri.parse("http://h/live/x.m3u8")));
        byte[] first = drain(s, 21 * 2); // two segments, without touching the third
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    Thread.sleep(1300L);
                } catch (InterruptedException e) {
                    // ignore
                }
                moved[0] = true;
            }
        });
        t.start();
        long start = System.currentTimeMillis();
        byte[] rest = drain(s, 22 * 2); // the reserved segment, then the next one of the moved window
        long took = System.currentTimeMillis() - start;
        t.join();
        String out = text(join(first, rest));
        String expected = text(seg(0)) + text(seg(1)) + text(seg(2)) + text(seg(3));
        check(expected.startsWith(out) && out.contains("SEG03") && !out.contains("SEG04"),
                "stuck window: waits, serves every segment once (" + out.length() + " bytes)");
        check(took >= 700L, "stuck window: waited for the server (" + took + " ms)");
        s.close();
    }

    private static void encrypted() throws Exception {
        MemSource up = new MemSource();
        byte[] key = new byte[16];
        for (int i = 0; i < 16; i++) {
            key[i] = (byte) (i * 7 + 1);
        }
        up.files.put("http://h/k.key", key);
        StringBuilder sb = new StringBuilder("#EXTM3U\n#EXT-X-TARGETDURATION:4\n#EXT-X-MEDIA-SEQUENCE:7\n"
                + "#EXT-X-KEY:METHOD=AES-128,URI=\"k.key\"\n");
        byte[][] cipherText = new byte[3][];
        for (int i = 0; i < 3; i++) {
            byte[] plain = plain(i);
            Cipher cipher = Cipher.getInstance("AES/CBC/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv(7 + i)));
            cipherText[i] = cipher.doFinal(plain);
            up.files.put("http://h/" + i + ".ts", cipherText[i]);
            sb.append("#EXTINF:4.0,\n").append(i).append(".ts\n");
        }
        sb.append("#EXT-X-ENDLIST\n");
        up.files.put("http://h/e.m3u8", bytes(sb.toString()));
        HlsStream s = new HlsStream(up);
        s.open(new DataSpec(Uri.parse("http://h/e.m3u8")));
        byte[] all = drain(s, 1000);
        boolean ok = Arrays.equals(all, join(plain(0), plain(1), plain(2)));
        if (!ok) {
            System.out.println("  got " + all.length + " bytes: " + text(all));
        }
        check(ok, "aes-128: decrypted with the sequence IV");
        s.close();
    }

    private static byte[] plain(int i) {
        return bytes(String.format("PLAIN%02d-0123456789abcdef01234567", i));
    }

    private static byte[] iv(long sequence) {
        byte[] iv = new byte[16];
        for (int i = 15; i >= 8; i--) {
            iv[i] = (byte) (sequence & 0xFF);
            sequence >>>= 8;
        }
        return iv;
    }

    private static void byteRange() throws Exception {
        MemSource up = new MemSource();
        byte[] file = join(seg(0), seg(1), seg(2));
        up.files.put("http://h/all.ts", file);
        int a = seg(0).length;
        int b = seg(1).length;
        up.files.put("http://h/r.m3u8", bytes("#EXTM3U\n#EXT-X-TARGETDURATION:4\n"
                + "#EXT-X-BYTERANGE:" + a + "@0\n#EXTINF:4.0,\nall.ts\n"
                + "#EXT-X-BYTERANGE:" + b + "\n#EXTINF:4.0,\nall.ts\n"
                + "#EXT-X-BYTERANGE:" + (file.length - a - b) + "@" + (a + b) + "\n#EXTINF:4.0,\nall.ts\n"
                + "#EXT-X-ENDLIST\n"));
        HlsStream s = new HlsStream(up);
        s.open(new DataSpec(Uri.parse("http://h/r.m3u8")));
        byte[] all = drain(s, 1000);
        check(Arrays.equals(all, file), "byte range: explicit and implicit offsets");
        s.close();
    }

    private static void initSegment() throws Exception {
        MemSource up = new MemSource();
        byte[] init = bytes("INIT-ftyp-moov");
        up.files.put("http://h/init.mp4", init);
        up.files.put("http://h/0.m4s", seg(0));
        up.files.put("http://h/1.m4s", seg(1));
        up.files.put("http://h/i.m3u8", bytes("#EXTM3U\n#EXT-X-TARGETDURATION:4\n"
                + "#EXT-X-MAP:URI=\"init.mp4\"\n#EXTINF:4.0,\n0.m4s\n#EXTINF:4.0,\n1.m4s\n#EXT-X-ENDLIST\n"));
        HlsStream s = new HlsStream(up);
        s.open(new DataSpec(Uri.parse("http://h/i.m3u8")));
        byte[] all = drain(s, 1000);
        check(Arrays.equals(all, join(init, seg(0), seg(1))), "fmp4: init segment served first");
        s.close();
    }

    private static void seek() throws Exception {
        MemSource up = new MemSource();
        up.files.put("http://h/v.m3u8", bytes("#EXTM3U\n#EXT-X-TARGETDURATION:4\n"
                + "#EXTINF:4.0,\n0.ts\n#EXTINF:4.0,\n1.ts\n#EXT-X-ENDLIST\n"));
        up.files.put("http://h/0.ts", seg(0));
        up.files.put("http://h/1.ts", seg(1));
        byte[] full = join(seg(0), seg(1));
        for (int skip : new int[]{0, 5, seg(0).length, seg(0).length + 3, full.length}) {
            HlsStream s = new HlsStream(up);
            s.open(new DataSpec(Uri.parse("http://h/v.m3u8"), skip, -1));
            byte[] all = drain(s, 1000);
            byte[] expected = Arrays.copyOfRange(full, skip, full.length);
            check(Arrays.equals(all, expected), "seek: open at byte " + skip);
            s.close();
        }
    }

    private static void passthrough() throws Exception {
        MemSource up = new MemSource();
        up.files.put("http://h/movie.mp4", seg(9));
        HlsStream s = new HlsStream(up);
        long len = s.open(new DataSpec(Uri.parse("http://h/movie.mp4")));
        byte[] all = drain(s, 1000);
        check(len == seg(9).length && Arrays.equals(all, seg(9)), "passthrough: plain file untouched");
        s.close();
    }

    private static void redirected() throws Exception {
        MemSource up = new MemSource();
        up.redirect = "http://edge/live/abc/index.m3u8";
        up.files.put("http://h/live/1.m3u8", bytes("#EXTM3U\n#EXT-X-TARGETDURATION:4\n"
                + "#EXTINF:4.0,\n../seg/0.ts\n#EXTINF:4.0,\n/seg/1.ts\n#EXT-X-ENDLIST\n"));
        up.files.put("http://edge/live/seg/0.ts", seg(0));
        up.files.put("http://edge/seg/1.ts", seg(1));
        HlsStream s = new HlsStream(up);
        s.open(new DataSpec(Uri.parse("http://h/live/1.m3u8")));
        byte[] all = drain(s, 1000);
        check(Arrays.equals(all, join(seg(0), seg(1))), "redirect: relative segments follow the final address");
        s.close();
    }

    private static void errors() throws Exception {
        MemSource up = new MemSource();
        up.files.put("http://h/empty.m3u8", bytes("#EXTM3U\n#EXT-X-ENDLIST\n"));
        HlsStream s = new HlsStream(up);
        boolean thrown = false;
        try {
            s.open(new DataSpec(Uri.parse("http://h/empty.m3u8")));
        } catch (IOException e) {
            thrown = true;
        }
        check(thrown, "errors: playlist without segments is refused");
        up.files.put("http://h/saes.m3u8", bytes("#EXTM3U\n#EXT-X-TARGETDURATION:4\n"
                + "#EXT-X-KEY:METHOD=SAMPLE-AES,URI=\"k\"\n#EXTINF:4.0,\n0.ts\n#EXT-X-ENDLIST\n"));
        up.files.put("http://h/0.ts", seg(0));
        HlsStream s2 = new HlsStream(up);
        thrown = false;
        try {
            s2.open(new DataSpec(Uri.parse("http://h/saes.m3u8")));
            drain(s2, 100);
        } catch (IOException e) {
            thrown = true;
        }
        check(thrown, "errors: unsupported encryption is refused");
        up.files.put("http://h/missing.m3u8", bytes("#EXTM3U\n#EXT-X-TARGETDURATION:4\n"
                + "#EXTINF:4.0,\n0.ts\n#EXTINF:4.0,\n404.ts\n#EXT-X-ENDLIST\n"));
        up.files.remove("http://h/0.ts");
        HlsStream s3 = new HlsStream(up);
        thrown = false;
        try {
            s3.open(new DataSpec(Uri.parse("http://h/missing.m3u8")));
            drain(s3, 1000);
        } catch (IOException e) {
            thrown = true;
        }
        check(thrown, "errors: a missing segment fails the load");
    }
}
