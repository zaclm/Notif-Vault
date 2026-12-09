package com.zac.notifvault;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.util.JsonReader;
import android.util.JsonToken;
import android.util.JsonWriter;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilterInputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** CSV export, ZIP backup and restore. */
public final class Backup {
    private static final String[] COLS = {"pkg", "app", "title", "text", "conv", "sender", "nkey", "hash", "pic", "icon"};
    private static final String[] LONGS = {"ts", "deleted", "removed_at"};

    private Backup() {}

    public static int exportCsv(Context c, Uri uri) throws IOException {
        OutputStream os = c.getContentResolver().openOutputStream(uri);
        if (os == null) throw new IOException("no stream");
        BufferedWriter w = new BufferedWriter(new OutputStreamWriter(os, "UTF-8"));
        int n = 0;
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        Cursor cur = Db.get(c).query(null, null, Integer.MAX_VALUE);
        try {
            w.write('﻿'); // lets Excel read Arabic/French characters correctly
            w.write("time,app,package,conversation,sender,title,text,deleted_by_sender,removed_from_phone,has_image\r\n");
            while (cur.moveToNext()) {
                long removed = cur.getLong(cur.getColumnIndex("removed_at"));
                String[] row = {
                        iso.format(new Date(cur.getLong(cur.getColumnIndex("ts")))),
                        s(cur, "app"), s(cur, "pkg"), s(cur, "conv"), s(cur, "sender"), s(cur, "title"), s(cur, "text"),
                        cur.getInt(cur.getColumnIndex("deleted")) == 1 ? "yes" : "",
                        removed > 0 ? iso.format(new Date(removed)) : "",
                        cur.isNull(cur.getColumnIndex("pic")) ? "" : "yes"};
                for (int i = 0; i < row.length; i++) {
                    if (i > 0) w.write(',');
                    w.write(csv(row[i]));
                }
                w.write("\r\n");
                n++;
            }
        } finally {
            cur.close();
            w.close();
        }
        return n;
    }

    public static int exportZip(Context c, Uri uri) throws IOException {
        OutputStream os = c.getContentResolver().openOutputStream(uri);
        if (os == null) throw new IOException("no stream");
        ZipOutputStream zip = new ZipOutputStream(os);
        int n = 0;
        try {
            zip.putNextEntry(new ZipEntry("notifications.json"));
            JsonWriter jw = new JsonWriter(new OutputStreamWriter(new FilterOutputStream(zip) {
                @Override public void close() throws IOException { flush(); } // keep the zip open
                @Override public void write(byte[] b, int off, int len) throws IOException { out.write(b, off, len); }
            }, "UTF-8"));
            Cursor cur = Db.get(c).query(null, null, Integer.MAX_VALUE);
            try {
                jw.beginObject();
                jw.name("app").value("Notif Vault");
                jw.name("version").value(1);
                jw.name("items").beginArray();
                while (cur.moveToNext()) {
                    jw.beginObject();
                    for (String k : COLS) {
                        String v = s(cur, k);
                        if (v != null) jw.name(k).value(v);
                    }
                    for (String k : LONGS) jw.name(k).value(cur.getLong(cur.getColumnIndex(k)));
                    jw.endObject();
                    n++;
                }
                jw.endArray();
                jw.endObject();
            } finally {
                cur.close();
                jw.close();
            }
            zip.closeEntry();

            File[] files = Images.dir(c).listFiles();
            if (files != null) {
                byte[] buf = new byte[16384];
                for (File f : files) {
                    zip.putNextEntry(new ZipEntry("img/" + f.getName()));
                    InputStream in = new FileInputStream(f);
                    try {
                        int r;
                        while ((r = in.read(buf)) > 0) zip.write(buf, 0, r);
                    } finally { in.close(); }
                    zip.closeEntry();
                }
            }
        } finally {
            zip.close();
        }
        return n;
    }

    public static int importZip(Context c, Uri uri) throws IOException {
        InputStream is = c.getContentResolver().openInputStream(uri);
        if (is == null) throw new IOException("no stream");
        ZipInputStream zip = new ZipInputStream(is);
        List<ContentValues> rows = new ArrayList<ContentValues>();
        File imgDir = Images.dir(c);
        String imgCanon = imgDir.getCanonicalPath() + File.separator;
        byte[] buf = new byte[16384];
        try {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                String name = e.getName();
                if (e.isDirectory()) continue;
                if (name.equals("notifications.json")) {
                    readJson(new FilterInputStream(zip) {
                        @Override public void close() {} // keep the zip open
                    }, rows);
                } else if (name.startsWith("img/")) {
                    File out = new File(imgDir, name.substring(4));
                    if (!out.getCanonicalPath().startsWith(imgCanon)) continue; // ignore path tricks
                    FileOutputStream fo = new FileOutputStream(out);
                    try {
                        int r;
                        while ((r = zip.read(buf)) > 0) fo.write(buf, 0, r);
                    } finally { fo.close(); }
                }
            }
        } finally {
            zip.close();
        }
        Db db = Db.get(c);
        int n = 0;
        for (ContentValues v : rows) {
            String h = v.getAsString("hash");
            if (h == null) {
                h = NotifListener.sha1(v.getAsString("pkg") + "|" + v.getAsString("title") + "|"
                        + v.getAsString("text") + "|" + v.getAsLong("ts"));
                v.put("hash", h);
            }
            if (db.hashExists(h)) continue;
            db.insert(v);
            n++;
        }
        return n;
    }

    private static void readJson(InputStream in, List<ContentValues> rows) throws IOException {
        JsonReader r = new JsonReader(new InputStreamReader(in, "UTF-8"));
        r.beginObject();
        while (r.hasNext()) {
            String name = r.nextName();
            if (!name.equals("items")) { r.skipValue(); continue; }
            r.beginArray();
            while (r.hasNext()) {
                ContentValues v = new ContentValues();
                r.beginObject();
                while (r.hasNext()) {
                    String k = r.nextName();
                    if (r.peek() == JsonToken.NULL) { r.nextNull(); continue; }
                    if (contains(LONGS, k)) v.put(k, r.nextLong());
                    else if (contains(COLS, k)) v.put(k, r.nextString());
                    else r.skipValue();
                }
                r.endObject();
                if (v.containsKey("ts")) rows.add(v);
            }
            r.endArray();
        }
        r.endObject();
    }

    private static boolean contains(String[] a, String k) {
        for (String s : a) if (s.equals(k)) return true;
        return false;
    }

    private static String s(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        return i < 0 || c.isNull(i) ? null : c.getString(i);
    }

    private static String csv(String v) {
        if (v == null) return "";
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }
}
