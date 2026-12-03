package com.primeon.app.net;

import com.primeon.app.App;
import com.primeon.app.model.Category;
import com.primeon.app.model.Episode;
import com.primeon.app.model.MovieInfo;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Programme;
import com.primeon.app.model.Season;
import com.primeon.app.model.Series;
import com.primeon.app.model.SeriesInfo;
import com.primeon.app.model.Stream;
import com.primeon.app.model.UserInfo;
import com.primeon.app.util.Json;
import com.primeon.app.util.Texts;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Blocking Xtream Codes API client. All network calls must run off the main thread
 * (see {@link Repository}).
 */
public class XtreamApi {

    public static final String ACTION_LIVE_CATEGORIES = "get_live_categories";
    public static final String ACTION_LIVE_STREAMS = "get_live_streams";
    public static final String ACTION_VOD_CATEGORIES = "get_vod_categories";
    public static final String ACTION_VOD_STREAMS = "get_vod_streams";
    public static final String ACTION_SERIES_CATEGORIES = "get_series_categories";
    public static final String ACTION_SERIES = "get_series";
    public static final String ACTION_SERIES_INFO = "get_series_info";
    public static final String ACTION_VOD_INFO = "get_vod_info";
    public static final String ACTION_SHORT_EPG = "get_short_epg";
    public static final String ACTION_SIMPLE_DATA_TABLE = "get_simple_data_table";

    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 40000;
    private static final int MAX_REDIRECTS = 6;

    private final Profile profile;
    private final String base;

    public XtreamApi(Profile profile) {
        this.profile = profile;
        this.base = normalizeHost(profile == null ? "" : profile.host);
    }

    /** "host:port" / "http://host/path/" -> "http://host/path" (scheme added when missing). */
    public static String normalizeHost(String raw) {
        String h = raw == null ? "" : raw.trim();
        while (h.endsWith("/")) {
            h = h.substring(0, h.length() - 1);
        }
        if (h.length() == 0) {
            return h;
        }
        String lower = h.toLowerCase();
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            h = "http://" + h;
        }
        return h;
    }

    public String base() {
        return base;
    }

    public String liveUrl(int streamId, String extension) {
        return streamUrl("live", streamId, extension, "ts");
    }

    public String vodUrl(int streamId, String extension) {
        return streamUrl("movie", streamId, extension, "mp4");
    }

    public String episodeUrl(int episodeId, String extension) {
        return streamUrl("series", episodeId, extension, "mp4");
    }

    /**
     * Addresses of a live channel, best first. Xtream servers answer the MPEG-TS output for
     * every channel; the HLS playlist comes next (it is played through {@code HlsStream}) and
     * the MP4 output last.
     */
    public List<String> liveUrls(int streamId, String extension) {
        return urls("live", streamId, extension, new String[]{"ts", "m3u8", "mp4"}, false);
    }

    /** Addresses of a movie, best first: the container sent by the panel, then the usual ones. */
    public List<String> vodUrls(int streamId, String extension) {
        return urls("movie", streamId, extension, new String[]{"mp4", "mkv", "m3u8"}, true);
    }

    /** Addresses of an episode, best first (see {@link #vodUrls}). */
    public List<String> episodeUrls(int episodeId, String extension) {
        return urls("series", episodeId, extension, new String[]{"mp4", "mkv", "m3u8"}, true);
    }

    private List<String> urls(String kind, int id, String extension, String[] fallback,
                              boolean extensionFirst) {
        List<String> out = new ArrayList<String>();
        String ext = extension == null ? "" : extension.trim().toLowerCase(Locale.US);
        if (extensionFirst && ext.length() > 0) {
            out.add(streamUrl(kind, id, ext, ""));
        }
        for (int i = 0; i < fallback.length; i++) {
            String url = streamUrl(kind, id, fallback[i], "");
            if (!out.contains(url)) {
                out.add(url);
            }
        }
        if (!extensionFirst && ext.length() > 0) {
            String url = streamUrl(kind, id, ext, "");
            if (!out.contains(url)) {
                out.add(url);
            }
        }
        return out;
    }

    private String streamUrl(String kind, int id, String extension, String fallbackExt) {
        String ext = extension == null ? "" : extension.trim().toLowerCase();
        if (ext.length() == 0) {
            ext = fallbackExt;
        }
        return base + "/" + kind + "/" + enc(profile.username) + "/" + enc(profile.password) + "/" + id + "." + ext;
    }

    public String actionUrl(String action) {
        return actionUrl(action, null);
    }

    public String actionUrl(String action, String extraQuery) {
        StringBuilder sb = new StringBuilder(base);
        sb.append("/player_api.php?username=").append(enc(profile.username));
        sb.append("&password=").append(enc(profile.password));
        if (action != null && action.length() > 0) {
            sb.append("&action=").append(action);
        }
        if (extraQuery != null && extraQuery.length() > 0) {
            sb.append("&").append(extraQuery);
        }
        return sb.toString();
    }

    private static String enc(String s) {
        if (s == null) {
            return "";
        }
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    /** Performs the HTTP GET and returns the body. Follows redirects across protocols. */
    public String fetch(String url) throws IOException {
        String current = url;
        for (int redirect = 0; redirect <= MAX_REDIRECTS; redirect++) {
            HttpURLConnection c = (HttpURLConnection) new URL(current).openConnection();
            try {
                c.setConnectTimeout(CONNECT_TIMEOUT_MS);
                c.setReadTimeout(READ_TIMEOUT_MS);
                c.setInstanceFollowRedirects(false);
                c.setRequestProperty("User-Agent", App.USER_AGENT);
                c.setRequestProperty("Accept", "application/json");
                int code = c.getResponseCode();
                if (code == HttpURLConnection.HTTP_MOVED_PERM
                        || code == HttpURLConnection.HTTP_MOVED_TEMP
                        || code == HttpURLConnection.HTTP_SEE_OTHER
                        || code == 307 || code == 308) {
                    String location = c.getHeaderField("Location");
                    if (location == null || location.length() == 0) {
                        throw new IOException("Redirecionamento inválido do servidor");
                    }
                    current = new URL(new URL(current), location).toString();
                    continue;
                }
                InputStream in = (code >= 200 && code < 300) ? c.getInputStream() : c.getErrorStream();
                if (in == null) {
                    throw new IOException("Servidor respondeu HTTP " + code);
                }
                String body = readAll(in);
                if (code < 200 || code >= 300) {
                    throw new IOException("Servidor respondeu HTTP " + code);
                }
                return body;
            } finally {
                c.disconnect();
            }
        }
        throw new IOException("Redirecionamentos demais");
    }

    private static String readAll(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), "UTF-8");
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
                // nothing to do
            }
        }
    }

    // ---------------------------------------------------------------- parsing

    public static UserInfo parseUserInfo(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        JSONObject ui = root.optJSONObject("user_info");
        if (ui == null) {
            throw new JSONException("Resposta inválida: usuário ou senha incorretos");
        }
        UserInfo info = new UserInfo();
        info.username = Json.str(ui, "username");
        info.status = Json.str(ui, "status");
        info.expDate = Json.str(ui, "exp_date");
        info.maxConnections = Json.integer(ui, "max_connections", 0);
        info.activeConnections = Json.integer(ui, "active_cons", 0);
        info.trial = "1".equals(Json.str(ui, "is_trial"));
        JSONObject si = root.optJSONObject("server_info");
        if (si != null) {
            info.serverTime = Json.str(si, "time_now");
        }
        return info;
    }

    public static List<Category> parseCategories(String json) throws JSONException {
        List<Category> out = new ArrayList<Category>();
        JSONArray arr = new JSONArray(json);
        for (JSONObject o : Json.objects(arr)) {
            String name = Json.str(o, "category_name");
            String id = Json.str(o, "category_id");
            if (name.length() == 0) {
                continue;
            }
            Category category = new Category(id, name);
            category.locked = "1".equals(Json.str(o, "is_adult")) || isAdultName(name);
            out.add(category);
        }
        return out;
    }

    public static List<Stream> parseStreams(String json, int type) throws JSONException {
        List<Stream> out = new ArrayList<Stream>();
        JSONArray arr = new JSONArray(json);
        for (JSONObject o : Json.objects(arr)) {
            Stream s = new Stream();
            s.id = Json.integer(o, "stream_id", 0);
            if (s.id == 0) {
                s.id = Json.integer(o, "id", 0);
            }
            s.name = Json.str(o, "name");
            s.icon = Json.str(o, "stream_icon");
            s.categoryId = Json.str(o, "category_id");
            s.extension = Json.str(o, "container_extension");
            s.rating = Texts.rating(Json.str(o, "rating"));
            s.year = Texts.year(Json.str(o, "year"));
            s.added = Json.longer(o, "added", 0);
            s.num = Json.integer(o, "num", 0);
            s.type = type;
            if (s.id != 0 && s.name.length() > 0) {
                out.add(s);
            }
        }
        return out;
    }

    /** First landscape picture of "backdrop_path" (may be a list or a single string). */
    private static String firstBackdrop(JSONObject o) {
        Object value = o.opt("backdrop_path");
        if (value instanceof JSONArray) {
            JSONArray arr = (JSONArray) value;
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "");
                if (s.length() > 0) {
                    return s;
                }
            }
        } else if (value instanceof String) {
            return (String) value;
        }
        return "";
    }

    /** Details of one movie (get_vod_info). */
    public static MovieInfo parseVodInfo(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        JSONObject meta = root.optJSONObject("info");
        if (meta == null) {
            meta = root;
        }
        MovieInfo info = new MovieInfo();
        info.name = Json.str(meta, "name");
        info.cover = Json.str(meta, "movie_image");
        info.backdrop = firstBackdrop(meta);
        info.plot = Json.str(meta, "plot");
        info.cast = Json.str(meta, "cast");
        info.director = Json.str(meta, "director");
        info.genre = Json.str(meta, "genre");
        info.age = Json.str(meta, "age");
        info.year = Texts.year(Json.str(meta, "releasedate"));
        if (info.year.length() == 0) {
            info.year = Texts.year(Json.str(meta, "releaseDate"));
        }
        info.rating = Texts.rating(Json.str(meta, "rating"));
        info.country = Json.str(meta, "country");
        info.duration = Json.str(meta, "duration");
        info.durationSeconds = Json.longer(meta, "duration_secs", 0);
        return info;
    }

    /**
     * Programme guide of one channel (get_short_epg / get_simple_data_table). Titles and
     * descriptions are base64 encoded by most panels; plain text is kept as it is.
     */
    public static List<Programme> parseEpg(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        JSONArray arr = root.optJSONArray("epg_listings");
        List<Programme> out = new ArrayList<Programme>();
        for (JSONObject o : Json.objects(arr)) {
            Programme p = new Programme();
            p.title = decode(Json.str(o, "title"));
            p.description = decode(Json.str(o, "description"));
            p.start = epochMillis(Json.longer(o, "start_timestamp", 0), Json.str(o, "start"));
            p.stop = epochMillis(Json.longer(o, "stop_timestamp", 0), Json.str(o, "end"));
            p.nowPlaying = "1".equals(Json.str(o, "now_playing"));
            if (p.title.length() > 0 && p.stop > p.start) {
                out.add(p);
            }
        }
        Collections.sort(out, new Comparator<Programme>() {
            public int compare(Programme a, Programme b) {
                return a.start < b.start ? -1 : (a.start > b.start ? 1 : 0);
            }
        });
        return out;
    }

    private static long epochMillis(long seconds, String text) {
        if (seconds > 0) {
            return seconds * 1000L;
        }
        if (text == null || text.length() == 0) {
            return 0L;
        }
        try {
            SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
            format.setLenient(true);
            return format.parse(text.trim()).getTime();
        } catch (Exception e) {
            return 0L;
        }
    }

    private static String decode(String raw) {
        if (raw == null || raw.length() == 0) {
            return "";
        }
        String s = raw.trim();
        if (s.length() >= 4 && s.length() % 4 == 0 && s.matches("[A-Za-z0-9+/]+={0,2}")) {
            try {
                String text = new String(Base64.decode(s, Base64.DEFAULT), "UTF-8");
                if (isPrintable(text)) {
                    return text.trim();
                }
            } catch (Exception ignored) {
                // not base64: keep the raw text
            }
        }
        return s;
    }

    private static boolean isPrintable(String text) {
        if (text.length() == 0) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == 0xFFFD || (c < 0x20 && c != '\n' && c != '\r' && c != '\t')) {
                return false;
            }
        }
        return true;
    }

    /** Adult / protected categories are marked with the key icon in the category panel. */
    public static boolean isAdultName(String name) {
        String n = Texts.fold(name);
        return n.contains("adult") || n.contains("xxx") || n.contains("+18") || n.contains("18+")
                || n.contains("porn") || n.contains("sexo") || n.contains("erotic")
                || n.contains("hentai");
    }

    public static List<Series> parseSeries(String json) throws JSONException {
        List<Series> out = new ArrayList<Series>();
        JSONArray arr = new JSONArray(json);
        for (JSONObject o : Json.objects(arr)) {
            Series s = new Series();
            s.id = Json.integer(o, "series_id", 0);
            if (s.id == 0) {
                s.id = Json.integer(o, "id", 0);
            }
            s.name = Json.str(o, "name");
            s.cover = Json.str(o, "cover");
            s.categoryId = Json.str(o, "category_id");
            s.rating = Texts.rating(Json.str(o, "rating"));
            s.year = Texts.year(Json.str(o, "releaseDate"));
            s.plot = Json.str(o, "plot");
            s.added = Json.longer(o, "last_modified", 0);
            if (s.id != 0 && s.name.length() > 0) {
                out.add(s);
            }
        }
        return out;
    }

    public static SeriesInfo parseSeriesInfo(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        SeriesInfo info = new SeriesInfo();
        JSONObject meta = root.optJSONObject("info");
        if (meta != null) {
            info.name = Json.str(meta, "name");
            info.cover = Json.str(meta, "cover");
            info.backdrop = firstBackdrop(meta);
            info.plot = Json.str(meta, "plot");
            info.cast = Json.str(meta, "cast");
            info.director = Json.str(meta, "director");
            info.genre = Json.str(meta, "genre");
            info.age = Json.str(meta, "age");
            info.year = Texts.year(Json.str(meta, "releaseDate"));
            info.rating = Texts.rating(Json.str(meta, "rating"));
        }

        Map<Integer, List<Episode>> bySeason = new TreeMap<Integer, List<Episode>>();
        Object episodesObj = root.opt("episodes");
        if (episodesObj instanceof JSONObject) {
            JSONObject episodes = (JSONObject) episodesObj;
            Iterator<String> keys = episodes.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                int seasonNumber = parseInt(key, 0);
                JSONArray arr = episodes.optJSONArray(key);
                if (arr == null) {
                    continue;
                }
                for (JSONObject o : Json.objects(arr)) {
                    addEpisode(bySeason, o, seasonNumber);
                }
            }
        } else if (episodesObj instanceof JSONArray) {
            for (JSONObject o : Json.objects((JSONArray) episodesObj)) {
                addEpisode(bySeason, o, Json.integer(o, "season", 0));
            }
        }

        JSONArray seasons = root.optJSONArray("seasons");
        if (seasons != null) {
            for (JSONObject o : Json.objects(seasons)) {
                Season s = new Season();
                s.number = Json.integer(o, "season_number", 0);
                s.name = Json.str(o, "name");
                s.cover = Json.str(o, "cover");
                List<Episode> eps = bySeason.get(s.number);
                s.episodeCount = eps == null ? Json.integer(o, "episode_count", 0) : eps.size();
                if (s.number > 0) {
                    info.seasons.add(s);
                }
            }
        }
        if (info.seasons.isEmpty()) {
            for (Integer seasonNumber : bySeason.keySet()) {
                Season s = new Season();
                s.number = seasonNumber;
                s.name = "Temporada " + seasonNumber;
                s.episodeCount = bySeason.get(seasonNumber).size();
                info.seasons.add(s);
            }
        }
        Collections.sort(info.seasons, new Comparator<Season>() {
            public int compare(Season a, Season b) {
                return a.number - b.number;
            }
        });
        for (Season s : info.seasons) {
            List<Episode> eps = bySeason.get(s.number);
            info.episodes.put(s.number, eps == null ? new ArrayList<Episode>() : eps);
        }
        return info;
    }

    private static void addEpisode(Map<Integer, List<Episode>> bySeason, JSONObject o, int seasonNumber) {
        Episode e = new Episode();
        e.id = Json.integer(o, "id", 0);
        e.title = Json.str(o, "title");
        e.extension = Json.str(o, "container_extension");
        e.season = Json.integer(o, "season", seasonNumber);
        if (e.season <= 0) {
            e.season = seasonNumber;
        }
        e.number = Json.integer(o, "episode_num", 0);
        JSONObject meta = o.optJSONObject("info");
        if (meta != null) {
            e.duration = Json.str(meta, "duration");
            e.plot = Json.str(meta, "plot");
            e.rating = Texts.rating(Json.str(meta, "rating"));
            e.cover = Json.str(meta, "movie_image");
        }
        if (e.cover.length() == 0) {
            e.cover = Json.str(o, "movie_image");
        }
        if (e.id == 0) {
            return;
        }
        if (e.title.length() == 0) {
            e.title = "Episódio " + e.number;
        }
        List<Episode> list = bySeason.get(e.season);
        if (list == null) {
            list = new ArrayList<Episode>();
            bySeason.put(e.season, list);
        }
        list.add(e);
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    /** Friendly Portuguese message for a network/parse failure. */
    public static String describe(Throwable t) {
        if (t instanceof UnknownHostException) {
            return "Servidor não encontrado. Verifique o endereço.";
        }
        if (t instanceof ConnectException) {
            return "Não foi possível conectar ao servidor.";
        }
        if (t instanceof SocketTimeoutException) {
            return "O servidor demorou para responder.";
        }
        if (t instanceof JSONException) {
            return "Resposta inválida do servidor. Verifique usuário e senha.";
        }
        String m = t.getMessage();
        if (m == null || m.length() == 0) {
            m = t.getClass().getSimpleName();
        }
        return m;
    }
}
