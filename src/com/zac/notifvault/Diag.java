package com.zac.notifvault;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Tiny rolling log (last 40 lines) of where profile pictures were found, for troubleshooting. */
public final class Diag {
    private static final int MAX = 40;

    private Diag() {}

    public static synchronized void log(Context c, String line) {
        try {
            SharedPreferences sp = c.getApplicationContext().getSharedPreferences("diag", Context.MODE_PRIVATE);
            String time = new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date());
            String all = time + "  " + line + "\n" + sp.getString("log", "");
            String[] lines = all.split("\n");
            if (lines.length > MAX) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < MAX; i++) sb.append(lines[i]).append('\n');
                all = sb.toString();
            }
            sp.edit().putString("log", all).apply();
        } catch (Throwable ignored) {}
    }

    public static String read(Context c) {
        return c.getApplicationContext().getSharedPreferences("diag", Context.MODE_PRIVATE).getString("log", "");
    }
}
