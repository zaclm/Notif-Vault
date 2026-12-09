package com.zac.notifvault;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** Small wrapper around SharedPreferences. */
public final class Prefs {
    private static final String FILE = "prefs";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static boolean recordAll(Context c) { return sp(c).getBoolean("all", false); }
    public static void setRecordAll(Context c, boolean v) { sp(c).edit().putBoolean("all", v).apply(); }

    public static Set<String> apps(Context c) {
        return new HashSet<String>(sp(c).getStringSet("apps", new HashSet<String>()));
    }
    public static void setApps(Context c, Set<String> s) {
        sp(c).edit().putStringSet("apps", new HashSet<String>(s)).apply();
    }

    public static boolean shouldRecord(Context c, String pkg) {
        if (pkg == null || pkg.equals(c.getPackageName())) return false;
        if (recordAll(c)) return true;
        return sp(c).getStringSet("apps", new HashSet<String>()).contains(pkg);
    }

    public static boolean ignoreOngoing(Context c) { return sp(c).getBoolean("ongoing", true); }
    public static void setIgnoreOngoing(Context c, boolean v) { sp(c).edit().putBoolean("ongoing", v).apply(); }

    public static boolean saveImages(Context c) { return sp(c).getBoolean("images", true); }
    public static void setSaveImages(Context c, boolean v) { sp(c).edit().putBoolean("images", v).apply(); }

    /** 0 = keep forever. */
    public static int keepDays(Context c) { return sp(c).getInt("keepDays", 0); }
    public static void setKeepDays(Context c, int d) { sp(c).edit().putInt("keepDays", d).apply(); }

    public static long lastClean(Context c) { return sp(c).getLong("lastClean", 0); }
    public static void setLastClean(Context c, long t) { sp(c).edit().putLong("lastClean", t).apply(); }
}
