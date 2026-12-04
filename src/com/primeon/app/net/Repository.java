package com.primeon.app.net;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.primeon.app.model.Category;
import com.primeon.app.model.MovieInfo;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Programme;
import com.primeon.app.model.ProfileStore;
import com.primeon.app.model.Series;
import com.primeon.app.model.SeriesInfo;
import com.primeon.app.model.Stream;
import com.primeon.app.model.UserInfo;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Per-profile data source: memory cache in front of the Xtream API, with a JSON disk cache
 * so the lists open instantly on the next launch. Every callback runs on the main thread.
 */
public class Repository {

    public interface Callback<T> {
        void onResult(T result);

        void onError(String message);
    }

    private interface Fetcher {
        String fetch() throws Exception;
    }

    private interface Parser<T> {
        T parse(String json) throws Exception;
    }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static Repository instance;
    private static String instanceProfileId = "";

    private final Context context;
    private final Profile profile;
    private final XtreamApi api;
    private final Map<String, Object> memory = new ConcurrentHashMap<String, Object>();

    public static synchronized Repository get(Context context) {
        Profile p = new ProfileStore(context).active();
        String id = p == null ? "" : p.id;
        if (instance == null || !instanceProfileId.equals(id)) {
            instance = new Repository(context.getApplicationContext(), p);
            instanceProfileId = id;
        }
        return instance;
    }

    public static synchronized void reset() {
        instance = null;
        instanceProfileId = "";
    }

    private Repository(Context context, Profile profile) {
        this.context = context;
        this.profile = profile;
        this.api = new XtreamApi(profile);
    }

    public Profile profile() {
        return profile;
    }

    public XtreamApi api() {
        return api;
    }

    /** Drops memory + disk caches of the current profile. */
    public void invalidate() {
        memory.clear();
        if (profile != null) {
            DiskCache.clear(context, profile.id);
        }
    }

    public void authenticate(Callback<UserInfo> cb) {
        if (!ready(cb)) {
            return;
        }
        load("auth", false, new Fetcher() {
            public String fetch() throws Exception {
                return api.fetch(api.actionUrl(null));
            }
        }, new Parser<UserInfo>() {
            public UserInfo parse(String json) throws Exception {
                return XtreamApi.parseUserInfo(json);
            }
        }, cb);
    }

    public void liveCategories(Callback<List<Category>> cb) {
        categories(XtreamApi.ACTION_LIVE_CATEGORIES, cb);
    }

    public void vodCategories(Callback<List<Category>> cb) {
        categories(XtreamApi.ACTION_VOD_CATEGORIES, cb);
    }

    public void seriesCategories(Callback<List<Category>> cb) {
        categories(XtreamApi.ACTION_SERIES_CATEGORIES, cb);
    }

    private void categories(final String action, Callback<List<Category>> cb) {
        if (!ready(cb)) {
            return;
        }
        load(action, true, new Fetcher() {
            public String fetch() throws Exception {
                return api.fetch(api.actionUrl(action));
            }
        }, new Parser<List<Category>>() {
            public List<Category> parse(String json) throws Exception {
                return XtreamApi.parseCategories(json);
            }
        }, cb);
    }

    public void liveStreams(Callback<List<Stream>> cb) {
        streams(XtreamApi.ACTION_LIVE_STREAMS, Stream.TYPE_LIVE, cb);
    }

    public void vodStreams(Callback<List<Stream>> cb) {
        streams(XtreamApi.ACTION_VOD_STREAMS, Stream.TYPE_MOVIE, cb);
    }

    private void streams(final String action, final int type, Callback<List<Stream>> cb) {
        if (!ready(cb)) {
            return;
        }
        load(action, true, new Fetcher() {
            public String fetch() throws Exception {
                return api.fetch(api.actionUrl(action));
            }
        }, new Parser<List<Stream>>() {
            public List<Stream> parse(String json) throws Exception {
                return XtreamApi.parseStreams(json, type);
            }
        }, cb);
    }

    public void series(Callback<List<Series>> cb) {
        if (!ready(cb)) {
            return;
        }
        load(XtreamApi.ACTION_SERIES, true, new Fetcher() {
            public String fetch() throws Exception {
                return api.fetch(api.actionUrl(XtreamApi.ACTION_SERIES));
            }
        }, new Parser<List<Series>>() {
            public List<Series> parse(String json) throws Exception {
                return XtreamApi.parseSeries(json);
            }
        }, cb);
    }

    public void seriesInfo(final int seriesId, Callback<SeriesInfo> cb) {
        if (!ready(cb)) {
            return;
        }
        load("series_info_" + seriesId, false, new Fetcher() {
            public String fetch() throws Exception {
                return api.fetch(api.actionUrl(XtreamApi.ACTION_SERIES_INFO, "series_id=" + seriesId));
            }
        }, new Parser<SeriesInfo>() {
            public SeriesInfo parse(String json) throws Exception {
                return XtreamApi.parseSeriesInfo(json);
            }
        }, cb);
    }

    /** Details of one movie (plot, cast, director, genre, duration). */
    public void vodInfo(final int vodId, Callback<MovieInfo> cb) {
        if (!ready(cb)) {
            return;
        }
        load("vod_info_" + vodId, true, new Fetcher() {
            public String fetch() throws Exception {
                return api.fetch(api.actionUrl(XtreamApi.ACTION_VOD_INFO, "vod_id=" + vodId));
            }
        }, new Parser<MovieInfo>() {
            public MovieInfo parse(String json) throws Exception {
                return XtreamApi.parseVodInfo(json);
            }
        }, cb);
    }

    /**
     * The current programme and the next ones of a live channel (small payload). Kept in
     * memory only: the guide changes during the day and the list asks for many channels.
     */
    public void shortEpg(final int streamId, Callback<List<Programme>> cb) {
        if (!ready(cb)) {
            return;
        }
        load("short_epg_" + streamId, false, new Fetcher() {
            public String fetch() throws Exception {
                return api.fetch(api.actionUrl(XtreamApi.ACTION_SHORT_EPG, "stream_id=" + streamId));
            }
        }, new Parser<List<Programme>>() {
            public List<Programme> parse(String json) throws Exception {
                return XtreamApi.parseEpg(json);
            }
        }, cb);
    }

    /**
     * Full programme guide of a channel. Falls back to the short guide when the server
     * does not answer the full table.
     */
    public void epg(final int streamId, final Callback<List<Programme>> cb) {
        if (!ready(cb)) {
            return;
        }
        load("epg_" + streamId, true, new Fetcher() {
            public String fetch() throws Exception {
                return api.fetch(api.actionUrl(XtreamApi.ACTION_SIMPLE_DATA_TABLE,
                        "stream_id=" + streamId));
            }
        }, new Parser<List<Programme>>() {
            public List<Programme> parse(String json) throws Exception {
                return XtreamApi.parseEpg(json);
            }
        }, new Callback<List<Programme>>() {
            public void onResult(List<Programme> result) {
                cb.onResult(result);
            }

            public void onError(String message) {
                shortEpg(streamId, cb);
            }
        });
    }

    // ---------------------------------------------------------------- internals

    private boolean ready(Callback<?> cb) {
        if (profile == null) {
            fail(cb, "Nenhum perfil cadastrado. Cadastre um código Xtream em Perfil.");
            return false;
        }
        if (profile.host.length() == 0 || profile.username.length() == 0) {
            fail(cb, "Perfil incompleto: preencha servidor e usuário.");
            return false;
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private <T> void load(final String key, final boolean persist, final Fetcher fetcher,
                          final Parser<T> parser, final Callback<T> cb) {
        Object cached = memory.get(key);
        if (cached != null) {
            deliver(cb, (T) cached);
            return;
        }
        POOL.execute(new Runnable() {
            public void run() {
                String json = null;
                boolean fromDisk = false;
                try {
                    if (persist) {
                        json = DiskCache.read(context, profile.id, key, false);
                        fromDisk = json != null;
                    }
                    if (!fromDisk) {
                        json = fetcher.fetch();
                    }
                    T value = parser.parse(json);
                    memory.put(key, value);
                    if (persist && !fromDisk) {
                        DiskCache.write(context, profile.id, key, json);
                    }
                    deliver(cb, value);
                } catch (Exception e) {
                    // Network/parse failure: fall back to a stale cache when available.
                    if (persist && !fromDisk) {
                        String stale = DiskCache.read(context, profile.id, key, true);
                        if (stale != null) {
                            try {
                                T value = parser.parse(stale);
                                memory.put(key, value);
                                deliver(cb, value);
                                return;
                            } catch (Exception ignored) {
                                // fall through to the error below
                            }
                        }
                    }
                    fail(cb, XtreamApi.describe(e));
                }
            }
        });
    }

    @SuppressWarnings("unchecked")
    private <T> void deliver(final Callback<T> cb, final Object value) {
        MAIN.post(new Runnable() {
            public void run() {
                cb.onResult((T) value);
            }
        });
    }

    private void fail(final Callback<?> cb, final String message) {
        MAIN.post(new Runnable() {
            public void run() {
                cb.onError(message);
            }
        });
    }
}
