package org.aquejuguem.app;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/** Parser for BoardGameGeek collection CSV exports (e.g. collection1.csv). */
public final class BggCsv {
    private BggCsv() {
    }

    public static class CsvException extends Exception {
        public CsvException(String message) {
            super(message);
        }
    }

    public static List<SyncEntry> parse(InputStream in) throws IOException, CsvException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            char[] buf = new char[8192];
            int n;
            while ((n = reader.read(buf)) != -1) {
                sb.append(buf, 0, n);
            }
        }
        String text = sb.toString();
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
            text = text.substring(1);
        }
        List<List<String>> records = parseRecords(text);
        if (records.isEmpty()) {
            throw new CsvException("Empty CSV");
        }
        List<String> header = records.get(0);
        HashMap<String, Integer> col = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            col.put(header.get(i).trim().toLowerCase(Locale.ROOT), i);
        }
        Integer idIdx = col.get("objectid");
        Integer nameIdx = col.get("objectname");
        if (idIdx == null || nameIdx == null) {
            throw new CsvException("Not a BoardGameGeek collection CSV");
        }
        int ratingIdx = idx(col, "rating");
        int playsIdx = idx(col, "numplays");
        int ownIdx = idx(col, "own");
        int tradeIdx = idx(col, "fortrade");
        int preorderIdx = idx(col, "preordered");
        int wishlistIdx = idx(col, "wishlist");
        int averageIdx = idx(col, "average");
        int bAverageIdx = idx(col, "baverage");
        int rankIdx = idx(col, "rank");
        int minPlayersIdx = idx(col, "minplayers");
        int maxPlayersIdx = idx(col, "maxplayers");
        int playTimeIdx = idx(col, "playingtime");
        int maxPlayTimeIdx = idx(col, "maxplaytime");
        int minPlayTimeIdx = idx(col, "minplaytime");
        int yearIdx = idx(col, "yearpublished");
        int minAgeIdx = idx(col, "minage");
        int ageRangeIdx = idx(col, "bggrecagerange");
        int avgWeightIdx = idx(col, "avgweight");
        int weightIdx = idx(col, "weight");
        int itemTypeIdx = idx(col, "itemtype");
        int bestPlayersIdx = idx(col, "bggbestplayers");
        int recPlayersIdx = idx(col, "bggrecplayers");
        int collidIdx = idx(col, "collid");
        int acquisitionIdx = idx(col, "acquisitiondate");

        ArrayList<SyncEntry> out = new ArrayList<>();
        for (int r = 1; r < records.size(); r++) {
            List<String> row = records.get(r);
            if (row.isEmpty()) continue;
            int bggId = parseInt(get(row, idIdx));
            String name = get(row, nameIdx).trim();
            if (bggId <= 0 || name.isEmpty()) continue;
            SyncEntry e = new SyncEntry();
            e.bggId = bggId;
            e.name = name;
            e.year = parseInt(get(row, yearIdx));
            e.minPlayers = parseInt(get(row, minPlayersIdx));
            e.maxPlayers = parseInt(get(row, maxPlayersIdx));
            int playTime = parseInt(get(row, playTimeIdx));
            if (playTime <= 0) playTime = parseInt(get(row, maxPlayTimeIdx));
            if (playTime <= 0) playTime = parseInt(get(row, minPlayTimeIdx));
            e.playTime = playTime;
            int minAge = parseInt(get(row, minAgeIdx));
            if (minAge <= 0) minAge = leadingInt(get(row, ageRangeIdx));
            e.minAge = minAge;
            float avg = parseFloat(get(row, averageIdx));
            if (avg <= 0f) avg = parseFloat(get(row, bAverageIdx));
            e.bggAvg = avg;
            e.bggRank = parseInt(get(row, rankIdx));
            float weight = parseFloat(get(row, avgWeightIdx));
            if (avgWeightIdx < 0) weight = parseFloat(get(row, weightIdx));
            e.weight = weight;
            e.type = normalizeType(get(row, itemTypeIdx));
            e.bestPlayers = normalizePlayers(get(row, bestPlayersIdx));
            e.recPlayers = normalizePlayers(get(row, recPlayersIdx));
            float rating = parseFloat(get(row, ratingIdx));
            if (rating > 0f) e.userRating = rating;
            e.numplays = parseInt(get(row, playsIdx));
            e.own = flag(get(row, ownIdx));
            e.fortrade = flag(get(row, tradeIdx));
            e.preordered = flag(get(row, preorderIdx));
            e.wishlist = flag(get(row, wishlistIdx));
            e.collid = parseLong(get(row, collidIdx));
            e.acquisitionDate = normalizeDate(get(row, acquisitionIdx));
            e.detailsSynced = true;
            e.tagsSynced = false;
            out.add(e);
        }
        return out;
    }

    private static int idx(HashMap<String, Integer> col, String name) {
        Integer i = col.get(name);
        return i == null ? -1 : i;
    }

    private static String get(List<String> row, int idx) {
        if (idx < 0 || idx >= row.size()) return "";
        String s = row.get(idx);
        return s == null ? "" : s.trim();
    }

    private static boolean flag(String s) {
        return "1".equals(s) || "true".equalsIgnoreCase(s) || "yes".equalsIgnoreCase(s);
    }

    static String normalizeType(String raw) {
        String s = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (s.contains("expansion")) return "boardgameexpansion";
        return "boardgame";
    }

    /** Normalizes a comma separated list of player counts to ",2,3,4," form. */
    static String normalizePlayers(String raw) {
        if (raw == null) return "";
        String[] parts = raw.split("[,;\\s]+");
        java.util.TreeSet<Integer> values = new java.util.TreeSet<>();
        for (String part : parts) {
            String p = part.trim();
            if (p.endsWith("+")) p = p.substring(0, p.length() - 1);
            int n = parseInt(p);
            if (n > 0 && n <= 99) values.add(n);
        }
        if (values.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Integer v : values) sb.append(',').append(v);
        sb.append(',');
        return sb.toString();
    }

    private static long parseLong(String s) {
        if (s == null) return 0L;
        s = s.trim();
        if (s.isEmpty() || "N/A".equalsIgnoreCase(s)) return 0L;
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static String normalizeDate(String s) {
        if (s == null) return "";
        s = s.trim();
        if (s.isEmpty()) return "";
        // BGG CSV dates are normally YYYY-MM-DD; keep them sortable.
        return s;
    }

    private static int leadingInt(String s) {
        int end = 0;
        while (end < s.length() && Character.isDigit(s.charAt(end))) end++;
        if (end == 0) return 0;
        return parseInt(s.substring(0, end));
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

    private static List<List<String>> parseRecords(String text) {
        List<List<String>> records = new ArrayList<>();
        List<String> record = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        int n = text.length();
        for (int i = 0; i < n; i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < n && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(c);
                }
                continue;
            }
            if (c == '"') {
                if (field.length() == 0) {
                    inQuotes = true;
                } else {
                    field.append(c);
                }
            } else if (c == ',') {
                record.add(field.toString());
                field.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < n && text.charAt(i + 1) == '\n') {
                    i++;
                }
                record.add(field.toString());
                field.setLength(0);
                if (!(record.size() == 1 && record.get(0).isEmpty())) {
                    records.add(record);
                }
                record = new ArrayList<>();
            } else {
                field.append(c);
            }
        }
        if (field.length() > 0 || !record.isEmpty()) {
            record.add(field.toString());
            if (!(record.size() == 1 && record.get(0).isEmpty())) {
                records.add(record);
            }
        }
        return records;
    }
}
