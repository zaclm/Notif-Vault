package com.zac.notifvault;

import android.app.Notification;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Parcelable;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Receives every notification posted on the phone and saves the ones from selected apps. */
public class NotifListener extends NotificationListenerService {
    public static final String ACTION_NEW = "com.zac.notifvault.NEW";

    private static final long DUP_WINDOW = 30 * 60 * 1000L;

    /** True while Android has us bound and is delivering notifications. */
    public static volatile boolean connected = false;

    private HandlerThread thread;
    private Handler worker;
    private final Map<String, String> appNames = new HashMap<String, String>();
    /** notification key -> (message hash -> message time) from the last update, for deleted-message detection. */
    private final Map<String, Map<String, Long>> lastMessages = new HashMap<String, Map<String, Long>>();

    @Override
    public void onCreate() {
        super.onCreate();
        thread = new HandlerThread("notif-vault");
        thread.start();
        worker = new Handler(thread.getLooper());
    }

    @Override
    public void onDestroy() {
        connected = false;
        if (thread != null) thread.quitSafely();
        super.onDestroy();
    }

    @Override
    public void onListenerConnected() {
        connected = true;
        // Capture anything already sitting in the shade.
        try {
            final StatusBarNotification[] active = getActiveNotifications();
            if (active != null) {
                worker.post(new Runnable() {
                    @Override public void run() {
                        for (StatusBarNotification s : active) safeHandle(s);
                        broadcast();
                    }
                });
            }
        } catch (Throwable ignored) {}
    }

    /** Android 7+: the system dropped us; ask to be bound again. */
    public void onListenerDisconnected() {
        connected = false;
        rebind(this);
    }

    @Override
    public void onNotificationPosted(final StatusBarNotification sbn) {
        if (sbn == null) return;
        worker.post(new Runnable() {
            @Override public void run() {
                if (safeHandle(sbn)) broadcast();
                maybeClean();
            }
        });
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        removed(sbn);
    }

    /** Android 8+ variant (with reason). */
    public void onNotificationRemoved(StatusBarNotification sbn, RankingMap rankingMap, int reason) {
        removed(sbn);
    }

    private void removed(final StatusBarNotification sbn) {
        if (sbn == null) return;
        worker.post(new Runnable() {
            @Override public void run() {
                try {
                    lastMessages.remove(sbn.getKey());
                    Db.get(NotifListener.this).markRemoved(sbn.getKey(), System.currentTimeMillis());
                } catch (Throwable ignored) {}
            }
        });
    }

    private boolean safeHandle(StatusBarNotification sbn) {
        try {
            return handle(sbn);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Returns true if something new was saved. */
    private boolean handle(StatusBarNotification sbn) {
        Context ctx = this;
        String pkg = sbn.getPackageName();
        if (!Prefs.shouldRecord(ctx, pkg)) return false;

        Notification n = sbn.getNotification();
        if (n == null) return false;
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return false;
        if (Prefs.ignoreOngoing(ctx) && (n.flags & Notification.FLAG_ONGOING_EVENT) != 0) return false;

        Bundle ex = n.extras;
        if (ex == null) return false;

        String app = appName(pkg);
        String key = sbn.getKey();
        boolean images = Prefs.saveImages(ctx);
        String title = str(ex.getCharSequence(Notification.EXTRA_TITLE));
        if (TextUtils.isEmpty(title)) title = str(ex.getCharSequence(Notification.EXTRA_TITLE_BIG));

        Parcelable[] msgs = null;
        try { msgs = ex.getParcelableArray("android.messages"); } catch (Throwable ignored) {}

        if (msgs != null && msgs.length > 0) {
            return handleMessages(sbn, n, ex, msgs, pkg, app, key, title, images);
        }

        // Regular notification
        String text = str(ex.getCharSequence(Notification.EXTRA_BIG_TEXT));
        if (TextUtils.isEmpty(text)) {
            CharSequence[] lines = null;
            try { lines = ex.getCharSequenceArray(Notification.EXTRA_TEXT_LINES); } catch (Throwable ignored) {}
            if (lines != null && lines.length > 0) {
                List<String> l = new ArrayList<String>();
                for (CharSequence cs : lines) if (cs != null) l.add(cs.toString());
                text = TextUtils.join("\n", l);
            }
        }
        if (TextUtils.isEmpty(text)) text = str(ex.getCharSequence(Notification.EXTRA_TEXT));
        String sub = str(ex.getCharSequence(Notification.EXTRA_SUB_TEXT));

        if (TextUtils.isEmpty(title) && TextUtils.isEmpty(text)) return false;

        String hash = sha1(pkg + "|" + title + "|" + text);
        Db db = Db.get(ctx);
        if (hash.equals(db.lastHashForKey(key))) return false;               // same notification re-posted
        if (db.hashExistsSince(hash, System.currentTimeMillis() - DUP_WINDOW)) return false;

        ContentValues v = base(pkg, app, title, text, sbn.getPostTime(), key, hash);
        v.put("conv", sub);

        if (images) {
            String picName = "p_" + hash + ".jpg";
            String saved = null;
            try {
                Object o = ex.get(Notification.EXTRA_PICTURE);
                if (o instanceof Bitmap) saved = Images.save(ctx, (Bitmap) o, picName, false);
                else if (o instanceof Icon) saved = Images.saveIcon(ctx, (Icon) o, picName, false);
                if (saved == null) {
                    Object pi = ex.get("android.pictureIcon"); // Android 12+
                    if (pi instanceof Icon) saved = Images.saveIcon(ctx, (Icon) pi, picName, false);
                }
            } catch (Throwable ignored) {}
            if (saved != null) v.put("pic", saved);
            v.put("icon", avatar(pkg, n, ex, null, "i_" + sha1(pkg + "|" + title) + ".png"));
        }
        db.insert(v);
        return true;
    }

    private boolean handleMessages(StatusBarNotification sbn, Notification n, Bundle ex, Parcelable[] msgs,
                                   String pkg, String app, String key, String title, boolean images) {
        Context ctx = this;
        Db db = Db.get(ctx);
        String conv = str(ex.getCharSequence("android.conversationTitle"));
        if (TextUtils.isEmpty(conv)) conv = title;

        String convIcon = null;
        boolean convIconTried = false;

        Map<String, Long> now = new HashMap<String, Long>();
        long oldest = Long.MAX_VALUE;
        boolean saved = false;

        for (Parcelable p : msgs) {
            if (!(p instanceof Bundle)) continue;
            Bundle b = (Bundle) p;
            String text = str(b.getCharSequence("text"));
            long time = b.getLong("time", 0);
            String sender = str(b.getCharSequence("sender"));
            if (TextUtils.isEmpty(sender)) sender = personName(b.get("sender_person"));
            Uri dataUri = null;
            String type = b.getString("type");
            try { dataUri = (Uri) b.getParcelable("uri"); } catch (Throwable ignored) {}
            if (TextUtils.isEmpty(text) && dataUri == null) continue;

            String hash = sha1(pkg + "|" + conv + "|" + sender + "|" + text + "|" + time);
            now.put(hash, time);
            if (time > 0 && time < oldest) oldest = time;
            if (db.hashExists(hash)) continue;

            String rowTitle = !TextUtils.isEmpty(sender) ? sender : conv;
            ContentValues v = base(pkg, app, rowTitle, text, time > 0 ? time : sbn.getPostTime(), key, hash);
            v.put("conv", conv);
            v.put("sender", sender);
            if (images) {
                // The sender's own photo first, so group chats show who wrote each message.
                String icon = savePersonIcon(pkg, b.get("sender_person"),
                        "i_" + sha1(pkg + "|" + conv + "|" + sender) + ".png");
                if (icon == null) {
                    if (!convIconTried) {
                        convIcon = avatar(pkg, n, ex, null, "i_" + sha1(pkg + "|" + conv) + ".png");
                        convIconTried = true;
                    }
                    icon = convIcon;
                }
                v.put("icon", icon);
                if (dataUri != null && type != null && type.startsWith("image/")) {
                    v.put("pic", Images.saveUri(ctx, dataUri, "p_" + hash + ".jpg"));
                }
            }
            db.insert(v);
            saved = true;
        }

        // A message that was in the previous update but vanished from the middle of the list
        // (not just scrolled off the top) was most likely deleted by the sender.
        Map<String, Long> prev = lastMessages.get(key);
        if (prev != null && !now.isEmpty()) {
            for (Map.Entry<String, Long> e : prev.entrySet()) {
                if (!now.containsKey(e.getKey()) && e.getValue() >= oldest) {
                    db.markDeleted(e.getKey());
                    saved = true;
                }
            }
        }
        lastMessages.put(key, now);
        return saved;
    }

    private ContentValues base(String pkg, String app, String title, String text, long ts, String key, String hash) {
        ContentValues v = new ContentValues();
        v.put("pkg", pkg);
        v.put("app", app);
        v.put("title", title);
        v.put("text", text);
        v.put("ts", ts);
        v.put("nkey", key);
        v.put("hash", hash);
        return v;
    }

    /**
     * Finds the best picture of the person/chat behind a notification. Apps put it in different
     * places: the large icon, its "big" variant, or the Person objects attached to the
     * notification (Instagram, Messenger and others often leave the large icon empty).
     */
    private String avatar(String pkg, Notification n, Bundle ex, Object person, String name) {
        StringBuilder log = new StringBuilder();
        String saved = null;
        try {
            Icon ic = n.getLargeIcon();
            log.append("large=").append(desc(ic));
            if (ic != null) saved = Images.saveIcon(this, ic, name);
        } catch (Throwable t) { log.append("large=err"); }
        if (saved == null) saved = fromExtra(ex, Notification.EXTRA_LARGE_ICON, name, log, "extra");
        if (saved == null) saved = fromExtra(ex, "android.largeIcon.big", name, log, "big");
        if (saved == null) {
            // Android 9+: people attached to the notification (EXTRA_PEOPLE_LIST)
            try {
                java.util.ArrayList<?> people = ex.getParcelableArrayList("android.people.list");
                log.append(" people=").append(people == null ? 0 : people.size());
                if (people != null) for (Object p : people) {
                    saved = savePersonIcon(pkg, p, name);
                    if (saved != null) break;
                }
            } catch (Throwable ignored) {}
        }
        if (saved == null) {
            // Last resort for chats: the photo of whoever wrote the newest message
            try {
                Parcelable[] msgs = ex.getParcelableArray("android.messages");
                if (msgs != null) for (int i = msgs.length - 1; i >= 0 && saved == null; i--) {
                    if (msgs[i] instanceof Bundle) saved = savePersonIcon(pkg, ((Bundle) msgs[i]).get("sender_person"), name);
                }
            } catch (Throwable ignored) {}
        }
        Diag.log(this, appName(pkg) + ": " + log + " -> " + (saved != null ? "saved" : "none"));
        return saved;
    }

    private String fromExtra(Bundle ex, String key, String name, StringBuilder log, String label) {
        try {
            Object o = ex.get(key);
            if (o != null) log.append(' ').append(label).append('=').append(desc(o));
            if (o instanceof Bitmap) return Images.save(this, (Bitmap) o, name, true);
            if (o instanceof Icon) return Images.saveIcon(this, (Icon) o, name);
        } catch (Throwable ignored) {}
        return null;
    }

    /** Saves android.app.Person#getIcon() (API 28+, read by reflection). */
    private String savePersonIcon(String pkg, Object person, String name) {
        if (person == null) return null;
        try {
            Object ic = person.getClass().getMethod("getIcon").invoke(person);
            if (ic instanceof Icon) return Images.saveIcon(this, (Icon) ic, name);
        } catch (Throwable ignored) {}
        return null;
    }

    private static String desc(Object o) {
        if (o == null) return "null";
        String s = o.toString();
        int sp = s.indexOf(' ');
        return o instanceof Icon && sp > 0 ? s.substring(0, sp) + ")" : o.getClass().getSimpleName();
    }

    private String appName(String pkg) {
        String s = appNames.get(pkg);
        if (s != null) return s;
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            s = pm.getApplicationLabel(ai).toString();
        } catch (Throwable t) {
            s = pkg;
        }
        appNames.put(pkg, s);
        return s;
    }

    /** Set by the open history screen so it refreshes when something new is saved. */
    public static volatile Runnable onNew;

    private void broadcast() {
        final Runnable r = onNew;
        if (r != null) new Handler(android.os.Looper.getMainLooper()).post(r);
    }

    private void maybeClean() {
        long nowMs = System.currentTimeMillis();
        if (nowMs - Prefs.lastClean(this) > 6 * 3600 * 1000L) Cleanup.run(this);
    }

    // ---------- helpers ----------

    static String str(CharSequence cs) { return cs == null ? null : cs.toString().trim(); }

    /** android.app.Person (API 28) via reflection, since we compile against an older SDK. */
    static String personName(Object person) {
        if (person == null) return null;
        try {
            Object name = person.getClass().getMethod("getName").invoke(person);
            return name == null ? null : name.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    static String sha1(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] d = md.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 12; i++) sb.append(String.format("%02x", d[i]));
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(s.hashCode());
        }
    }

    public static boolean hasAccess(Context c) {
        String flat = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return flat != null && flat.contains(c.getPackageName());
    }

    /** Forces Android to reconnect the listener (useful after MIUI killed the app). */
    public static void rebind(Context c) {
        ComponentName cn = new ComponentName(c, NotifListener.class);
        try {
            NotificationListenerService.class.getMethod("requestRebind", ComponentName.class).invoke(null, cn);
        } catch (Throwable ignored) {}
    }

    public static void toggleAndRebind(Context c) {
        PackageManager pm = c.getPackageManager();
        ComponentName cn = new ComponentName(c, NotifListener.class);
        pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        rebind(c);
    }
}
