package com.zac.notifvault;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class SettingsActivity extends Activity {
    private static final int RC_CSV = 11, RC_ZIP = 12, RC_IMPORT = 13;
    private static final int[] DAYS = {0, 7, 30, 90, 365};

    private LinearLayout body;
    private TextView keepValue, accessValue;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final Context c = this;
        LinearLayout root = Ui.vbox(c);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topBar(this, getString(R.string.settings)));
        ScrollView sv = new ScrollView(c);
        body = Ui.vbox(c);
        body.setPadding(0, 0, 0, Ui.dp(c, 40));
        sv.addView(body);
        root.addView(sv, Ui.weight(Ui.MATCH, 0, 1));
        setContentView(root);
        Ui.fitSystemBars(root);

        // Recording
        body.addView(Ui.section(c, getString(R.string.s_recording)));
        accessValue = Ui.text(c, "", 13, Ui.SUB, false);
        row(getString(R.string.s_access), accessValue, new Runnable() {
            public void run() { MainActivity.openAccessSettings(SettingsActivity.this); }
        });
        row(getString(R.string.apps_title), null, new Runnable() {
            public void run() { startActivity(new Intent(c, AppPickerActivity.class)); }
        });
        switchRow(getString(R.string.s_ignore_ongoing), getString(R.string.s_ignore_ongoing_sub), Prefs.ignoreOngoing(c),
                new CompoundButton.OnCheckedChangeListener() {
                    public void onCheckedChanged(CompoundButton bt, boolean on) { Prefs.setIgnoreOngoing(c, on); }
                });
        switchRow(getString(R.string.s_save_images), getString(R.string.s_save_images_sub), Prefs.saveImages(c),
                new CompoundButton.OnCheckedChangeListener() {
                    public void onCheckedChanged(CompoundButton bt, boolean on) { Prefs.setSaveImages(c, on); }
                });
        keepValue = Ui.text(c, "", 13, Ui.SUB, false);
        row(getString(R.string.s_autodelete), keepValue, new Runnable() { public void run() { pickKeep(); } });
        updateKeep();
        row(getString(R.string.s_fix), sub(getString(R.string.s_fix_sub)), new Runnable() {
            public void run() {
                NotifListener.toggleAndRebind(c);
                Toast.makeText(c, R.string.restarted, Toast.LENGTH_SHORT).show();
            }
        });

        // Xiaomi
        body.addView(Ui.section(c, getString(R.string.s_xiaomi)));
        TextView xsub = Ui.text(c, getString(R.string.s_xiaomi_sub), 13, Ui.WARN, false);
        xsub.setPadding(Ui.dp(c, 20), 0, Ui.dp(c, 20), Ui.dp(c, 6));
        body.addView(xsub);
        row(getString(R.string.s_autostart), null, new Runnable() { public void run() { openAutostart(); } });
        row(getString(R.string.s_battery), null, new Runnable() { public void run() { openBattery(); } });
        row(getString(R.string.s_lock), sub(getString(R.string.s_lock_body)), null);
        row(getString(R.string.s_samsung), sub(getString(R.string.s_samsung_body)), new Runnable() {
            public void run() { openSamsungSleeping(); }
        });

        // Backup
        body.addView(Ui.section(c, getString(R.string.s_backup)));
        row(getString(R.string.s_export_csv), null, new Runnable() {
            public void run() { create("text/csv", "notif-vault-" + stamp() + ".csv", RC_CSV); }
        });
        row(getString(R.string.s_export_zip), null, new Runnable() {
            public void run() { create("application/zip", "notif-vault-backup-" + stamp() + ".zip", RC_ZIP); }
        });
        row(getString(R.string.s_import_zip), null, new Runnable() {
            public void run() {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"});
                startSafe(i, RC_IMPORT);
            }
        });

        row(getString(R.string.s_diag), sub(getString(R.string.s_diag_sub)), new Runnable() {
            public void run() { showDiag(); }
        });

        // Danger
        body.addView(Ui.section(c, getString(R.string.s_danger)));
        TextView clear = Ui.text(c, getString(R.string.s_clear), 16, Ui.DANGER, false);
        row(clear, null, new Runnable() {
            public void run() {
                new AlertDialog.Builder(c).setMessage(R.string.s_clear_confirm)
                        .setPositiveButton(R.string.delete, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                Db.get(c).deleteAll(c);
                                Toast.makeText(c, R.string.deleted_toast, Toast.LENGTH_SHORT).show();
                            }
                        }).setNegativeButton(R.string.cancel, null).show();
            }
        });

        TextView about = Ui.text(c, getString(R.string.s_about) + "\nv" + versionName(), 12, Ui.SUB, false);
        about.setPadding(Ui.dp(c, 20), Ui.dp(c, 24), Ui.dp(c, 20), 0);
        body.addView(about);
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean on = NotifListener.hasAccess(this);
        accessValue.setText("● " + getString(on ? R.string.status_on : R.string.status_off));
        accessValue.setTextColor(on ? Ui.GOOD : Ui.WARN);
    }

    // ---------- rows ----------

    private TextView sub(String s) {
        TextView t = Ui.text(this, s, 13, Ui.SUB, false);
        return t;
    }

    private void row(String title, View under, Runnable click) {
        row(Ui.text(this, title, 16, Ui.TEXT, false), under, click);
    }

    private void row(TextView title, View under, final Runnable click) {
        Context c = this;
        LinearLayout r = Ui.vbox(c);
        r.setPadding(Ui.dp(c, 20), Ui.dp(c, 14), Ui.dp(c, 20), Ui.dp(c, 14));
        r.addView(title);
        if (under != null) {
            under.setPadding(0, Ui.dp(c, 3), 0, 0);
            r.addView(under);
        }
        if (click != null) {
            r.setBackground(Ui.ripple(c, new android.graphics.drawable.ColorDrawable(Ui.BG), 0));
            r.setClickable(true);
            r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { click.run(); } });
        }
        body.addView(r);
    }

    private void switchRow(String title, String subtitle, boolean checked, CompoundButton.OnCheckedChangeListener l) {
        Context c = this;
        LinearLayout r = Ui.hbox(c);
        r.setPadding(Ui.dp(c, 20), Ui.dp(c, 12), Ui.dp(c, 16), Ui.dp(c, 12));
        LinearLayout col = Ui.vbox(c);
        col.addView(Ui.text(c, title, 16, Ui.TEXT, false));
        TextView s = sub(subtitle);
        s.setPadding(0, Ui.dp(c, 3), Ui.dp(c, 8), 0);
        col.addView(s);
        r.addView(col, Ui.weight(0, Ui.WRAP, 1));
        final Switch sw = new Switch(c);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(l);
        r.addView(sw);
        r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { sw.toggle(); } });
        body.addView(r);
    }

    private void updateKeep() {
        int d = Prefs.keepDays(this);
        keepValue.setText(d == 0 ? getString(R.string.s_never) : getString(R.string.s_days_fmt, d));
    }

    private void pickKeep() {
        String[] labels = new String[DAYS.length];
        int cur = 0;
        for (int i = 0; i < DAYS.length; i++) {
            labels[i] = DAYS[i] == 0 ? getString(R.string.s_never) : getString(R.string.s_days_fmt, DAYS[i]);
            if (DAYS[i] == Prefs.keepDays(this)) cur = i;
        }
        new AlertDialog.Builder(this).setTitle(R.string.s_autodelete)
                .setSingleChoiceItems(labels, cur, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        Prefs.setKeepDays(SettingsActivity.this, DAYS[w]);
                        updateKeep();
                        Cleanup.runAsync(SettingsActivity.this);
                        d.dismiss();
                    }
                }).show();
    }

    private String versionName() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Throwable t) { return ""; }
    }

    private void showDiag() {
        final String log = Diag.read(this);
        TextView t = Ui.text(this, log.isEmpty() ? "-" : log, 12, Ui.TEXT, false);
        t.setTypeface(android.graphics.Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        t.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), Ui.dp(this, 12));
        ScrollView sv = new ScrollView(this);
        sv.addView(t);
        new AlertDialog.Builder(this).setTitle(R.string.s_diag).setView(sv)
                .setPositiveButton(R.string.copy, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        android.content.ClipboardManager cm =
                                (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("diagnostics", log));
                        Toast.makeText(SettingsActivity.this, R.string.copied, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.ok, null).show();
    }

    // ---------- Xiaomi helpers ----------

    private void openAutostart() {
        Intent[] tries = {
                new Intent().setComponent(new ComponentName("com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity")),
                new Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT),
                appDetails()};
        launchFirst(tries);
    }

    private void openBattery() {
        Intent miui = new Intent().setComponent(new ComponentName("com.miui.powerkeeper",
                "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"));
        miui.putExtra("package_name", getPackageName());
        miui.putExtra("package_label", getString(R.string.app_name));
        // App info > Battery > Unrestricted (Samsung, Pixel...); falls back to the system list.
        launchFirst(new Intent[]{miui, appDetails(), new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)});
    }

    /** Samsung Device care > Battery (Background usage limits live there). */
    private void openSamsungSleeping() {
        Intent[] tries = {
                new Intent().setComponent(new ComponentName("com.samsung.android.lool",
                        "com.samsung.android.sm.battery.ui.BatteryActivity")),
                new Intent().setComponent(new ComponentName("com.samsung.android.sm_cn",
                        "com.samsung.android.sm.battery.ui.BatteryActivity")),
                new Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
                appDetails()};
        launchFirst(tries);
    }

    private Intent appDetails() {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
    }

    private void launchFirst(Intent[] tries) {
        for (Intent i : tries) {
            try {
                startActivity(i);
                return;
            } catch (Throwable ignored) {}
        }
        Toast.makeText(this, R.string.open_failed, Toast.LENGTH_LONG).show();
    }

    // ---------- backup ----------

    private static String stamp() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private void create(String mime, String name, int rc) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mime);
        i.putExtra(Intent.EXTRA_TITLE, name);
        startSafe(i, rc);
    }

    private void startSafe(Intent i, int rc) {
        try {
            startActivityForResult(i, rc);
        } catch (Throwable t) {
            Toast.makeText(this, R.string.failed, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(final int rc, int result, Intent data) {
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        final Context app = getApplicationContext();
        final ProgressDialog pd = ProgressDialog.show(this, null, "…", true, false);
        new Thread(new Runnable() {
            @Override public void run() {
                int n = -1;
                try {
                    if (rc == RC_CSV) n = Backup.exportCsv(app, uri);
                    else if (rc == RC_ZIP) n = Backup.exportZip(app, uri);
                    else if (rc == RC_IMPORT) n = Backup.importZip(app, uri);
                } catch (Throwable t) {
                    n = -1;
                }
                final int done = n;
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override public void run() {
                        try { pd.dismiss(); } catch (Throwable ignored) {}
                        Toast.makeText(app, done < 0 ? app.getString(R.string.failed)
                                : app.getString(R.string.done_fmt, done), Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }
}
