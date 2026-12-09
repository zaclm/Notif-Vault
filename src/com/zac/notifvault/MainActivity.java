package com.zac.notifvault;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.CursorAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {
    private EditText search;
    private ListView list;
    private TextView empty, count, status;
    private LinearLayout banner;
    private TextView chipApp, chipTime, chipDeleted, chipImages;
    private Adapter adapter;

    private String filterPkg = null;
    private String filterAppLabel = null;
    private int filterTime = 0; // 0 any, 1 today, 2 7d, 3 30d
    private boolean filterDeleted = false, filterImages = false;

    private final Handler handler = new Handler();
    private final Runnable reload = new Runnable() { @Override public void run() { reload(); } };
    private final Map<String, Drawable> appIcons = new HashMap<String, Drawable>();

    private final Runnable newReceiver = new Runnable() {
        @Override public void run() { reload(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final Context c = this;
        LinearLayout root = Ui.vbox(c);
        root.setBackgroundColor(Ui.BG);

        // Header
        LinearLayout header = Ui.hbox(c);
        header.setPadding(Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 12), Ui.dp(c, 6));
        LinearLayout titles = Ui.vbox(c);
        titles.addView(Ui.text(c, getString(R.string.app_name), 26, Ui.TEXT, true));
        status = Ui.text(c, "", 13, Ui.SUB, false);
        titles.addView(status);
        header.addView(titles, Ui.weight(0, Ui.WRAP, 1));
        TextView apps = Ui.pill(c, getString(R.string.pick_apps), false);
        apps.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(c, AppPickerActivity.class)); }
        });
        header.addView(apps);
        TextView settings = Ui.text(c, "⚙", 22, Ui.TEXT, false);
        settings.setGravity(Gravity.CENTER);
        settings.setBackground(Ui.ripple(c, Ui.round(c, Ui.BG, 24), 24));
        settings.setClickable(true);
        settings.setContentDescription(getString(R.string.settings));
        settings.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(c, SettingsActivity.class)); }
        });
        header.addView(settings, Ui.lpm(c, Ui.dp(c, 46), Ui.dp(c, 46), 6, 0, 0, 0));
        root.addView(header);

        // Banner (access off / no apps picked)
        banner = Ui.vbox(c);
        banner.setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 14));
        banner.setBackground(Ui.outline(c, 0x22FFB547, 0x66FFB547, 16));
        root.addView(banner, Ui.lpm(c, Ui.MATCH, Ui.WRAP, 16, 8, 16, 4));

        // Search
        search = Ui.search(c, getString(R.string.search_hint));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int d) {}
            public void onTextChanged(CharSequence s, int a, int b2, int d) {}
            public void afterTextChanged(Editable e) {
                handler.removeCallbacks(reload);
                handler.postDelayed(reload, 250);
            }
        });
        root.addView(search, Ui.lpm(c, Ui.MATCH, Ui.WRAP, 16, 10, 16, 0));

        // Filter chips
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.hbox(c);
        chips.setPadding(Ui.dp(c, 16), Ui.dp(c, 10), Ui.dp(c, 16), Ui.dp(c, 4));
        chipApp = Ui.pill(c, "", false);
        chipTime = Ui.pill(c, "", false);
        chipDeleted = Ui.pill(c, getString(R.string.f_deleted), false);
        chipImages = Ui.pill(c, getString(R.string.f_images), false);
        chipApp.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { pickApp(); } });
        chipTime.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { pickTime(); } });
        chipDeleted.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { filterDeleted = !filterDeleted; reload(); }
        });
        chipImages.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { filterImages = !filterImages; reload(); }
        });
        TextView[] all = {chipApp, chipTime, chipDeleted, chipImages};
        for (TextView t : all) chips.addView(t, Ui.lpm(c, Ui.WRAP, Ui.WRAP, 0, 0, 8, 0));
        hs.addView(chips);
        root.addView(hs);

        count = Ui.text(c, "", 12, Ui.SUB, false);
        count.setPadding(Ui.dp(c, 20), Ui.dp(c, 6), Ui.dp(c, 20), Ui.dp(c, 2));
        root.addView(count);

        // List + empty view
        FrameLayout frame = new FrameLayout(c);
        list = new ListView(c);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setSelector(new android.graphics.drawable.ColorDrawable(0));
        list.setClipToPadding(false);
        list.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 24));
        list.setFastScrollEnabled(true);
        frame.addView(list);
        empty = Ui.text(c, "", 15, Ui.SUB, false);
        empty.setGravity(Gravity.CENTER);
        empty.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        empty.setPadding(Ui.dp(c, 40), 0, Ui.dp(c, 40), Ui.dp(c, 80));
        frame.addView(empty, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        list.setEmptyView(empty);
        root.addView(frame, Ui.weight(Ui.MATCH, 0, 1));

        adapter = new Adapter(c);
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                startActivity(new Intent(c, DetailActivity.class).putExtra("id", id));
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, final long id) {
                new AlertDialog.Builder(c)
                        .setMessage(R.string.delete_one_confirm)
                        .setPositiveButton(R.string.delete, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                Db.get(c).deleteOne(c, id);
                                reload();
                            }
                        })
                        .setNegativeButton(R.string.cancel, null).show();
                return true;
            }
        });

        setContentView(root);
        Ui.fitSystemBars(root);
        Cleanup.runAsync(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        NotifListener.onNew = newReceiver;
        if (NotifListener.hasAccess(this) && !NotifListener.connected) NotifListener.rebind(this);
        updateBanner();
        reload();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (NotifListener.onNew == newReceiver) NotifListener.onNew = null;
    }

    @Override
    protected void onDestroy() {
        adapter.changeCursor(null);
        super.onDestroy();
    }

    private void updateBanner() {
        final Context c = this;
        banner.removeAllViews();
        boolean access = NotifListener.hasAccess(c);
        boolean anyApps = Prefs.recordAll(c) || !Prefs.apps(c).isEmpty();
        boolean on = access && anyApps;
        status.setText("● " + getString(on ? R.string.status_on : R.string.status_off));
        status.setTextColor(on ? Ui.GOOD : Ui.WARN);

        if (on) { banner.setVisibility(View.GONE); return; }
        banner.setVisibility(View.VISIBLE);
        final boolean needAccess = !access;
        banner.addView(Ui.text(c, getString(needAccess ? R.string.access_off_title : R.string.no_apps_title), 16, Ui.TEXT, true));
        TextView body = Ui.text(c, getString(needAccess ? R.string.access_off_body : R.string.no_apps_body), 14, Ui.SUB, false);
        body.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 12));
        banner.addView(body);
        TextView btn = Ui.button(c, getString(needAccess ? R.string.enable_access : R.string.pick_apps), Ui.WARN, Ui.BG);
        btn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (needAccess) openAccessSettings(MainActivity.this);
                else startActivity(new Intent(c, AppPickerActivity.class));
            }
        });
        LinearLayout row = Ui.hbox(c);
        row.addView(btn);
        banner.addView(row);
        if (needAccess) {
            TextView hint = Ui.text(c, getString(R.string.restricted_hint), 12, Ui.SUB, false);
            hint.setPadding(0, Ui.dp(c, 10), 0, 0);
            banner.addView(hint);
        }
    }

    static void openAccessSettings(Activity a) {
        try {
            a.startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
        } catch (Throwable t) {
            Toast.makeText(a, R.string.open_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void reload() {
        List<String> where = new ArrayList<String>();
        List<String> args = new ArrayList<String>();
        String q = search.getText().toString().trim();
        if (!q.isEmpty()) {
            String like = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            where.add("(title LIKE ? ESCAPE '\\' OR text LIKE ? ESCAPE '\\' OR app LIKE ? ESCAPE '\\' OR conv LIKE ? ESCAPE '\\' OR sender LIKE ? ESCAPE '\\')");
            for (int i = 0; i < 5; i++) args.add(like);
        }
        if (filterPkg != null) { where.add("pkg=?"); args.add(filterPkg); }
        if (filterTime > 0) {
            long since;
            if (filterTime == 1) {
                java.util.Calendar cal = java.util.Calendar.getInstance();
                cal.set(java.util.Calendar.HOUR_OF_DAY, 0);
                cal.set(java.util.Calendar.MINUTE, 0);
                cal.set(java.util.Calendar.SECOND, 0);
                cal.set(java.util.Calendar.MILLISECOND, 0);
                since = cal.getTimeInMillis();
            } else {
                since = System.currentTimeMillis() - (filterTime == 2 ? 7 : 30) * 86400000L;
            }
            where.add("ts>=?");
            args.add(String.valueOf(since));
        }
        if (filterDeleted) where.add("deleted=1");
        if (filterImages) where.add("pic IS NOT NULL");

        Cursor cur = Db.get(this).query(where.isEmpty() ? null : TextUtils.join(" AND ", where),
                args.toArray(new String[0]), 5000);
        adapter.changeCursor(cur);

        boolean filtered = !q.isEmpty() || filterPkg != null || filterTime > 0 || filterDeleted || filterImages;
        empty.setText(filtered ? R.string.empty_filtered : R.string.empty);
        count.setText(getString(R.string.count_fmt, cur.getCount()));

        chipApp.setText((filterPkg == null ? getString(R.string.f_all_apps) : filterAppLabel) + "  ▾");
        Ui.stylePill(chipApp, filterPkg != null);
        int[] timeLabels = {R.string.f_any_time, R.string.f_today, R.string.f_7d, R.string.f_30d};
        chipTime.setText(getString(timeLabels[filterTime]) + "  ▾");
        Ui.stylePill(chipTime, filterTime > 0);
        Ui.stylePill(chipDeleted, filterDeleted);
        Ui.stylePill(chipImages, filterImages);
    }

    private void pickApp() {
        final List<String[]> apps = Db.get(this).savedApps();
        String[] labels = new String[apps.size() + 1];
        labels[0] = getString(R.string.f_all_apps);
        for (int i = 0; i < apps.size(); i++) labels[i + 1] = apps.get(i)[1] + "  (" + apps.get(i)[2] + ")";
        new AlertDialog.Builder(this).setTitle(R.string.f_app_title)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        if (w == 0) { filterPkg = null; filterAppLabel = null; }
                        else { filterPkg = apps.get(w - 1)[0]; filterAppLabel = apps.get(w - 1)[1]; }
                        reload();
                    }
                }).show();
    }

    private void pickTime() {
        String[] labels = {getString(R.string.f_any_time), getString(R.string.f_today),
                getString(R.string.f_7d), getString(R.string.f_30d)};
        new AlertDialog.Builder(this).setTitle(R.string.f_time_title)
                .setSingleChoiceItems(labels, filterTime, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { filterTime = w; d.dismiss(); reload(); }
                }).show();
    }

    Drawable appIcon(String pkg) {
        if (appIcons.containsKey(pkg)) return appIcons.get(pkg);
        Drawable d = null;
        try { d = getPackageManager().getApplicationIcon(pkg); } catch (Throwable ignored) {}
        appIcons.put(pkg, d);
        return d;
    }

    // ---------- list adapter ----------

    private static final class Holder {
        ImageView icon, appIcon, pic;
        TextView app, time, title, body, badge;
    }

    private final class Adapter extends CursorAdapter {
        Adapter(Context c) { super(c, null, 0); }

        @Override
        public View newView(Context c, Cursor cur, ViewGroup parent) {
            Holder h = new Holder();
            LinearLayout outer = Ui.vbox(c);
            outer.setPadding(Ui.dp(c, 16), Ui.dp(c, 5), Ui.dp(c, 16), Ui.dp(c, 5));

            LinearLayout card = Ui.hbox(c);
            card.setGravity(Gravity.TOP);
            card.setPadding(Ui.dp(c, 14), Ui.dp(c, 14), Ui.dp(c, 14), Ui.dp(c, 14));
            card.setBackground(Ui.round(c, Ui.CARD, 18));

            FrameLayout iconBox = new FrameLayout(c);
            h.icon = new ImageView(c);
            h.icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
            h.icon.setBackground(Ui.round(c, Ui.CARD2, 22));
            h.icon.setClipToOutline(true);
            iconBox.addView(h.icon, new FrameLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44)));
            h.appIcon = new ImageView(c);
            FrameLayout.LayoutParams ap = new FrameLayout.LayoutParams(Ui.dp(c, 18), Ui.dp(c, 18), Gravity.BOTTOM | Gravity.END);
            iconBox.addView(h.appIcon, ap);
            card.addView(iconBox, Ui.lp(Ui.dp(c, 48), Ui.dp(c, 48)));

            LinearLayout col = Ui.vbox(c);
            col.setPadding(Ui.dp(c, 12), 0, 0, 0);
            LinearLayout top = Ui.hbox(c);
            h.app = Ui.text(c, "", 12, Ui.ACCENT, true);
            h.app.setSingleLine(true);
            h.app.setEllipsize(TextUtils.TruncateAt.END);
            top.addView(h.app, Ui.weight(0, Ui.WRAP, 1));
            h.time = Ui.text(c, "", 12, Ui.SUB, false);
            top.addView(h.time);
            col.addView(top);
            h.title = Ui.text(c, "", 16, Ui.TEXT, true);
            h.title.setMaxLines(2);
            h.title.setEllipsize(TextUtils.TruncateAt.END);
            h.title.setPadding(0, Ui.dp(c, 2), 0, 0);
            col.addView(h.title);
            h.body = Ui.text(c, "", 14, 0xFFC9CEDA, false);
            h.body.setMaxLines(5);
            h.body.setEllipsize(TextUtils.TruncateAt.END);
            h.body.setPadding(0, Ui.dp(c, 2), 0, 0);
            col.addView(h.body);
            h.badge = Ui.text(c, getString(R.string.deleted_badge), 11, Ui.DANGER, true);
            h.badge.setPadding(Ui.dp(c, 8), Ui.dp(c, 3), Ui.dp(c, 8), Ui.dp(c, 3));
            h.badge.setBackground(Ui.round(c, 0x26FF6B6B, 8));
            col.addView(h.badge, Ui.lpm(c, Ui.WRAP, Ui.WRAP, 0, 8, 0, 0));
            h.pic = new ImageView(c);
            h.pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
            h.pic.setBackground(Ui.round(c, Ui.CARD2, 12));
            h.pic.setClipToOutline(true);
            col.addView(h.pic, Ui.lpm(c, Ui.MATCH, Ui.dp(c, 170), 0, 10, 0, 0));
            card.addView(col, Ui.weight(0, Ui.WRAP, 1));

            outer.addView(card);
            outer.setTag(h);
            return outer;
        }

        @Override
        public void bindView(View v, Context c, Cursor cur) {
            Holder h = (Holder) v.getTag();
            String pkg = cur.getString(cur.getColumnIndex("pkg"));
            String title = cur.getString(cur.getColumnIndex("title"));
            String text = cur.getString(cur.getColumnIndex("text"));
            String conv = cur.getString(cur.getColumnIndex("conv"));
            String sender = cur.getString(cur.getColumnIndex("sender"));
            String icon = cur.getString(cur.getColumnIndex("icon"));
            String pic = cur.getString(cur.getColumnIndex("pic"));
            String app = cur.getString(cur.getColumnIndex("app"));

            String appLine = app;
            if (!TextUtils.isEmpty(conv) && !TextUtils.equals(conv, title)) appLine = app + " · " + conv;
            h.app.setText(appLine);
            h.time.setText(Ui.when(c, cur.getLong(cur.getColumnIndex("ts"))));
            h.title.setText(TextUtils.isEmpty(title) ? app : title);
            h.title.setVisibility(View.VISIBLE);
            h.body.setText(text);
            h.body.setVisibility(TextUtils.isEmpty(text) ? View.GONE : View.VISIBLE);
            h.badge.setVisibility(cur.getInt(cur.getColumnIndex("deleted")) == 1 ? View.VISIBLE : View.GONE);

            Drawable appIco = appIcon(pkg);
            if (icon != null) {
                Images.load(h.icon, icon, Ui.dp(c, 44));
                h.appIcon.setImageDrawable(appIco);
                h.appIcon.setVisibility(appIco == null ? View.GONE : View.VISIBLE);
            } else {
                h.icon.setTag(null);
                h.icon.setImageDrawable(appIco);
                h.appIcon.setVisibility(View.GONE);
            }
            if (pic != null) {
                h.pic.setVisibility(View.VISIBLE);
                Images.load(h.pic, pic, Ui.dp(c, 360));
            } else {
                h.pic.setTag(null);
                h.pic.setImageDrawable(null);
                h.pic.setVisibility(View.GONE);
            }
        }
    }
}
