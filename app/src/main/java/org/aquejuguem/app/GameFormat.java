package org.aquejuguem.app;

import android.content.Context;

import java.util.ArrayList;

public class GameFormat {
    public static String join(ArrayList<String> parts, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    public static String meta(Context ctx, GameItem g) {
        ArrayList<String> parts = new ArrayList<>();
        if (g.minPlayers > 0 && g.maxPlayers > 0) {
            if (g.minPlayers == g.maxPlayers) parts.add(ctx.getString(R.string.players_one, g.minPlayers));
            else parts.add(ctx.getString(R.string.players_range, g.minPlayers, g.maxPlayers));
        } else if (g.minPlayers > 0) {
            parts.add(ctx.getString(R.string.players_min, g.minPlayers));
        }
        if (g.playTime > 0) parts.add(ctx.getString(R.string.minutes, g.playTime));
        if (g.minAge > 0) parts.add(ctx.getString(R.string.age_plus, g.minAge));
        return join(parts, " · ");
    }

    public static String ratings(Context ctx, GameItem g) {
        ArrayList<String> parts = new ArrayList<>();
        if (g.bggAvg > 0f) {
            if (g.bggRank > 0) parts.add(ctx.getString(R.string.rating_bgg_rank, g.bggAvg, g.bggRank));
            else parts.add(ctx.getString(R.string.rating_bgg, g.bggAvg));
        }
        if (g.userRating > 0f) {
            if (g.numplays > 0) parts.add(ctx.getString(R.string.rating_mine_plays, g.userRating, g.numplays));
            else parts.add(ctx.getString(R.string.rating_mine, g.userRating));
        }
        return join(parts, "  ");
    }

    public static String shelves(Context ctx, GameItem g) {
        ArrayList<String> parts = new ArrayList<>();
        if (g.usernames != null && !g.usernames.isEmpty()) parts.add("[" + g.usernames + "]");
        if (g.own) parts.add(ctx.getString(R.string.status_own));
        if (g.wishlist) parts.add(ctx.getString(R.string.status_wishlist));
        if (g.fortrade) parts.add(ctx.getString(R.string.status_trade));
        if (g.preordered) parts.add(ctx.getString(R.string.status_preorder));
        return join(parts, " · ");
    }

    private static ArrayList<Integer> parsePlayerValues(String normalized) {
        ArrayList<Integer> vals = new ArrayList<>();
        if (normalized == null) return vals;
        String[] parts = normalized.split(",");
        boolean[] seen = new boolean[100];
        for (String part : parts) {
            try {
                int n = Integer.parseInt(part.trim());
                if (n > 0 && n < seen.length && !seen[n]) {
                    seen[n] = true;
                    vals.add(n);
                }
            } catch (NumberFormatException ignored) {
            }
        }
        java.util.Collections.sort(vals);
        return vals;
    }

    public static String bestPlayersLabel(String normalized) {
        ArrayList<Integer> vals = parsePlayerValues(normalized);
        if (vals.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("B:");
        int i = 0;
        boolean first = true;
        while (i < vals.size()) {
            int start = vals.get(i);
            int end = start;
            while (i + 1 < vals.size() && vals.get(i + 1) == end + 1) {
                i++;
                end = vals.get(i);
            }
            if (!first) sb.append(',');
            first = false;
            if (start == end) sb.append(start);
            else sb.append(start).append('-').append(end);
            i++;
        }
        return sb.toString();
    }

    public static String recPlayersLabel(String normalized) {
        ArrayList<Integer> vals = parsePlayerValues(normalized);
        if (vals.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("R:");
        for (int i = 0; i < vals.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(vals.get(i));
        }
        return sb.toString();
    }

    public static String bestRecLine(GameItem g) {
        String b = bestPlayersLabel(g.bestPlayers);
        String r = recPlayersLabel(g.recPlayers);
        if (b.isEmpty()) return r;
        if (r.isEmpty()) return b;
        return b + " · " + r;
    }

    public static String playersList(String normalized) {
        if (normalized == null) return "";
        String s = normalized.trim();
        if (s.startsWith(",")) s = s.substring(1);
        if (s.endsWith(",")) s = s.substring(0, s.length() - 1);
        if (s.isEmpty()) return "";
        String[] parts = s.split(",");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            String t = p.trim();
            if (t.isEmpty()) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(t);
        }
        return sb.toString();
    }
}
