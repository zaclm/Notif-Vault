package com.zac.notifvault;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** SQLite storage for saved notifications. */
public final class Db extends SQLiteOpenHelper {
    public static final String T = "n";

    private static Db instance;

    public static synchronized Db get(Context c) {
        if (instance == null) instance = new Db(c.getApplicationContext());
        return instance;
    }

    private Db(Context c) { super(c, "notifs.db", null, 2); }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + T + " ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "pkg TEXT, app TEXT, title TEXT, text TEXT, conv TEXT, sender TEXT,"
                + "ts INTEGER, nkey TEXT, hash TEXT, pic TEXT, icon TEXT,"
                + "deleted INTEGER DEFAULT 0, removed_at INTEGER DEFAULT 0)");
        db.execSQL("CREATE INDEX i_ts ON " + T + "(ts)");
        db.execSQL("CREATE INDEX i_hash ON " + T + "(hash)");
        db.execSQL("CREATE INDEX i_pkg ON " + T + "(pkg)");
        db.execSQL("CREATE INDEX i_key ON " + T + "(nkey)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int o, int n) {
        if (o < 2) {
            // Before v1.3 every chat saved its photo under one file name per conversation, so each new
            // message overwrote the photo shown on older ones. Where one file ended up on rows from
            // different people, it can't be trusted: show the app icon on those rows instead.
            db.execSQL("UPDATE " + T + " SET icon=NULL WHERE icon IN (SELECT icon FROM " + T
                    + " WHERE icon IS NOT NULL GROUP BY icon"
                    + " HAVING COUNT(DISTINCT COALESCE(NULLIF(sender,''), title)) > 1)");
        }
    }

    public long insert(ContentValues v) {
        return getWritableDatabase().insert(T, null, v);
    }

    public boolean hashExists(String hash) {
        Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM " + T + " WHERE hash=? LIMIT 1", new String[]{hash});
        try { return c.moveToFirst(); } finally { c.close(); }
    }

    public boolean hashExistsSince(String hash, long since) {
        Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM " + T + " WHERE hash=? AND ts>=? LIMIT 1",
                new String[]{hash, String.valueOf(since)});
        try { return c.moveToFirst(); } finally { c.close(); }
    }

    /** Hash of the newest saved row for a notification key, or null. */
    public String lastHashForKey(String key) {
        Cursor c = getReadableDatabase().rawQuery("SELECT hash FROM " + T + " WHERE nkey=? ORDER BY _id DESC LIMIT 1",
                new String[]{key});
        try { return c.moveToFirst() ? c.getString(0) : null; } finally { c.close(); }
    }

    public void markDeleted(String hash) {
        ContentValues v = new ContentValues();
        v.put("deleted", 1);
        getWritableDatabase().update(T, v, "hash=?", new String[]{hash});
    }

    public void markRemoved(String key, long when) {
        ContentValues v = new ContentValues();
        v.put("removed_at", when);
        getWritableDatabase().update(T, v, "nkey=? AND removed_at=0", new String[]{key});
    }

    public Cursor query(String where, String[] args, int limit) {
        return getReadableDatabase().query(T, null, where, args, null, null, "ts DESC, _id DESC", String.valueOf(limit));
    }

    public Cursor byId(long id) {
        return getReadableDatabase().query(T, null, "_id=?", new String[]{String.valueOf(id)}, null, null, null);
    }

    public int count() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM " + T, null);
        try { return c.moveToFirst() ? c.getInt(0) : 0; } finally { c.close(); }
    }

    /** Distinct apps that have saved rows: [pkg, app]. */
    public List<String[]> savedApps() {
        List<String[]> out = new ArrayList<String[]>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT pkg, MAX(app), COUNT(*) FROM " + T + " GROUP BY pkg ORDER BY MAX(app) COLLATE NOCASE", null);
        try {
            while (c.moveToNext()) out.add(new String[]{c.getString(0), c.getString(1), String.valueOf(c.getInt(2))});
        } finally { c.close(); }
        return out;
    }

    public void deleteOne(Context ctx, long id) {
        Cursor c = byId(id);
        try {
            if (c.moveToFirst()) deleteFile(ctx, c.getString(c.getColumnIndex("pic")));
        } finally { c.close(); }
        getWritableDatabase().delete(T, "_id=?", new String[]{String.valueOf(id)});
    }

    public int deleteOlderThan(Context ctx, long ts) {
        Cursor c = getReadableDatabase().rawQuery("SELECT pic FROM " + T + " WHERE ts<? AND pic IS NOT NULL",
                new String[]{String.valueOf(ts)});
        try { while (c.moveToNext()) deleteFile(ctx, c.getString(0)); } finally { c.close(); }
        return getWritableDatabase().delete(T, "ts<?", new String[]{String.valueOf(ts)});
    }

    public void deleteAll(Context ctx) {
        getWritableDatabase().delete(T, null, null);
        File dir = Images.dir(ctx);
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) f.delete();
    }

    /** Removes icon files no row points to any more. */
    public void cleanOrphanImages(Context ctx) {
        java.util.HashSet<String> used = new java.util.HashSet<String>();
        Cursor c = getReadableDatabase().rawQuery("SELECT pic, icon FROM " + T, null);
        try {
            while (c.moveToNext()) {
                if (c.getString(0) != null) used.add(c.getString(0));
                if (c.getString(1) != null) used.add(c.getString(1));
            }
        } finally { c.close(); }
        File[] files = Images.dir(ctx).listFiles();
        if (files == null) return;
        long cutoff = System.currentTimeMillis() - 10 * 60 * 1000L; // don't touch brand-new files
        for (File f : files) {
            if (!used.contains(f.getName()) && f.lastModified() < cutoff) f.delete();
        }
    }

    private static void deleteFile(Context ctx, String name) {
        if (name == null) return;
        new File(Images.dir(ctx), name).delete();
    }
}
