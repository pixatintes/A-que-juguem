package org.aquejuguem.app;

import android.util.Log;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public class BggClient {
    private static final String TAG = "AQueJuguem";
    private static final String COLLECTION_URL = "https://boardgamegeek.com/xmlapi2/collection";
    private static final String THING_URL = "https://boardgamegeek.com/xmlapi2/thing";
    private static final String USER_AGENT = "AQueJuguem/1.0 (org.aquejuguem.app; https://github.com/pixatintes/A-que-juguem)";

    // BGG XML API2 documentation recommends at most 20 ids per thing request.
    private static final int MAX_THING_IDS = 20;
    // BGG's XML API2 documentation notes that 5 seconds between requests seems
    // to suffice to avoid throttling. Keep a shared minimum interval.
    private static final long MIN_REQUEST_INTERVAL_MS = 5000L;
    private static final long MAX_BACKOFF_MS = 120000L;
    private static final int MAX_ATTEMPTS = 15;
    private static final Object THROTTLE_LOCK = new Object();
    private static long lastRequestAt;

    public static class ApiException extends Exception {
        public ApiException(String message) {
            super(message);
        }
    }

    public static class CancelledException extends Exception {
        public CancelledException() {
            super("Cancelled");
        }
    }

    public interface SyncCallback {
        boolean isCancelled();
        void onCollectionFetch(String username);
        void onDetailsProgress(String username, int done, int total);
    }

    private static class ThingInfo {
        int id;
        String type = "";
        float weight;
        float bggAvg;
        int rank;
        int minAge;
        int minPlayers;
        int maxPlayers;
        int playTime;
        String bestPlayers = "";
        String recPlayers = "";
        Set<String> categories = new LinkedHashSet<>();
        Set<String> mechanics = new LinkedHashSet<>();
        Set<String> families = new LinkedHashSet<>();
        Set<String> designers = new LinkedHashSet<>();
        Set<String> publishers = new LinkedHashSet<>();
    }

    public static List<SyncEntry> fetchCollection(String username, String token)
            throws ApiException, InterruptedException, CancelledException {
        return fetchCollection(username, token, null, null);
    }

    public static List<SyncEntry> fetchCollection(String username, String token,
                                                  Map<Integer, SyncEntry> cached)
            throws ApiException, InterruptedException, CancelledException {
        return fetchCollection(username, token, cached, null);
    }

    public static List<SyncEntry> fetchCollection(String username, String token,
                                                  Map<Integer, SyncEntry> cached,
                                                  SyncCallback callback)
            throws ApiException, InterruptedException, CancelledException {
        if (token == null || token.trim().isEmpty()) {
            throw new ApiException("No API token");
        }
        String encoded;
        try {
            encoded = URLEncoder.encode(username, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            encoded = username;
        }
        if (callback != null) {
            if (callback.isCancelled()) throw new CancelledException();
            callback.onCollectionFetch(username);
        }
        String url = COLLECTION_URL + "?username=" + encoded + "&stats=1";
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            HttpURLConnection conn = null;
            try {
                waitForRequestSlot(callback);
                conn = open(url, token);
                int code = conn.getResponseCode();
                if (code == 202) {
                    drainQuietly(conn.getInputStream());
                    continue;
                }
                if (code == 429 || code == 500 || code == 503) {
                    long delay = retryDelay(conn, attempt);
                    drainQuietly(conn.getErrorStream());
                    if (attempt == MAX_ATTEMPTS - 1) {
                        throw new ApiException("HTTP " + code + " " + conn.getResponseMessage());
                    }
                    sleepWithCancel(delay, callback);
                    continue;
                }
                if (code == 401 || code == 403) {
                    throw new ApiException("Unauthorized: check the BoardGameGeek API token");
                }
                if (code != 200) {
                    throw new ApiException("HTTP " + code + " " + conn.getResponseMessage());
                }
                List<SyncEntry> entries = parseCollection(conn.getInputStream());
                applyCached(entries, cached);
                enrich(entries, token, username, callback);
                return entries;
            } catch (CancelledException e) {
                throw e;
            } catch (ApiException e) {
                throw e;
            } catch (InterruptedException e) {
                throw e;
            } catch (IOException e) {
                if (attempt == MAX_ATTEMPTS - 1) {
                    throw new ApiException(e.getMessage() == null ? "Network error" : e.getMessage());
                }
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        throw new ApiException("BoardGameGeek did not return the collection in time");
    }

    private static HttpURLConnection open(String url, String token) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("Authorization", "Bearer " + token.trim());
        conn.setRequestProperty("Accept", "application/xml");
        conn.setRequestProperty("Accept-Encoding", "identity");
        conn.setRequestProperty("User-Agent", USER_AGENT);
        return conn;
    }

    private static void waitForRequestSlot(SyncCallback callback)
            throws InterruptedException, CancelledException {
        synchronized (THROTTLE_LOCK) {
            long target = lastRequestAt == 0 ? 0 : lastRequestAt + MIN_REQUEST_INTERVAL_MS;
            while (System.currentTimeMillis() < target) {
                if (callback != null && callback.isCancelled()) throw new CancelledException();
                long remaining = target - System.currentTimeMillis();
                Thread.sleep(Math.max(1L, Math.min(250L, remaining)));
            }
            if (callback != null && callback.isCancelled()) throw new CancelledException();
            lastRequestAt = System.currentTimeMillis();
        }
    }

    private static void sleepWithCancel(long millis, SyncCallback callback)
            throws InterruptedException, CancelledException {
        long end = System.currentTimeMillis() + millis;
        while (true) {
            if (callback != null && callback.isCancelled()) throw new CancelledException();
            long remaining = end - System.currentTimeMillis();
            if (remaining <= 0) return;
            Thread.sleep(Math.min(250L, remaining));
        }
    }

    private static long retryDelay(HttpURLConnection conn, int attempt) {
        long fallback = Math.min(MAX_BACKOFF_MS, MIN_REQUEST_INTERVAL_MS * (1L << Math.min(attempt, 4)));
        String header = conn.getHeaderField("Retry-After");
        if (header != null && !header.trim().isEmpty()) {
            String h = header.trim();
            try {
                long seconds = Long.parseLong(h);
                if (seconds >= 0) {
                    return Math.min(MAX_BACKOFF_MS, Math.max(MIN_REQUEST_INTERVAL_MS, seconds * 1000L));
                }
            } catch (NumberFormatException ignored) {
                try {
                    SimpleDateFormat fmt = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US);
                    fmt.setTimeZone(TimeZone.getTimeZone("GMT"));
                    Date date = fmt.parse(h);
                    if (date != null) {
                        long delta = date.getTime() - System.currentTimeMillis();
                        return Math.min(MAX_BACKOFF_MS, Math.max(MIN_REQUEST_INTERVAL_MS, delta));
                    }
                } catch (Exception ignored2) {
                }
            }
        }
        return fallback;
    }

    private static void applyCached(List<SyncEntry> entries, Map<Integer, SyncEntry> cached) {
        if (cached == null || cached.isEmpty()) return;
        for (SyncEntry e : entries) {
            SyncEntry old = cached.get(e.bggId);
            if (old == null) continue;
            if (old.type != null && !old.type.isEmpty()) e.type = old.type;
            if (e.weight <= 0f && old.weight > 0f) e.weight = old.weight;
            if (e.bestPlayers.isEmpty() && old.bestPlayers != null) e.bestPlayers = old.bestPlayers;
            if (e.recPlayers.isEmpty() && old.recPlayers != null) e.recPlayers = old.recPlayers;
            if (e.minAge <= 0 && old.minAge > 0) e.minAge = old.minAge;
            if (old.detailsSynced) e.detailsSynced = true;
            if (old.tagsSynced) {
                e.tagsSynced = true;
                e.categories.addAll(old.categories);
                e.mechanics.addAll(old.mechanics);
                e.families.addAll(old.families);
                e.designers.addAll(old.designers);
                e.publishers.addAll(old.publishers);
            }
        }
    }

    private static void enrich(List<SyncEntry> entries, String token, String username, SyncCallback callback)
            throws InterruptedException, CancelledException {
        if (entries == null || entries.isEmpty()) return;
        ArrayList<SyncEntry> pending = new ArrayList<>();
        for (SyncEntry e : entries) {
            if (!e.detailsSynced || !e.tagsSynced) pending.add(e);
        }
        if (pending.isEmpty()) return;
        int totalChunks = (pending.size() + MAX_THING_IDS - 1) / MAX_THING_IDS;
        int completed = 0;
        if (callback != null) callback.onDetailsProgress(username, 0, totalChunks);
        for (int start = 0; start < pending.size(); start += MAX_THING_IDS) {
            if (callback != null && callback.isCancelled()) return;
            int end = Math.min(pending.size(), start + MAX_THING_IDS);
            StringBuilder ids = new StringBuilder();
            for (int i = start; i < end; i++) {
                if (i > start) ids.append(',');
                ids.append(pending.get(i).bggId);
            }
            try {
                Map<Integer, ThingInfo> stats = fetchThingStats(ids.toString(), token, callback);
                for (int i = start; i < end; i++) {
                    SyncEntry e = pending.get(i);
                    ThingInfo info = stats.get(e.bggId);
                    if (info != null) {
                        if (info.type != null && !info.type.isEmpty()) e.type = info.type;
                        if (info.weight > 0f) e.weight = info.weight;
                        if (info.bggAvg > 0f) e.bggAvg = info.bggAvg;
                        if (info.rank > 0) e.bggRank = info.rank;
                        if (e.minAge <= 0 && info.minAge > 0) e.minAge = info.minAge;
                        if (e.minPlayers <= 0 && info.minPlayers > 0) e.minPlayers = info.minPlayers;
                        if (e.maxPlayers <= 0 && info.maxPlayers > 0) e.maxPlayers = info.maxPlayers;
                        if (e.playTime <= 0 && info.playTime > 0) e.playTime = info.playTime;
                        if (!info.bestPlayers.isEmpty()) e.bestPlayers = info.bestPlayers;
                        if (!info.recPlayers.isEmpty()) e.recPlayers = info.recPlayers;
                        e.categories.clear();
                        e.mechanics.clear();
                        e.families.clear();
                        e.designers.clear();
                        e.publishers.clear();
                        e.categories.addAll(info.categories);
                        e.mechanics.addAll(info.mechanics);
                        e.families.addAll(info.families);
                        e.designers.addAll(info.designers);
                        e.publishers.addAll(info.publishers);
                    }
                    e.detailsSynced = true;
                    e.tagsSynced = true;
                }
                completed++;
                if (callback != null) callback.onDetailsProgress(username, completed, totalChunks);
            } catch (CancelledException ex) {
                return;
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                Log.w(TAG, "Interrupted while loading game details", ex);
                return;
            } catch (Exception ex) {
                Log.w(TAG, "Could not load game details for group starting at " + start, ex);
                completed++;
                if (callback != null) callback.onDetailsProgress(username, completed, totalChunks);
            }
        }
    }

    private static Map<Integer, ThingInfo> fetchThingStats(String ids, String token, SyncCallback callback)
            throws ApiException, InterruptedException, CancelledException {
        String url = THING_URL + "?id=" + ids + "&stats=1";
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            HttpURLConnection conn = null;
            try {
                waitForRequestSlot(callback);
                conn = open(url, token);
                int code = conn.getResponseCode();
                if (code == 202) {
                    drainQuietly(conn.getInputStream());
                    continue;
                }
                if (code == 429 || code == 500 || code == 503) {
                    long delay = retryDelay(conn, attempt);
                    drainQuietly(conn.getErrorStream());
                    if (attempt == MAX_ATTEMPTS - 1) {
                        throw new ApiException("HTTP " + code + " " + conn.getResponseMessage());
                    }
                    sleepWithCancel(delay, callback);
                    continue;
                }
                if (code == 401 || code == 403) {
                    throw new ApiException("Unauthorized: check the BoardGameGeek API token");
                }
                if (code != 200) {
                    throw new ApiException("HTTP " + code + " " + conn.getResponseMessage());
                }
                return parseThingStats(conn.getInputStream());
            } catch (CancelledException e) {
                throw e;
            } catch (ApiException e) {
                throw e;
            } catch (InterruptedException e) {
                throw e;
            } catch (IOException e) {
                if (attempt == MAX_ATTEMPTS - 1) {
                    throw new ApiException(e.getMessage() == null ? "Network error" : e.getMessage());
                }
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        throw new ApiException("BoardGameGeek did not return game details in time");
    }

    private static Map<Integer, ThingInfo> parseThingStats(InputStream in) throws ApiException, IOException {
        Map<Integer, ThingInfo> out = new HashMap<>();
        try {
            XmlPullParser p = Xml.newPullParser();
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
            p.setInput(in, null);
            int ev = p.getEventType();
            while (ev != XmlPullParser.START_TAG && ev != XmlPullParser.END_DOCUMENT) {
                ev = p.next();
            }
            if (ev == XmlPullParser.END_DOCUMENT) throw new ApiException("Empty response");
            while (true) {
                ev = p.next();
                if (ev == XmlPullParser.END_DOCUMENT) break;
                if (ev == XmlPullParser.START_TAG && "item".equals(p.getName())) {
                    ThingInfo info = parseThingItem(p);
                    if (info.id > 0) out.put(info.id, info);
                } else if (ev == XmlPullParser.END_TAG && "items".equals(p.getName())) {
                    break;
                }
            }
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException("XML parse error: " + e.getMessage());
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
        return out;
    }

    private static ThingInfo parseThingItem(XmlPullParser p) throws Exception {
        ThingInfo info = new ThingInfo();
        info.id = parseInt(p.getAttributeValue(null, "id"));
        info.type = BggCsv.normalizeType(p.getAttributeValue(null, "type"));
        int depth = p.getDepth();
        int bestVotes = -1;
        int recVotes = -1;
        while (true) {
            int ev = p.next();
            if (ev == XmlPullParser.END_DOCUMENT) break;
            if (ev == XmlPullParser.END_TAG && p.getDepth() == depth) break;
            if (ev != XmlPullParser.START_TAG) continue;
            String tag = p.getName();
            if ("minplayers".equals(tag)) {
                info.minPlayers = parseInt(p.getAttributeValue(null, "value"));
                skip(p);
            } else if ("maxplayers".equals(tag)) {
                info.maxPlayers = parseInt(p.getAttributeValue(null, "value"));
                skip(p);
            } else if ("minage".equals(tag)) {
                info.minAge = parseInt(p.getAttributeValue(null, "value"));
                skip(p);
            } else if ("playingtime".equals(tag)) {
                info.playTime = parseInt(p.getAttributeValue(null, "value"));
                skip(p);
            } else if ("link".equals(tag)) {
                String type = p.getAttributeValue(null, "type");
                String value = p.getAttributeValue(null, "value");
                if (value != null) {
                    value = value.trim();
                    if (!value.isEmpty()) {
                        if ("boardgamecategory".equals(type)) info.categories.add(value);
                        else if ("boardgamemechanic".equals(type)) info.mechanics.add(value);
                        else if ("boardgamefamily".equals(type)) info.families.add(value);
                        else if ("boardgamedesigner".equals(type)) info.designers.add(value);
                        else if ("boardgamepublisher".equals(type)) info.publishers.add(value);
                    }
                }
                skip(p);
            } else if ("statistics".equals(tag)) {
                parseThingStatistics(p, info);
            } else if ("poll".equals(tag) && "suggested_numplayers".equals(p.getAttributeValue(null, "name"))) {
                int[] votes = new int[2];
                votes[0] = bestVotes;
                votes[1] = recVotes;
                parseSuggestedPoll(p, info, votes);
                bestVotes = votes[0];
                recVotes = votes[1];
            } else {
                skip(p);
            }
        }
        return info;
    }

    private static void parseThingStatistics(XmlPullParser p, ThingInfo info) throws Exception {
        int depth = p.getDepth();
        while (true) {
            int ev = p.next();
            if (ev == XmlPullParser.END_DOCUMENT) break;
            if (ev == XmlPullParser.END_TAG && p.getDepth() == depth) break;
            if (ev != XmlPullParser.START_TAG) continue;
            String tag = p.getName();
            if ("ratings".equals(tag)) {
                parseThingRatings(p, info);
            } else {
                skip(p);
            }
        }
    }

    private static void parseThingRatings(XmlPullParser p, ThingInfo info) throws Exception {
        int depth = p.getDepth();
        while (true) {
            int ev = p.next();
            if (ev == XmlPullParser.END_DOCUMENT) break;
            if (ev == XmlPullParser.END_TAG && p.getDepth() == depth) break;
            if (ev != XmlPullParser.START_TAG) continue;
            String tag = p.getName();
            if ("average".equals(tag)) {
                info.bggAvg = parseFloat(p.getAttributeValue(null, "value"));
                skip(p);
            } else if ("averageweight".equals(tag)) {
                info.weight = parseFloat(p.getAttributeValue(null, "value"));
                skip(p);
            } else if ("ranks".equals(tag)) {
                parseThingRanks(p, info);
            } else {
                skip(p);
            }
        }
    }

    private static void parseThingRanks(XmlPullParser p, ThingInfo info) throws Exception {
        int depth = p.getDepth();
        while (true) {
            int ev = p.next();
            if (ev == XmlPullParser.END_DOCUMENT) break;
            if (ev == XmlPullParser.END_TAG && p.getDepth() == depth) break;
            if (ev != XmlPullParser.START_TAG) continue;
            if ("rank".equals(p.getName()) && "boardgame".equals(p.getAttributeValue(null, "name"))) {
                int rank = parseInt(p.getAttributeValue(null, "value"));
                if (rank > 0) info.rank = rank;
            }
            skip(p);
        }
    }

    private static void parseSuggestedPoll(XmlPullParser p, ThingInfo info, int[] votes) throws Exception {
        int depth = p.getDepth();
        while (true) {
            int ev = p.next();
            if (ev == XmlPullParser.END_DOCUMENT) break;
            if (ev == XmlPullParser.END_TAG && p.getDepth() == depth) break;
            if (ev != XmlPullParser.START_TAG) continue;
            if ("results".equals(p.getName())) {
                String playersRaw = p.getAttributeValue(null, "numplayers");
                String players = playersRaw == null ? "" : playersRaw.replace("+", "").trim();
                int votesBest = -1;
                int votesRec = -1;
                int resultsDepth = p.getDepth();
                while (true) {
                    int rev = p.next();
                    if (rev == XmlPullParser.END_DOCUMENT) break;
                    if (rev == XmlPullParser.END_TAG && p.getDepth() == resultsDepth) break;
                    if (rev != XmlPullParser.START_TAG) continue;
                    if ("result".equals(p.getName())) {
                        String value = p.getAttributeValue(null, "value");
                        int nv = parseInt(p.getAttributeValue(null, "numvotes"));
                        if ("Best".equals(value)) votesBest = nv;
                        else if ("Recommended".equals(value)) votesRec = nv;
                    }
                    skip(p);
                }
                int n = parseInt(players);
                if (n > 0) {
                    if (votesBest > votes[0]) {
                        votes[0] = votesBest;
                        info.bestPlayers = "," + n + ",";
                    }
                    if (votesRec > votes[1]) {
                        votes[1] = votesRec;
                        info.recPlayers = "," + n + ",";
                    }
                }
            } else {
                skip(p);
            }
        }
    }

    private static void skip(XmlPullParser p) throws Exception {
        int depth = p.getDepth();
        while (true) {
            int ev = p.next();
            if (ev == XmlPullParser.END_DOCUMENT) return;
            if (ev == XmlPullParser.END_TAG && p.getDepth() == depth) return;
        }
    }

    private static void drainQuietly(InputStream in) {
        if (in == null) return;
        try {
            byte[] buf = new byte[1024];
            while (in.read(buf) != -1) {
            }
        } catch (IOException ignored) {
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static List<SyncEntry> parseCollection(InputStream in) throws ApiException, IOException {
        ArrayList<SyncEntry> out = new ArrayList<>();
        try {
            XmlPullParser p = Xml.newPullParser();
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
            p.setInput(in, null);
            int ev = p.getEventType();
            while (ev != XmlPullParser.START_TAG && ev != XmlPullParser.END_DOCUMENT) {
                ev = p.next();
            }
            if (ev == XmlPullParser.END_DOCUMENT) {
                throw new ApiException("Empty response");
            }
            String root = p.getName();
            if ("message".equals(root)) {
                String msg = p.nextText().trim();
                throw new ApiException(msg);
            }
            if ("errors".equals(root)) {
                String msg = readErrorMessage(p);
                throw new ApiException(msg == null ? "BoardGameGeek error" : msg);
            }
            if (!"items".equals(root)) {
                throw new ApiException("Unexpected response: " + root);
            }
            while (true) {
                ev = p.next();
                if (ev == XmlPullParser.END_DOCUMENT) break;
                if (ev == XmlPullParser.START_TAG && "item".equals(p.getName())) {
                    SyncEntry e = parseItem(p);
                    if (e.bggId > 0 && e.name != null && !e.name.isEmpty()) {
                        out.add(e);
                    }
                } else if (ev == XmlPullParser.END_TAG && "items".equals(p.getName())) {
                    break;
                }
            }
            return out;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException("XML parse error: " + e.getMessage());
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static String readErrorMessage(XmlPullParser p) {
        try {
            int depth = p.getDepth();
            while (true) {
                int ev = p.next();
                if (ev == XmlPullParser.END_DOCUMENT) return null;
                if (ev == XmlPullParser.START_TAG && "message".equals(p.getName())) {
                    return p.nextText().trim();
                }
                if (ev == XmlPullParser.END_TAG && p.getDepth() < depth) return null;
            }
        } catch (Exception e) {
            return null;
        }
    }

    private static SyncEntry parseItem(XmlPullParser p) throws Exception {
        SyncEntry e = new SyncEntry();
        e.bggId = parseInt(p.getAttributeValue(null, "objectid"));
        e.collid = parseLong(p.getAttributeValue(null, "collid"));
        String objectType = p.getAttributeValue(null, "subtype");
        if (objectType != null && objectType.contains("expansion")) {
            e.type = "boardgameexpansion";
        }
        int ev;
        while ((ev = p.next()) != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.END_TAG && "item".equals(p.getName())) break;
            if (ev != XmlPullParser.START_TAG) continue;
            String tag = p.getName();
            if ("name".equals(tag)) {
                e.name = p.nextText().trim();
            } else if ("yearpublished".equals(tag)) {
                e.year = parseInt(p.nextText());
            } else if ("image".equals(tag)) {
                e.imageUrl = p.nextText().trim();
            } else if ("thumbnail".equals(tag)) {
                e.thumbUrl = p.nextText().trim();
            } else if ("numplays".equals(tag)) {
                e.numplays = parseInt(p.nextText());
            } else if ("status".equals(tag)) {
                e.own = "1".equals(p.getAttributeValue(null, "own"));
                e.wishlist = "1".equals(p.getAttributeValue(null, "wishlist"));
                e.fortrade = "1".equals(p.getAttributeValue(null, "fortrade"));
                e.preordered = "1".equals(p.getAttributeValue(null, "preordered"));
            } else if ("stats".equals(tag)) {
                e.minPlayers = parseInt(p.getAttributeValue(null, "minplayers"));
                e.maxPlayers = parseInt(p.getAttributeValue(null, "maxplayers"));
                int pt = parseInt(p.getAttributeValue(null, "playingtime"));
                if (pt <= 0) pt = parseInt(p.getAttributeValue(null, "maxplaytime"));
                e.playTime = pt;
                e.minAge = parseInt(p.getAttributeValue(null, "minage"));
            } else if ("rating".equals(tag)) {
                float ur = parseFloat(p.getAttributeValue(null, "value"));
                if (ur > 0f) e.userRating = ur;
            } else if ("average".equals(tag)) {
                float av = parseFloat(p.getAttributeValue(null, "value"));
                if (av > 0f) e.bggAvg = av;
            } else if ("rank".equals(tag)) {
                String rname = p.getAttributeValue(null, "name");
                if ("boardgame".equals(rname)) {
                    int rank = parseInt(p.getAttributeValue(null, "value"));
                    if (rank > 0) e.bggRank = rank;
                }
            }
        }
        return e;
    }

    private static int parseInt(String s) {
        if (s == null) return 0;
        s = s.trim();
        if (s.isEmpty() || "N/A".equalsIgnoreCase(s)) return 0;
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            try {
                return (int) Float.parseFloat(s);
            } catch (NumberFormatException e2) {
                return 0;
            }
        }
    }

    private static long parseLong(String s) {
        if (s == null) return 0L;
        s = s.trim();
        if (s.isEmpty()) return 0L;
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static float parseFloat(String s) {
        if (s == null) return 0f;
        s = s.trim();
        if (s.isEmpty() || "N/A".equalsIgnoreCase(s)) return 0f;
        try {
            return Float.parseFloat(s);
        } catch (NumberFormatException e) {
            return 0f;
        }
    }
}
