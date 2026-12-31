package org.aquejuguem.app;

import android.os.Bundle;

import java.util.ArrayList;

public class FilterCriteria {
    public final ArrayList<Long> shelfIds = new ArrayList<>();
    public String text = "";
    public int players;
    public int bestPlayers;
    public int recPlayers;
    public int timeRange;
    public int yearMin;
    public int yearMax;
    /** 0 = any, 1 = base game, 2 = expansion. Base games are shown by default. */
    public int type = 1;
    public int age;
    public float weightMin;
    public float weightMax;
    public float bggMin;
    public float bggMax;
    public float mineMin;
    public float mineMax;
    public int playsMin = -1;
    public int playsMax = -1;
    /** 0 = any, 1 = yes, 2 = no. Owned games are shown by default. */
    public int own = 1;
    public int trade;
    public int wishlist;
    public int preorder;
    public ArrayList<String> categories = new ArrayList<>();
    public ArrayList<String> mechanics = new ArrayList<>();
    public ArrayList<String> families = new ArrayList<>();
    public boolean categoryAnd;
    public boolean mechanicAnd;
    public boolean familyAnd;
    public String designer = "";
    public String publisher = "";
    /** 0 = name, 1 = plays, 2 = my rating, 3 = BGG rating, 4 = BGG rank,
     *  5 = acquisition date, 6 = date added (collid) */
    public int sort;
    public boolean sortReverse;

    public FilterCriteria copy() {
        FilterCriteria c = new FilterCriteria();
        c.shelfIds.addAll(shelfIds);
        c.text = text;
        c.players = players;
        c.bestPlayers = bestPlayers;
        c.recPlayers = recPlayers;
        c.timeRange = timeRange;
        c.yearMin = yearMin;
        c.yearMax = yearMax;
        c.type = type;
        c.age = age;
        c.weightMin = weightMin;
        c.weightMax = weightMax;
        c.bggMin = bggMin;
        c.bggMax = bggMax;
        c.mineMin = mineMin;
        c.mineMax = mineMax;
        c.playsMin = playsMin;
        c.playsMax = playsMax;
        c.own = own;
        c.trade = trade;
        c.wishlist = wishlist;
        c.preorder = preorder;
        c.categories.addAll(categories);
        c.mechanics.addAll(mechanics);
        c.families.addAll(families);
        c.categoryAnd = categoryAnd;
        c.mechanicAnd = mechanicAnd;
        c.familyAnd = familyAnd;
        c.designer = designer;
        c.publisher = publisher;
        c.sort = sort;
        c.sortReverse = sortReverse;
        return c;
    }

    public boolean hasText() {
        return text != null && !text.trim().isEmpty();
    }

    public int activeCount() {
        int n = 0;
        if (players > 0) n++;
        if (bestPlayers > 0) n++;
        if (recPlayers > 0) n++;
        if (timeRange > 0) n++;
        if (yearMin > 0 || yearMax > 0) n++;
        if (type > 0) n++;
        if (age > 0) n++;
        if (weightMin > 0f || weightMax > 0f) n++;
        if (bggMin > 0f || bggMax > 0f) n++;
        if (mineMin > 0f || mineMax > 0f) n++;
        if (playsMin >= 0 || playsMax >= 0) n++;
        if (own > 0) n++;
        if (trade > 0) n++;
        if (wishlist > 0) n++;
        if (preorder > 0) n++;
        if (!categories.isEmpty()) n++;
        if (!mechanics.isEmpty()) n++;
        if (!families.isEmpty()) n++;
        if (designer != null && !designer.isEmpty()) n++;
        if (publisher != null && !publisher.isEmpty()) n++;
        return n;
    }

    public String toPresetJson() {
        org.json.JSONObject o = new org.json.JSONObject();
        try {
            o.put("players", players);
            o.put("bestPlayers", bestPlayers);
            o.put("recPlayers", recPlayers);
            o.put("timeRange", timeRange);
            o.put("yearMin", yearMin);
            o.put("yearMax", yearMax);
            o.put("type", type);
            o.put("age", age);
            o.put("weightMin", weightMin);
            o.put("weightMax", weightMax);
            o.put("bggMin", bggMin);
            o.put("bggMax", bggMax);
            o.put("mineMin", mineMin);
            o.put("mineMax", mineMax);
            o.put("playsMin", playsMin);
            o.put("playsMax", playsMax);
            o.put("playsSentinel", true);
            o.put("own", own);
            o.put("trade", trade);
            o.put("wishlist", wishlist);
            o.put("preorder", preorder);
            o.put("category", new org.json.JSONArray(categories));
            o.put("mechanic", new org.json.JSONArray(mechanics));
            o.put("family", new org.json.JSONArray(families));
            o.put("categoryAnd", categoryAnd);
            o.put("mechanicAnd", mechanicAnd);
            o.put("familyAnd", familyAnd);
            o.put("designer", designer);
            o.put("publisher", publisher);
        } catch (Exception ignored) {
        }
        return o.toString();
    }

    public static FilterCriteria fromPresetJson(String json) {
        FilterCriteria c = new FilterCriteria();
        if (json == null || json.trim().isEmpty()) return c;
        try {
            org.json.JSONObject o = new org.json.JSONObject(json);
            c.players = o.optInt("players", 0);
            c.bestPlayers = o.optInt("bestPlayers", 0);
            c.recPlayers = o.optInt("recPlayers", 0);
            c.timeRange = o.optInt("timeRange", 0);
            c.yearMin = o.optInt("yearMin", 0);
            c.yearMax = o.optInt("yearMax", 0);
            c.type = o.optInt("type", 1);
            c.age = o.optInt("age", 0);
            c.weightMin = (float) o.optDouble("weightMin", 0);
            c.weightMax = (float) o.optDouble("weightMax", 0);
            c.bggMin = (float) o.optDouble("bggMin", 0);
            c.bggMax = (float) o.optDouble("bggMax", 0);
            c.mineMin = (float) o.optDouble("mineMin", 0);
            c.mineMax = (float) o.optDouble("mineMax", 0);
            if (o.optBoolean("playsSentinel", false)) {
                c.playsMin = o.optInt("playsMin", -1);
                c.playsMax = o.optInt("playsMax", -1);
            } else {
                int oldMin = o.optInt("playsMin", 0);
                int oldMax = o.optInt("playsMax", 0);
                c.playsMin = oldMin > 0 ? oldMin : -1;
                c.playsMax = oldMax > 0 ? oldMax : -1;
            }
            c.own = o.optInt("own", 1);
            c.trade = o.optInt("trade", 0);
            c.wishlist = o.optInt("wishlist", 0);
            c.preorder = o.optInt("preorder", 0);
            readStringList(o, "category", c.categories);
            readStringList(o, "mechanic", c.mechanics);
            readStringList(o, "family", c.families);
            c.categoryAnd = o.optBoolean("categoryAnd", false);
            c.mechanicAnd = o.optBoolean("mechanicAnd", false);
            c.familyAnd = o.optBoolean("familyAnd", false);
            c.designer = o.optString("designer", "");
            c.publisher = o.optString("publisher", "");
        } catch (Exception e) {
            return new FilterCriteria();
        }
        return c;
    }

    private static void readStringList(org.json.JSONObject o, String key, ArrayList<String> out) {
        out.clear();
        org.json.JSONArray arr = o.optJSONArray(key);
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                String v = arr.optString(i, "").trim();
                if (!v.isEmpty()) out.add(v);
            }
            return;
        }
        String single = o.optString(key, "").trim();
        if (!single.isEmpty()) out.add(single);
    }

    public Bundle toBundle() {
        Bundle b = new Bundle();
        long[] ids = new long[shelfIds.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = shelfIds.get(i);
        b.putLongArray("shelfIds", ids);
        b.putString("text", text);
        b.putInt("players", players);
        b.putInt("bestPlayers", bestPlayers);
        b.putInt("recPlayers", recPlayers);
        b.putInt("timeRange", timeRange);
        b.putInt("yearMin", yearMin);
        b.putInt("yearMax", yearMax);
        b.putInt("type", type);
        b.putInt("age", age);
        b.putFloat("weightMin", weightMin);
        b.putFloat("weightMax", weightMax);
        b.putFloat("bggMin", bggMin);
        b.putFloat("bggMax", bggMax);
        b.putFloat("mineMin", mineMin);
        b.putFloat("mineMax", mineMax);
        b.putInt("playsMin", playsMin);
        b.putInt("playsMax", playsMax);
        b.putInt("own", own);
        b.putInt("trade", trade);
        b.putInt("wishlist", wishlist);
        b.putInt("preorder", preorder);
        b.putStringArray("category", categories.toArray(new String[0]));
        b.putStringArray("mechanic", mechanics.toArray(new String[0]));
        b.putStringArray("family", families.toArray(new String[0]));
        b.putBoolean("categoryAnd", categoryAnd);
        b.putBoolean("mechanicAnd", mechanicAnd);
        b.putBoolean("familyAnd", familyAnd);
        b.putString("designer", designer);
        b.putString("publisher", publisher);
        b.putInt("sort", sort);
        b.putBoolean("sortReverse", sortReverse);
        return b;
    }

    public static FilterCriteria fromBundle(Bundle b) {
        FilterCriteria c = new FilterCriteria();
        if (b == null) return c;
        long[] ids = b.getLongArray("shelfIds");
        if (ids != null) {
            for (long id : ids) c.shelfIds.add(id);
        }
        c.text = b.getString("text", "");
        c.players = b.getInt("players", 0);
        c.bestPlayers = b.getInt("bestPlayers", 0);
        c.recPlayers = b.getInt("recPlayers", 0);
        c.timeRange = b.getInt("timeRange", 0);
        c.yearMin = b.getInt("yearMin", 0);
        c.yearMax = b.getInt("yearMax", 0);
        c.type = b.getInt("type", 1);
        c.age = b.getInt("age", 0);
        c.weightMin = b.getFloat("weightMin", 0f);
        c.weightMax = b.getFloat("weightMax", 0f);
        c.bggMin = b.getFloat("bggMin", 0f);
        c.bggMax = b.getFloat("bggMax", 0f);
        c.mineMin = b.getFloat("mineMin", 0f);
        c.mineMax = b.getFloat("mineMax", 0f);
        c.playsMin = b.getInt("playsMin", -1);
        c.playsMax = b.getInt("playsMax", -1);
        c.own = b.getInt("own", 1);
        c.trade = b.getInt("trade", 0);
        c.wishlist = b.getInt("wishlist", 0);
        c.preorder = b.getInt("preorder", 0);
        String[] cats = b.getStringArray("category");
        if (cats != null) java.util.Collections.addAll(c.categories, cats);
        String[] mechs = b.getStringArray("mechanic");
        if (mechs != null) java.util.Collections.addAll(c.mechanics, mechs);
        String[] fams = b.getStringArray("family");
        if (fams != null) java.util.Collections.addAll(c.families, fams);
        c.categoryAnd = b.getBoolean("categoryAnd", false);
        c.mechanicAnd = b.getBoolean("mechanicAnd", false);
        c.familyAnd = b.getBoolean("familyAnd", false);
        c.designer = b.getString("designer", "");
        c.publisher = b.getString("publisher", "");
        c.sort = b.getInt("sort", 0);
        c.sortReverse = b.getBoolean("sortReverse", false);
        return c;
    }
}
