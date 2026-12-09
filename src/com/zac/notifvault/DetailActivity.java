package com.zac.notifvault;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/** Full view of one saved notification. */
public class DetailActivity extends Activity {
    private long id;
    private String shareText = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final Context c = this;
        id = getIntent().getLongExtra("id", -1);
        Cursor cur = Db.get(c).byId(id);
        if (!cur.moveToFirst()) { cur.close(); finish(); return; }

        String pkg = s(cur, "pkg"), app = s(cur, "app"), title = s(cur, "title"), text = s(cur, "text");
        String conv = s(cur, "conv"), sender = s(cur, "sender"), pic = s(cur, "pic"), icon = s(cur, "icon");
        long ts = cur.getLong(cur.getColumnIndex("ts"));
        long removed = cur.getLong(cur.getColumnIndex("removed_at"));
        boolean deleted = cur.getInt(cur.getColumnIndex("deleted")) == 1;
        cur.close();

        LinearLayout root = Ui.vbox(c);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topBar(this, app));
        ScrollView sv = new ScrollView(c);
        LinearLayout body = Ui.vbox(c);
        body.setPadding(Ui.dp(c, 20), Ui.dp(c, 8), Ui.dp(c, 20), Ui.dp(c, 40));
        sv.addView(body);
        root.addView(sv, Ui.weight(Ui.MATCH, 0, 1));

        // Header: avatar + title
        LinearLayout head = Ui.hbox(c);
        ImageView av = new ImageView(c);
        av.setScaleType(ImageView.ScaleType.CENTER_CROP);
        av.setBackground(Ui.round(c, Ui.CARD2, 28));
        av.setClipToOutline(true);
        Drawable appIcon = null;
        try { appIcon = getPackageManager().getApplicationIcon(pkg); } catch (Throwable ignored) {}
        if (icon != null) Images.load(av, icon, Ui.dp(c, 56)); else av.setImageDrawable(appIcon);
        head.addView(av, Ui.lp(Ui.dp(c, 56), Ui.dp(c, 56)));
        TextView t = Ui.text(c, TextUtils.isEmpty(title) ? app : title, 22, Ui.TEXT, true);
        t.setPadding(Ui.dp(c, 14), 0, 0, 0);
        t.setTextIsSelectable(true);
        head.addView(t, Ui.weight(0, Ui.WRAP, 1));
        body.addView(head);

        if (deleted) {
            TextView badge = Ui.text(c, getString(R.string.deleted_badge), 12, Ui.DANGER, true);
            badge.setPadding(Ui.dp(c, 10), Ui.dp(c, 4), Ui.dp(c, 10), Ui.dp(c, 4));
            badge.setBackground(Ui.round(c, 0x26FF6B6B, 8));
            body.addView(badge, Ui.lpm(c, Ui.WRAP, Ui.WRAP, 0, 14, 0, 0));
        }

        // Message text
        if (!TextUtils.isEmpty(text)) {
            TextView msg = Ui.text(c, text, 17, Ui.TEXT, false);
            msg.setTextIsSelectable(true);
            msg.setLineSpacing(0, 1.2f);
            msg.setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 14));
            msg.setBackground(Ui.round(c, Ui.CARD, 16));
            body.addView(msg, Ui.lpm(c, Ui.MATCH, Ui.WRAP, 0, 16, 0, 0));
        }

        // Picture
        if (pic != null) {
            ImageView iv = new ImageView(c);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setBackground(Ui.round(c, Ui.CARD, 16));
            iv.setClipToOutline(true);
            Bitmap bm = Images.decodeSampled(new File(Images.dir(c), pic), 1600);
            if (bm != null) {
                iv.setImageBitmap(bm);
                body.addView(iv, Ui.lpm(c, Ui.MATCH, Ui.WRAP, 0, 14, 0, 0));
            }
        }

        // Facts
        LinearLayout facts = Ui.vbox(c);
        facts.setPadding(Ui.dp(c, 16), Ui.dp(c, 6), Ui.dp(c, 16), Ui.dp(c, 6));
        facts.setBackground(Ui.round(c, Ui.CARD, 16));
        fact(facts, getString(R.string.d_received), Ui.full(c, ts));
        fact(facts, getString(R.string.d_app), app);
        if (!TextUtils.isEmpty(conv) && !TextUtils.equals(conv, title)) fact(facts, getString(R.string.d_conversation), conv);
        if (!TextUtils.isEmpty(sender) && !TextUtils.equals(sender, title)) fact(facts, getString(R.string.d_sender), sender);
        if (removed > 0) fact(facts, getString(R.string.d_removed), Ui.full(c, removed));
        body.addView(facts, Ui.lpm(c, Ui.MATCH, Ui.WRAP, 0, 14, 0, 0));

        shareText = (TextUtils.isEmpty(title) ? "" : title + "\n") + (text == null ? "" : text);

        // Actions
        LinearLayout actions = Ui.hbox(c);
        TextView copy = Ui.button(c, getString(R.string.copy), Ui.CARD2, Ui.TEXT);
        TextView share = Ui.button(c, getString(R.string.share), Ui.CARD2, Ui.TEXT);
        TextView del = Ui.button(c, getString(R.string.delete), 0x26FF6B6B, Ui.DANGER);
        actions.addView(copy, Ui.weight(0, Ui.WRAP, 1));
        actions.addView(share, Ui.lpm(c, 0, Ui.WRAP, 8, 0, 8, 0));
        ((LinearLayout.LayoutParams) share.getLayoutParams()).weight = 1;
        actions.addView(del, Ui.weight(0, Ui.WRAP, 1));
        body.addView(actions, Ui.lpm(c, Ui.MATCH, Ui.WRAP, 0, 18, 0, 0));

        copy.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("notification", shareText));
                Toast.makeText(c, R.string.copied, Toast.LENGTH_SHORT).show();
            }
        });
        share.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText);
                startActivity(Intent.createChooser(i, getString(R.string.share)));
            }
        });
        del.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(c).setMessage(R.string.delete_one_confirm)
                        .setPositiveButton(R.string.delete, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                Db.get(c).deleteOne(c, id);
                                finish();
                            }
                        }).setNegativeButton(R.string.cancel, null).show();
            }
        });

        setContentView(root);
        Ui.fitSystemBars(root);
    }

    private void fact(LinearLayout parent, String label, String value) {
        Context c = this;
        LinearLayout r = Ui.vbox(c);
        r.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 10));
        r.addView(Ui.text(c, label, 12, Ui.SUB, false));
        TextView v = Ui.text(c, value, 15, Ui.TEXT, false);
        v.setTextIsSelectable(true);
        r.addView(v);
        parent.addView(r);
    }

    private static String s(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        return i < 0 || c.isNull(i) ? null : c.getString(i);
    }
}
