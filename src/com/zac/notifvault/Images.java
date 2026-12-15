package com.zac.notifvault;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Saving notification images to disk and loading thumbnails. */
public final class Images {
    private static final int MAX_SIDE = 1600;
    private static final ExecutorService LOADER = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    private Images() {}

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "img");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** Saves a bitmap; returns the file name or null. */
    public static String save(Context c, Bitmap b, String name, boolean png) {
        if (b == null || b.isRecycled()) return null;
        try {
            Bitmap s = scale(b, MAX_SIDE);
            File f = new File(dir(c), name);
            FileOutputStream out = new FileOutputStream(f);
            try {
                s.compress(png ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG, 85, out);
            } finally { out.close(); }
            return name;
        } catch (Throwable t) {
            return null;
        }
    }

    public static String saveIcon(Context c, Icon icon, String name) {
        return saveIcon(c, icon, name, true);
    }

    public static String saveIcon(Context c, Icon icon, String name, boolean small) {
        if (icon == null) return null;
        try {
            Drawable d = icon.loadDrawable(c);
            return save(c, toBitmap(d, small ? 192 : MAX_SIDE), name, small);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Saves a profile picture under a name made from its own pixels, so two different pictures can
     * never share (and overwrite) one file, and the same picture is stored only once.
     * Returns the file name or null.
     */
    public static String saveAvatar(Context c, Bitmap b) {
        if (b == null || b.isRecycled()) return null;
        try {
            Bitmap s = scale(b, 192);
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            s.compress(Bitmap.CompressFormat.PNG, 100, bytes);
            byte[] data = bytes.toByteArray();
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
            byte[] d = md.digest(data);
            StringBuilder sb = new StringBuilder("a_");
            for (int i = 0; i < 12; i++) sb.append(String.format("%02x", d[i]));
            String name = sb.append(".png").toString();
            File f = new File(dir(c), name);
            if (!f.exists()) {
                File tmp = new File(dir(c), name + ".tmp");
                FileOutputStream out = new FileOutputStream(tmp);
                try { out.write(data); } finally { out.close(); }
                if (!tmp.renameTo(f)) { tmp.delete(); return null; }
            } else {
                f.setLastModified(System.currentTimeMillis()); // keep it safe from the orphan cleaner
            }
            return name;
        } catch (Throwable t) {
            return null;
        }
    }

    public static String saveAvatar(Context c, Icon icon) {
        if (icon == null) return null;
        try {
            return saveAvatar(c, toBitmap(icon.loadDrawable(c), 192));
        } catch (Throwable t) {
            return null;
        }
    }

    /** Tries to copy an image the notifying app shared by content URI (often not permitted). */
    public static String saveUri(Context c, Uri uri, String name) {
        if (uri == null) return null;
        InputStream in = null;
        try {
            in = c.getContentResolver().openInputStream(uri);
            if (in == null) return null;
            Bitmap b = BitmapFactory.decodeStream(in);
            return save(c, b, name, false);
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
        }
    }

    public static Bitmap toBitmap(Drawable d, int max) {
        if (d == null) return null;
        if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null) {
            return ((BitmapDrawable) d).getBitmap();
        }
        int w = d.getIntrinsicWidth() > 0 ? d.getIntrinsicWidth() : max;
        int h = d.getIntrinsicHeight() > 0 ? d.getIntrinsicHeight() : max;
        float k = Math.min(1f, (float) max / Math.max(w, h));
        w = Math.max(1, (int) (w * k));
        h = Math.max(1, (int) (h * k));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        d.setBounds(0, 0, w, h);
        d.draw(cv);
        return b;
    }

    private static Bitmap scale(Bitmap b, int max) {
        int w = b.getWidth(), h = b.getHeight();
        if (w <= max && h <= max) return b;
        float k = (float) max / Math.max(w, h);
        return Bitmap.createScaledBitmap(b, Math.max(1, (int) (w * k)), Math.max(1, (int) (h * k)), true);
    }

    /** Loads a saved image into a view off the main thread. */
    public static void load(final ImageView v, final String name, final int reqPx) {
        final String key = name + "@" + reqPx;
        v.setTag(key);
        Bitmap cached = CACHE.get(key);
        if (cached != null) { v.setImageBitmap(cached); return; }
        v.setImageDrawable(null);
        final File f = new File(dir(v.getContext()), name);
        LOADER.execute(new Runnable() {
            @Override public void run() {
                final Bitmap b = decodeSampled(f, reqPx);
                if (b == null) return;
                CACHE.put(key, b);
                MAIN.post(new Runnable() {
                    @Override public void run() {
                        if (key.equals(v.getTag())) v.setImageBitmap(b);
                    }
                });
            }
        });
    }

    public static Bitmap decodeSampled(File f, int reqPx) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (o.outWidth <= 0) return null;
            int sample = 1;
            while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= reqPx) sample *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        } catch (Throwable t) {
            return null;
        }
    }
}
