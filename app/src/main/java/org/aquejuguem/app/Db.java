package org.aquejuguem.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Db extends SQLiteOpenHelper {
    private static final String NAME = "aquejuguem.db";
    private static final int VERSION = 6;

    public Db(Context context) {
        super(context.getApplicationContext(), NAME, null, VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE collections(" +
                "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "username TEXT NOT NULL UNIQUE COLLATE NOCASE," +
                "last_sync INTEGER NOT NULL DEFAULT 0," +
                "last_count INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE games(" +
                "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "bgg_id INTEGER NOT NULL UNIQUE," +
                "name TEXT NOT NULL," +
                "year INTEGER NOT NULL DEFAULT 0," +
                "image_url TEXT," +
                "thumb_url TEXT," +
                "min_players INTEGER NOT NULL DEFAULT 0," +
                "max_players INTEGER NOT NULL DEFAULT 0," +
                "play_time INTEGER NOT NULL DEFAULT 0," +
                "min_age INTEGER NOT NULL DEFAULT 0," +
                "bgg_avg REAL NOT NULL DEFAULT 0," +
                "bgg_rank INTEGER NOT NULL DEFAULT 0," +
                "weight REAL NOT NULL DEFAULT 0," +
                "item_type TEXT NOT NULL DEFAULT 'boardgame'," +
                "best_players TEXT NOT NULL DEFAULT ''," +
                "rec_players TEXT NOT NULL DEFAULT ''," +
                "details_synced INTEGER NOT NULL DEFAULT 0," +
                "tags_synced INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE collection_games(" +
                "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "collection_id INTEGER NOT NULL," +
                "game_id INTEGER NOT NULL," +
                "own INTEGER NOT NULL DEFAULT 0," +
                "wishlist INTEGER NOT NULL DEFAULT 0," +
                "fortrade INTEGER NOT NULL DEFAULT 0," +
                "preordered INTEGER NOT NULL DEFAULT 0," +
                "user_rating REAL NOT NULL DEFAULT 0," +
                "numplays INTEGER NOT NULL DEFAULT 0," +
                "collid INTEGER NOT NULL DEFAULT 0," +
                "acquisition_date TEXT NOT NULL DEFAULT ''," +
                "UNIQUE(collection_id, game_id) ON CONFLICT REPLACE)");
        db.execSQL("CREATE TABLE game_tags(" +
                "game_id INTEGER NOT NULL," +
                "kind TEXT NOT NULL," +
                "value TEXT NOT NULL," +
                "UNIQUE(game_id, kind, value))");
        db.execSQL("CREATE INDEX idx_cg_collection ON collection_games(collection_id)");
        db.execSQL("CREATE INDEX idx_cg_game ON collection_games(game_id)");
        db.execSQL("CREATE INDEX idx_tags_lookup ON game_tags(kind, value)");
        db.execSQL("CREATE TABLE filter_presets(" +
                "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT NOT NULL UNIQUE COLLATE NOCASE," +
                "data TEXT NOT NULL)");
        db.execSQL("CREATE TABLE view_presets(" +
                "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT NOT NULL UNIQUE COLLATE NOCASE," +
                "data TEXT NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE games ADD COLUMN weight REAL NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE games ADD COLUMN item_type TEXT NOT NULL DEFAULT 'boardgame'");
            db.execSQL("ALTER TABLE games ADD COLUMN best_players TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE games ADD COLUMN rec_players TEXT NOT NULL DEFAULT ''");
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE games ADD COLUMN details_synced INTEGER NOT NULL DEFAULT 0");
            db.execSQL("UPDATE games SET details_synced = 1 WHERE weight > 0 OR best_players != '' OR rec_players != ''");
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE games ADD COLUMN tags_synced INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE collection_games ADD COLUMN collid INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE collection_games ADD COLUMN acquisition_date TEXT NOT NULL DEFAULT ''");
            db.execSQL("CREATE TABLE game_tags(" +
                    "game_id INTEGER NOT NULL," +
                    "kind TEXT NOT NULL," +
                    "value TEXT NOT NULL," +
                    "UNIQUE(game_id, kind, value))");
            db.execSQL("CREATE INDEX idx_tags_lookup ON game_tags(kind, value)");
        }
        if (oldVersion < 5) {
            db.execSQL("CREATE TABLE filter_presets(" +
                    "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "name TEXT NOT NULL UNIQUE COLLATE NOCASE," +
                    "data TEXT NOT NULL)");
        }
        if (oldVersion < 6) {
            db.execSQL("CREATE TABLE view_presets(" +
                    "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "name TEXT NOT NULL UNIQUE COLLATE NOCASE," +
                    "data TEXT NOT NULL)");
        }
    }

    public long addShelf(String username) {
        String u = username == null ? "" : username.trim();
        if (u.isEmpty()) return -1;
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.rawQuery("SELECT _id FROM collections WHERE username = ? COLLATE NOCASE", new String[]{u});
        try {
            if (c.moveToFirst()) return -1;
        } finally {
            c.close();
        }
        ContentValues v = new ContentValues();
        v.put("username", u);
        return db.insert("collections", null, v);
    }

    public ArrayList<Shelf> getShelves() {
        ArrayList<Shelf> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT c._id, c.username, c.last_sync, c.last_count FROM collections c ORDER BY c.username COLLATE NOCASE", null);
        try {
            while (c.moveToNext()) {
                out.add(new Shelf(c.getLong(0), c.getString(1), c.getLong(2), c.getInt(3)));
            }
        } finally {
            c.close();
        }
        return out;
    }

    public void deleteShelf(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("collection_games", "collection_id=?", new String[]{String.valueOf(id)});
            db.delete("collections", "_id=?", new String[]{String.valueOf(id)});
            db.execSQL("DELETE FROM games WHERE _id NOT IN (SELECT DISTINCT game_id FROM collection_games)");
            cleanupOrphanTags(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void clearAll() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("filter_presets", null, null);
            db.delete("view_presets", null, null);
            db.delete("game_tags", null, null);
            db.delete("collection_games", null, null);
            db.delete("games", null, null);
            db.delete("collections", null, null);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void saveCollection(long shelfId, List<SyncEntry> entries) {
        SQLiteDatabase db = getWritableDatabase();
        long now = System.currentTimeMillis();
        db.beginTransaction();
        try {
            ArrayList<Integer> oldIds = new ArrayList<>();
            ArrayList<String> oldDates = new ArrayList<>();
            ArrayList<Long> oldCollids = new ArrayList<>();
            Cursor oc = db.rawQuery(
                    "SELECT g.bgg_id, cg.acquisition_date, cg.collid FROM collection_games cg JOIN games g ON g._id = cg.game_id WHERE cg.collection_id=?",
                    new String[]{String.valueOf(shelfId)});
            try {
                while (oc.moveToNext()) {
                    oldIds.add(oc.getInt(0));
                    String acq = oc.getString(1);
                    oldDates.add(acq == null ? "" : acq);
                    oldCollids.add(oc.getLong(2));
                }
            } finally {
                oc.close();
            }
            HashMap<Integer, String> oldDateByBgg = new HashMap<>();
            HashMap<Integer, Long> oldCollidByBgg = new HashMap<>();
            for (int i = 0; i < oldIds.size(); i++) {
                oldDateByBgg.put(oldIds.get(i), oldDates.get(i));
                oldCollidByBgg.put(oldIds.get(i), oldCollids.get(i));
            }
            db.delete("collection_games", "collection_id=?", new String[]{String.valueOf(shelfId)});
            for (SyncEntry e : entries) {
                long gameId = findGameId(db, e.bggId);
                ContentValues gv = new ContentValues();
                gv.put("bgg_id", e.bggId);
                gv.put("name", e.name);
                gv.put("year", e.year);
                gv.put("image_url", e.imageUrl == null ? "" : e.imageUrl);
                gv.put("thumb_url", e.thumbUrl == null ? "" : e.thumbUrl);
                gv.put("min_players", e.minPlayers);
                gv.put("max_players", e.maxPlayers);
                gv.put("play_time", e.playTime);
                gv.put("min_age", e.minAge);
                gv.put("bgg_avg", e.bggAvg);
                gv.put("bgg_rank", e.bggRank);
                gv.put("weight", e.weight);
                gv.put("item_type", e.type == null || e.type.isEmpty() ? "boardgame" : e.type);
                gv.put("best_players", e.bestPlayers == null ? "" : e.bestPlayers);
                gv.put("rec_players", e.recPlayers == null ? "" : e.recPlayers);
                gv.put("details_synced", e.detailsSynced ? 1 : 0);
                if (e.tagsSynced) gv.put("tags_synced", 1);
                if (gameId > 0) {
                    db.update("games", gv, "_id=?", new String[]{String.valueOf(gameId)});
                } else {
                    gameId = db.insert("games", null, gv);
                }
                if (e.tagsSynced) {
                    db.delete("game_tags", "game_id=?", new String[]{String.valueOf(gameId)});
                    insertTags(db, gameId, "category", e.categories);
                    insertTags(db, gameId, "mechanic", e.mechanics);
                    insertTags(db, gameId, "family", e.families);
                    insertTags(db, gameId, "designer", e.designers);
                    insertTags(db, gameId, "publisher", e.publishers);
                }
                ContentValues cg = new ContentValues();
                cg.put("collection_id", shelfId);
                cg.put("game_id", gameId);
                cg.put("own", e.own ? 1 : 0);
                cg.put("wishlist", e.wishlist ? 1 : 0);
                cg.put("fortrade", e.fortrade ? 1 : 0);
                cg.put("preordered", e.preordered ? 1 : 0);
                cg.put("user_rating", e.userRating);
                cg.put("numplays", e.numplays);
                long collid = e.collid;
                if (collid <= 0 && oldCollidByBgg.containsKey(e.bggId)) {
                    Long oldColl = oldCollidByBgg.get(e.bggId);
                    if (oldColl != null) collid = oldColl;
                }
                String acqDate = e.acquisitionDate == null ? "" : e.acquisitionDate;
                if (acqDate.isEmpty() && oldDateByBgg.containsKey(e.bggId)) {
                    String oldDate = oldDateByBgg.get(e.bggId);
                    if (oldDate != null) acqDate = oldDate;
                }
                cg.put("collid", collid);
                cg.put("acquisition_date", acqDate);
                db.insert("collection_games", null, cg);
            }
            db.execSQL("DELETE FROM games WHERE _id NOT IN (SELECT DISTINCT game_id FROM collection_games)");
            cleanupOrphanTags(db);
            ContentValues sv = new ContentValues();
            sv.put("last_sync", now);
            sv.put("last_count", entries.size());
            db.update("collections", sv, "_id=?", new String[]{String.valueOf(shelfId)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private long findGameId(SQLiteDatabase db, int bggId) {
        Cursor c = db.rawQuery("SELECT _id FROM games WHERE bgg_id=?", new String[]{String.valueOf(bggId)});
        try {
            return c.moveToFirst() ? c.getLong(0) : -1;
        } finally {
            c.close();
        }
    }

    private static void insertTags(SQLiteDatabase db, long gameId, String kind, List<String> values) {
        if (values == null) return;
        for (String value : values) {
            if (value == null) continue;
            String v = value.trim();
            if (v.isEmpty()) continue;
            ContentValues tv = new ContentValues();
            tv.put("game_id", gameId);
            tv.put("kind", kind);
            tv.put("value", v);
            db.insertWithOnConflict("game_tags", null, tv, SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    private static void cleanupOrphanTags(SQLiteDatabase db) {
        db.execSQL("DELETE FROM game_tags WHERE game_id NOT IN (SELECT _id FROM games)");
    }

    public ArrayList<GameItem> searchGames(FilterCriteria f) {
        ArrayList<GameItem> out = new ArrayList<>();
        if (f == null || f.shelfIds.isEmpty()) return out;
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT g._id, g.bgg_id, g.name, g.year, g.image_url, g.thumb_url, g.min_players, g.max_players, g.play_time, g.min_age, g.bgg_avg, g.bgg_rank, ");
        sql.append("g.weight, g.item_type, g.best_players, g.rec_players, ");
        sql.append("MAX(cg.user_rating) AS user_rating, SUM(cg.numplays) AS numplays, GROUP_CONCAT(DISTINCT c.username) AS usernames, ");
        sql.append("MAX(cg.own) AS own, MAX(cg.wishlist) AS wishlist, MAX(cg.fortrade) AS fortrade, MAX(cg.preordered) AS preordered ");
        sql.append("FROM games g JOIN collection_games cg ON cg.game_id = g._id JOIN collections c ON c._id = cg.collection_id WHERE cg.collection_id IN (");
        appendPlaceholders(sql, f.shelfIds.size());
        sql.append(")");
        ArrayList<String> args = new ArrayList<>();
        for (Long id : f.shelfIds) args.add(String.valueOf(id));

        if (f.hasText()) {
            sql.append(" AND g.name LIKE ? ESCAPE '\\'");
            args.add("%" + escapeLike(f.text.trim()) + "%");
        }
        if (f.players > 0) {
            sql.append(" AND g.min_players > 0 AND g.min_players <= ? AND g.max_players >= ?");
            args.add(String.valueOf(f.players));
            args.add(String.valueOf(f.players));
        }
        if (f.bestPlayers > 0) {
            sql.append(" AND g.best_players LIKE ?");
            args.add("%," + f.bestPlayers + ",%");
        }
        if (f.recPlayers > 0) {
            sql.append(" AND g.rec_players LIKE ?");
            args.add("%," + f.recPlayers + ",%");
        }
        if (f.timeRange > 0) {
            int low;
            int high;
            switch (f.timeRange) {
                case 1: low = 0; high = 30; break;
                case 2: low = 30; high = 60; break;
                case 3: low = 60; high = 90; break;
                case 4: low = 90; high = 120; break;
                case 5: low = 120; high = 150; break;
                case 6: low = 150; high = 180; break;
                default: low = 180; high = 100000; break;
            }
            sql.append(" AND g.play_time > 0 AND g.play_time BETWEEN ? AND ?");
            args.add(String.valueOf(low));
            args.add(String.valueOf(high));
        }
        if (f.yearMin > 0) {
            sql.append(" AND g.year > 0 AND g.year >= ?");
            args.add(String.valueOf(f.yearMin));
        }
        if (f.yearMax > 0) {
            sql.append(" AND g.year > 0 AND g.year <= ?");
            args.add(String.valueOf(f.yearMax));
        }
        if (f.type == 1) {
            sql.append(" AND g.item_type = 'boardgame'");
        } else if (f.type == 2) {
            sql.append(" AND g.item_type = 'boardgameexpansion'");
        }
        if (f.age > 0) {
            sql.append(" AND g.min_age > 0 AND g.min_age <= ?");
            args.add(String.valueOf(f.age));
        }
        if (f.weightMin > 0f) {
            sql.append(" AND g.weight > 0 AND g.weight >= ?");
            args.add(String.valueOf(f.weightMin));
        }
        if (f.weightMax > 0f) {
            sql.append(" AND g.weight > 0 AND g.weight <= ?");
            args.add(String.valueOf(f.weightMax));
        }
        if (f.bggMin > 0f) {
            sql.append(" AND g.bgg_avg > 0 AND g.bgg_avg >= ?");
            args.add(String.valueOf(f.bggMin));
        }
        if (f.bggMax > 0f) {
            sql.append(" AND g.bgg_avg > 0 AND g.bgg_avg <= ?");
            args.add(String.valueOf(f.bggMax));
        }

        boolean hasPersonal = f.mineMin > 0f || f.mineMax > 0f
                || f.playsMin >= 0 || f.playsMax >= 0
                || f.own > 0 || f.trade > 0 || f.wishlist > 0 || f.preorder > 0;
        if (hasPersonal) {
            sql.append(" AND EXISTS (SELECT 1 FROM collection_games cg2 WHERE cg2.game_id = g._id AND cg2.collection_id IN (");
            appendPlaceholders(sql, f.shelfIds.size());
            for (Long id : f.shelfIds) args.add(String.valueOf(id));
            sql.append(")");
            if (f.mineMin > 0f) {
                sql.append(" AND cg2.user_rating > 0 AND cg2.user_rating >= ?");
                args.add(String.valueOf(f.mineMin));
            }
            if (f.mineMax > 0f) {
                sql.append(" AND cg2.user_rating > 0 AND cg2.user_rating <= ?");
                args.add(String.valueOf(f.mineMax));
            }
            if (f.playsMin >= 0) {
                sql.append(" AND cg2.numplays >= ?");
                args.add(String.valueOf(f.playsMin));
            }
            if (f.playsMax >= 0) {
                sql.append(" AND cg2.numplays <= ?");
                args.add(String.valueOf(f.playsMax));
            }
            appendFlagCondition(sql, "cg2.own", f.own);
            appendFlagCondition(sql, "cg2.fortrade", f.trade);
            appendFlagCondition(sql, "cg2.wishlist", f.wishlist);
            appendFlagCondition(sql, "cg2.preordered", f.preorder);
            sql.append(")");
        }

        appendTagCondition(sql, args, "category", f.categories, f.categoryAnd);
        appendTagCondition(sql, args, "mechanic", f.mechanics, f.mechanicAnd);
        appendTagCondition(sql, args, "family", f.families, f.familyAnd);
        appendTagCondition(sql, args, "designer", f.designer);
        appendTagCondition(sql, args, "publisher", f.publisher);

        sql.append(" GROUP BY g._id");
        boolean rev = f.sortReverse;
        switch (f.sort) {
            case 1:
                sql.append(" ORDER BY SUM(cg.numplays) ").append(rev ? "ASC" : "DESC").append(", g.name COLLATE NOCASE");
                break;
            case 2:
                if (rev) {
                    sql.append(" ORDER BY CASE WHEN MAX(cg.user_rating) > 0 THEN 0 ELSE 1 END ASC, MAX(cg.user_rating) ASC, g.name COLLATE NOCASE");
                } else {
                    sql.append(" ORDER BY CASE WHEN MAX(cg.user_rating) > 0 THEN 0 ELSE 1 END ASC, MAX(cg.user_rating) DESC, g.name COLLATE NOCASE");
                }
                break;
            case 3:
                if (rev) {
                    sql.append(" ORDER BY CASE WHEN g.bgg_avg > 0 THEN 0 ELSE 1 END ASC, g.bgg_avg ASC, g.name COLLATE NOCASE");
                } else {
                    sql.append(" ORDER BY CASE WHEN g.bgg_avg > 0 THEN 0 ELSE 1 END ASC, g.bgg_avg DESC, g.name COLLATE NOCASE");
                }
                break;
            case 4:
                if (rev) {
                    sql.append(" ORDER BY CASE WHEN g.bgg_rank > 0 THEN 0 ELSE 1 END ASC, g.bgg_rank DESC, g.name COLLATE NOCASE");
                } else {
                    sql.append(" ORDER BY CASE WHEN g.bgg_rank > 0 THEN 0 ELSE 1 END ASC, g.bgg_rank ASC, g.name COLLATE NOCASE");
                }
                break;
            case 5:
                if (rev) {
                    sql.append(" ORDER BY CASE WHEN MAX(cg.acquisition_date) = '' THEN 1 ELSE 0 END ASC, MAX(cg.acquisition_date) ASC, g.name COLLATE NOCASE");
                } else {
                    sql.append(" ORDER BY CASE WHEN MAX(cg.acquisition_date) = '' THEN 1 ELSE 0 END ASC, MAX(cg.acquisition_date) DESC, g.name COLLATE NOCASE");
                }
                break;
            case 6:
                if (rev) {
                    sql.append(" ORDER BY CASE WHEN MAX(cg.collid) > 0 THEN 0 ELSE 1 END ASC, MAX(cg.collid) ASC, g.name COLLATE NOCASE");
                } else {
                    sql.append(" ORDER BY CASE WHEN MAX(cg.collid) > 0 THEN 0 ELSE 1 END ASC, MAX(cg.collid) DESC, g.name COLLATE NOCASE");
                }
                break;
            default:
                sql.append(" ORDER BY g.name COLLATE NOCASE ").append(rev ? "DESC" : "ASC");
                break;
        }
        Cursor c = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]));
        try {
            while (c.moveToNext()) {
                GameItem g = new GameItem();
                g.id = c.getLong(0);
                g.bggId = c.getInt(1);
                g.name = c.getString(2);
                g.year = c.getInt(3);
                g.imageUrl = c.getString(4);
                g.thumbUrl = c.getString(5);
                g.minPlayers = c.getInt(6);
                g.maxPlayers = c.getInt(7);
                g.playTime = c.getInt(8);
                g.minAge = c.getInt(9);
                g.bggAvg = c.getFloat(10);
                g.bggRank = c.getInt(11);
                g.weight = c.getFloat(12);
                g.type = c.getString(13);
                g.bestPlayers = c.getString(14);
                g.recPlayers = c.getString(15);
                g.userRating = c.getFloat(16);
                g.numplays = c.getInt(17);
                g.usernames = c.getString(18);
                g.own = c.getInt(19) > 0;
                g.wishlist = c.getInt(20) > 0;
                g.fortrade = c.getInt(21) > 0;
                g.preordered = c.getInt(22) > 0;
                out.add(g);
            }
        } finally {
            c.close();
        }
        return out;
    }

    private static void appendPlaceholders(StringBuilder sql, int count) {
        for (int i = 0; i < count; i++) {
            if (i > 0) sql.append(",");
            sql.append("?");
        }
    }

    private static void appendFlagCondition(StringBuilder sql, String column, int value) {
        if (value == 1) sql.append(" AND ").append(column).append(" = 1");
        else if (value == 2) sql.append(" AND ").append(column).append(" = 0");
    }

    private static void appendTagCondition(StringBuilder sql, ArrayList<String> args, String kind, String value) {
        if (value == null || value.trim().isEmpty()) return;
        sql.append(" AND EXISTS (SELECT 1 FROM game_tags gt WHERE gt.game_id = g._id AND gt.kind = ? AND gt.value = ?)");
        args.add(kind);
        args.add(value);
    }

    private static void appendTagCondition(StringBuilder sql, ArrayList<String> args, String kind,
                                           List<String> values, boolean requireAll) {
        if (values == null || values.isEmpty()) return;
        ArrayList<String> cleaned = new ArrayList<>();
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) cleaned.add(value.trim());
        }
        if (cleaned.isEmpty()) return;
        if (requireAll) {
            for (String value : cleaned) {
                sql.append(" AND EXISTS (SELECT 1 FROM game_tags gt WHERE gt.game_id = g._id AND gt.kind = ? AND gt.value = ?)");
                args.add(kind);
                args.add(value);
            }
        } else {
            sql.append(" AND EXISTS (SELECT 1 FROM game_tags gt WHERE gt.game_id = g._id AND gt.kind = ? AND gt.value IN (");
            appendPlaceholders(sql, cleaned.size());
            sql.append("))");
            args.add(kind);
            args.addAll(cleaned);
        }
    }

    public void savePreset(String name, String data) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) return;
        ContentValues v = new ContentValues();
        v.put("name", n);
        v.put("data", data == null ? "" : data);
        getWritableDatabase().insertWithOnConflict("filter_presets", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public ArrayList<FilterPreset> getPresets() {
        ArrayList<FilterPreset> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id, name, data FROM filter_presets ORDER BY name COLLATE NOCASE", null);
        try {
            while (c.moveToNext()) {
                FilterPreset p = new FilterPreset();
                p.id = c.getLong(0);
                p.name = c.getString(1);
                p.data = c.getString(2);
                out.add(p);
            }
        } finally {
            c.close();
        }
        return out;
    }

    public void deletePreset(long id) {
        getWritableDatabase().delete("filter_presets", "_id=?", new String[]{String.valueOf(id)});
    }

    public void saveViewPreset(String name, String data) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) return;
        ContentValues v = new ContentValues();
        v.put("name", n);
        v.put("data", data == null ? "" : data);
        getWritableDatabase().insertWithOnConflict("view_presets", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public ArrayList<FilterPreset> getViewPresets() {
        ArrayList<FilterPreset> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id, name, data FROM view_presets ORDER BY name COLLATE NOCASE", null);
        try {
            while (c.moveToNext()) {
                FilterPreset p = new FilterPreset();
                p.id = c.getLong(0);
                p.name = c.getString(1);
                p.data = c.getString(2);
                out.add(p);
            }
        } finally {
            c.close();
        }
        return out;
    }

    public void deleteViewPreset(long id) {
        getWritableDatabase().delete("view_presets", "_id=?", new String[]{String.valueOf(id)});
    }

    public GameTags getGameTags(long gameId) {
        GameTags tags = new GameTags();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT kind, value FROM game_tags WHERE game_id=? ORDER BY kind, value COLLATE NOCASE",
                new String[]{String.valueOf(gameId)});
        try {
            while (c.moveToNext()) {
                String kind = c.getString(0);
                String value = c.getString(1);
                if (value == null) continue;
                if ("category".equals(kind)) tags.categories.add(value);
                else if ("mechanic".equals(kind)) tags.mechanics.add(value);
                else if ("family".equals(kind)) tags.families.add(value);
                else if ("designer".equals(kind)) tags.designers.add(value);
                else if ("publisher".equals(kind)) tags.publishers.add(value);
            }
        } finally {
            c.close();
        }
        return tags;
    }

    public Map<Integer, SyncEntry> getCachedGameMetadata() {
        Map<Integer, SyncEntry> out = new HashMap<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT bgg_id, item_type, weight, best_players, rec_players, min_age, details_synced, tags_synced FROM games", null);
        try {
            while (c.moveToNext()) {
                SyncEntry e = new SyncEntry();
                e.bggId = c.getInt(0);
                e.type = c.getString(1);
                e.weight = c.getFloat(2);
                e.bestPlayers = c.getString(3);
                e.recPlayers = c.getString(4);
                e.minAge = c.getInt(5);
                e.detailsSynced = c.getInt(6) > 0;
                e.tagsSynced = c.getInt(7) > 0;
                out.put(e.bggId, e);
            }
        } finally {
            c.close();
        }
        if (!out.isEmpty()) {
            Cursor t = db.rawQuery(
                    "SELECT g.bgg_id, t.kind, t.value FROM game_tags t JOIN games g ON g._id = t.game_id", null);
            try {
                while (t.moveToNext()) {
                    SyncEntry e = out.get(t.getInt(0));
                    if (e == null) continue;
                    String kind = t.getString(1);
                    String value = t.getString(2);
                    if (value == null) continue;
                    if ("category".equals(kind)) e.categories.add(value);
                    else if ("mechanic".equals(kind)) e.mechanics.add(value);
                    else if ("family".equals(kind)) e.families.add(value);
                    else if ("designer".equals(kind)) e.designers.add(value);
                    else if ("publisher".equals(kind)) e.publishers.add(value);
                }
            } finally {
                t.close();
            }
        }
        return out;
    }

    public ArrayList<String> getDistinctTags(String kind, List<Long> shelfIds) {
        ArrayList<String> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c;
        if (shelfIds == null || shelfIds.isEmpty()) {
            c = db.rawQuery("SELECT DISTINCT value FROM game_tags WHERE kind=? ORDER BY value COLLATE NOCASE", new String[]{kind});
        } else {
            StringBuilder sql = new StringBuilder();
            sql.append("SELECT DISTINCT t.value FROM game_tags t JOIN collection_games cg ON cg.game_id = t.game_id WHERE t.kind=? AND cg.collection_id IN (");
            appendPlaceholders(sql, shelfIds.size());
            sql.append(") ORDER BY t.value COLLATE NOCASE");
            String[] args = new String[shelfIds.size() + 1];
            args[0] = kind;
            for (int i = 0; i < shelfIds.size(); i++) args[i + 1] = String.valueOf(shelfIds.get(i));
            c = db.rawQuery(sql.toString(), args);
        }
        try {
            while (c.moveToNext()) {
                String v = c.getString(0);
                if (v != null && !v.isEmpty()) out.add(v);
            }
        } finally {
            c.close();
        }
        return out;
    }

    public GameItem getGame(long id) {
        GameItem g = null;
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id, bgg_id, name, year, image_url, thumb_url, min_players, max_players, play_time, min_age, bgg_avg, bgg_rank, weight, item_type, best_players, rec_players FROM games WHERE _id=?",
                new String[]{String.valueOf(id)});
        try {
            if (c.moveToFirst()) {
                g = new GameItem();
                g.id = c.getLong(0);
                g.bggId = c.getInt(1);
                g.name = c.getString(2);
                g.year = c.getInt(3);
                g.imageUrl = c.getString(4);
                g.thumbUrl = c.getString(5);
                g.minPlayers = c.getInt(6);
                g.maxPlayers = c.getInt(7);
                g.playTime = c.getInt(8);
                g.minAge = c.getInt(9);
                g.bggAvg = c.getFloat(10);
                g.bggRank = c.getInt(11);
                g.weight = c.getFloat(12);
                g.type = c.getString(13);
                g.bestPlayers = c.getString(14);
                g.recPlayers = c.getString(15);
            }
        } finally {
            c.close();
        }
        return g;
    }

    public ArrayList<GameShelfStatus> getGameShelves(long gameId) {
        ArrayList<GameShelfStatus> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT c._id, c.username, cg.own, cg.wishlist, cg.fortrade, cg.preordered, cg.user_rating, cg.numplays, cg.acquisition_date " +
                        "FROM collection_games cg JOIN collections c ON c._id = cg.collection_id WHERE cg.game_id=? ORDER BY c.username COLLATE NOCASE",
                new String[]{String.valueOf(gameId)});
        try {
            while (c.moveToNext()) {
                GameShelfStatus s = new GameShelfStatus();
                s.shelfId = c.getLong(0);
                s.username = c.getString(1);
                s.own = c.getInt(2) > 0;
                s.wishlist = c.getInt(3) > 0;
                s.fortrade = c.getInt(4) > 0;
                s.preordered = c.getInt(5) > 0;
                s.userRating = c.getFloat(6);
                s.numplays = c.getInt(7);
                String acq = c.getString(8);
                s.acquisitionDate = acq == null ? "" : acq;
                out.add(s);
            }
        } finally {
            c.close();
        }
        return out;
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
