package com.primeon.app.net;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;

/** Raw JSON cache on disk (one file per endpoint and profile). */
final class DiskCache {

    private static final long TTL_MS = 12L * 60L * 60L * 1000L;

    private DiskCache() {
    }

    private static File file(Context context, String profileId, String key) {
        File dir = new File(context.getCacheDir(), "primeon/" + profileId);
        return new File(dir, key + ".json");
    }

    static String read(Context context, String profileId, String key, boolean allowStale) {
        File f = file(context, profileId, key);
        if (!f.exists()) {
            return null;
        }
        RandomAccessFile raf = null;
        try {
            raf = new RandomAccessFile(f, "r");
            long length = raf.length();
            if (length < 2) {
                return null;
            }
            byte[] head = new byte[24];
            int read = raf.read(head);
            if (read <= 0) {
                return null;
            }
            String first = new String(head, 0, read, "UTF-8");
            int nl = first.indexOf('\n');
            if (nl <= 0) {
                return null;
            }
            long timestamp = Long.parseLong(first.substring(0, nl).trim());
            if (!allowStale && System.currentTimeMillis() - timestamp > TTL_MS) {
                return null;
            }
            long bodyLength = length - (nl + 1);
            if (bodyLength <= 0 || bodyLength > 80L * 1024L * 1024L) {
                return null;
            }
            byte[] data = new byte[(int) bodyLength];
            raf.seek(nl + 1);
            raf.readFully(data);
            return new String(data, "UTF-8");
        } catch (Exception e) {
            return null;
        } finally {
            if (raf != null) {
                try {
                    raf.close();
                } catch (Exception ignored) {
                    // nothing to do
                }
            }
        }
    }

    static void write(Context context, String profileId, String key, String json) {
        File f = file(context, profileId, key);
        try {
            File dir = f.getParentFile();
            if (dir != null && !dir.exists() && !dir.mkdirs()) {
                return;
            }
            File tmp = new File(f.getAbsolutePath() + ".tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                out.write((System.currentTimeMillis() + "\n").getBytes("UTF-8"));
                out.write(json.getBytes("UTF-8"));
                out.flush();
            } finally {
                out.close();
            }
            if (f.exists() && !f.delete()) {
                tmp.delete();
                return;
            }
            if (!tmp.renameTo(f)) {
                tmp.delete();
            }
        } catch (Exception ignored) {
            // Caching is best-effort.
        }
    }

    static void clear(Context context, String profileId) {
        deleteRecursively(new File(context.getCacheDir(), "primeon/" + profileId));
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursively(child);
            }
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}
