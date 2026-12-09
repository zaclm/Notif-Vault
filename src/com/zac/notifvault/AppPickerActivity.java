package com.zac.notifvault;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Lets the user choose which apps' notifications are kept. */
public class AppPickerActivity extends Activity {
    private static final class App {
        String pkg, label;
        boolean system, launchable;
        Drawable icon;
    }

    private final List<App> allApps = new ArrayList<App>();
    private final List<App> shown = new ArrayList<App>();
    private Set<String> selected;
    private boolean showSystem = false;
    private EditText search;
    private ListView list;
    private ProgressBar progress;
    private LinearLayout listControls;
    private Switch allSwitch;
    private AppAdapter adapter;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final Context c = this;
        selected = Prefs.apps(c);

        LinearLayout root = Ui.vbox(c);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topBar(this, getString(R.string.apps_title)));

        // Record-all switch card
        LinearLayout allCard = Ui.hbox(c);
        allCard.setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14));
        allCard.setBackground(Ui.round(c, Ui.CARD, 16));
        LinearLayout tcol = Ui.vbox(c);
        tcol.addView(Ui.text(c, getString(R.string.record_all), 16, Ui.TEXT, true));
        tcol.addView(Ui.text(c, getString(R.string.record_all_sub), 13, Ui.SUB, false));
        allCard.addView(tcol, Ui.weight(0, Ui.WRAP, 1));
        allSwitch = new Switch(c);
        allSwitch.setChecked(Prefs.recordAll(c));
        allSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton bt, boolean on) {
                Prefs.setRecordAll(c, on);
                updateEnabled();
            }
        });
        allCard.addView(allSwitch);
        root.addView(allCard, Ui.lpm(c, Ui.MATCH, Ui.WRAP, 16, 4, 16, 8));

        listControls = Ui.vbox(c);
        search = Ui.search(c, getString(R.string.search_apps));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int d) {}
            public void onTextChanged(CharSequence s, int a, int b2, int d) {}
            public void afterTextChanged(Editable e) { filter(); }
        });
        listControls.addView(search, Ui.lpm(c, Ui.MATCH, Ui.WRAP, 16, 4, 16, 8));

        LinearLayout row = Ui.hbox(c);
        row.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 16), Ui.dp(c, 6));
        TextView allBtn = Ui.pill(c, getString(R.string.select_all), false);
        TextView noneBtn = Ui.pill(c, getString(R.string.select_none), false);
        allBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { for (App a : shown) selected.add(a.pkg); save(); }
        });
        noneBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { for (App a : shown) selected.remove(a.pkg); save(); }
        });
        row.addView(allBtn, Ui.lpm(c, Ui.WRAP, Ui.WRAP, 0, 0, 8, 0));
        row.addView(noneBtn);
        View spacer = new View(c);
        row.addView(spacer, Ui.weight(0, 1, 1));
        CheckBox sys = new CheckBox(c);
        sys.setText(R.string.system_apps);
        sys.setTextColor(Ui.SUB);
        sys.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton bt, boolean on) { showSystem = on; filter(); }
        });
        row.addView(sys);
        listControls.addView(row);
        root.addView(listControls);

        progress = new ProgressBar(c);
        root.addView(progress, Ui.lpm(c, Ui.WRAP, Ui.WRAP, 0, 40, 0, 0));
        ((LinearLayout.LayoutParams) progress.getLayoutParams()).gravity = Gravity.CENTER_HORIZONTAL;

        list = new ListView(c);
        list.setDivider(null);
        list.setFastScrollEnabled(true);
        adapter = new AppAdapter();
        list.setAdapter(adapter);
        root.addView(list, Ui.weight(Ui.MATCH, 0, 1));

        setContentView(root);
        Ui.fitSystemBars(root);
        updateEnabled();
        loadApps();
    }

    private void updateEnabled() {
        boolean all = allSwitch.isChecked();
        listControls.setAlpha(all ? 0.35f : 1f);
        list.setAlpha(all ? 0.35f : 1f);
        list.setEnabled(!all);
        search.setEnabled(!all);
    }

    private void loadApps() {
        final Context c = getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                PackageManager pm = c.getPackageManager();
                Set<String> launchable = new HashSet<String>();
                Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                for (ResolveInfo ri : pm.queryIntentActivities(main, 0)) launchable.add(ri.activityInfo.packageName);

                final List<App> out = new ArrayList<App>();
                for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                    if (ai.packageName.equals(c.getPackageName())) continue;
                    App a = new App();
                    a.pkg = ai.packageName;
                    a.label = pm.getApplicationLabel(ai).toString();
                    a.system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                            && (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
                    a.launchable = launchable.contains(ai.packageName);
                    try { a.icon = pm.getApplicationIcon(ai); } catch (Throwable ignored) {}
                    out.add(a);
                }
                final Collator col = Collator.getInstance();
                Collections.sort(out, new Comparator<App>() {
                    @Override public int compare(App x, App y) {
                        boolean sx = selected.contains(x.pkg), sy = selected.contains(y.pkg);
                        if (sx != sy) return sx ? -1 : 1;
                        return col.compare(x.label, y.label);
                    }
                });
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override public void run() {
                        allApps.clear();
                        allApps.addAll(out);
                        progress.setVisibility(View.GONE);
                        filter();
                    }
                });
            }
        }).start();
    }

    private void filter() {
        String q = search.getText().toString().trim().toLowerCase();
        shown.clear();
        for (App a : allApps) {
            boolean visible = showSystem || a.launchable || !a.system || selected.contains(a.pkg);
            if (!visible) continue;
            if (!q.isEmpty() && !a.label.toLowerCase().contains(q) && !a.pkg.toLowerCase().contains(q)) continue;
            shown.add(a);
        }
        adapter.notifyDataSetChanged();
    }

    private void save() {
        Prefs.setApps(this, selected);
        adapter.notifyDataSetChanged();
    }

    private final class AppAdapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int pos, View v, ViewGroup parent) {
            final Context c = AppPickerActivity.this;
            if (v == null) {
                LinearLayout row = Ui.hbox(c);
                row.setPadding(Ui.dp(c, 20), Ui.dp(c, 10), Ui.dp(c, 16), Ui.dp(c, 10));
                row.setBackground(Ui.ripple(c, new android.graphics.drawable.ColorDrawable(Ui.BG), 0));
                ImageView icon = new ImageView(c);
                icon.setId(1);
                row.addView(icon, Ui.lp(Ui.dp(c, 40), Ui.dp(c, 40)));
                LinearLayout col = Ui.vbox(c);
                col.setPadding(Ui.dp(c, 14), 0, Ui.dp(c, 8), 0);
                TextView label = Ui.text(c, "", 16, Ui.TEXT, false);
                label.setId(2);
                label.setSingleLine(true);
                label.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(label);
                TextView pkg = Ui.text(c, "", 12, Ui.SUB, false);
                pkg.setId(3);
                pkg.setSingleLine(true);
                pkg.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                col.addView(pkg);
                row.addView(col, Ui.weight(0, Ui.WRAP, 1));
                CheckBox cb = new CheckBox(c);
                cb.setId(4);
                cb.setClickable(false);
                cb.setFocusable(false);
                row.addView(cb);
                v = row;
            }
            final App a = shown.get(pos);
            ((ImageView) v.findViewById(1)).setImageDrawable(a.icon);
            ((TextView) v.findViewById(2)).setText(a.label);
            ((TextView) v.findViewById(3)).setText(a.pkg);
            ((CheckBox) v.findViewById(4)).setChecked(selected.contains(a.pkg));
            v.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    if (allSwitch.isChecked()) return;
                    if (!selected.remove(a.pkg)) selected.add(a.pkg);
                    save();
                }
            });
            return v;
        }
    }
}
