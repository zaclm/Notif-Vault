package com.zac.notifvault;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Auto-delete of old entries + removal of unused image files. */
public final class Cleanup {
    private Cleanup() {}

    public static void run(Context c) {
        try {
            Prefs.setLastClean(c, System.currentTimeMillis());
            int days = Prefs.keepDays(c);
            Db db = Db.get(c);
            if (days > 0) db.deleteOlderThan(c, System.currentTimeMillis() - days * 86400000L);
            db.cleanOrphanImages(c);
        } catch (Throwable ignored) {}
    }

    public static void runAsync(final Context c) {
        new Thread(new Runnable() {
            @Override public void run() { Cleanup.run(c.getApplicationContext()); }
        }).start();
    }
}
