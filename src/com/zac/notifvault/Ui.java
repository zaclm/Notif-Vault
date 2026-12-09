package com.zac.notifvault;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Code-built UI helpers so the app needs no support libraries. */
public final class Ui {
    public static final int BG = 0xFF0F1115;
    public static final int CARD = 0xFF1A1D24;
    public static final int CARD2 = 0xFF242833;
    public static final int LINE = 0xFF2C313D;
    public static final int TEXT = 0xFFECEEF3;
    public static final int SUB = 0xFF9AA1B2;
    public static final int ACCENT = 0xFF7C9CFF;
    public static final int ACCENT_DIM = 0x337C9CFF;
    public static final int DANGER = 0xFFFF6B6B;
    public static final int GOOD = 0xFF4FD1A1;
    public static final int WARN = 0xFFFFB547;

    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable outline(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable g = round(c, fill, radiusDp);
        g.setStroke(dp(c, 1), stroke);
        return g;
    }

    public static Drawable ripple(Context c, Drawable content, float radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, round(c, 0xFFFFFFFF, radiusDp));
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return t;
    }

    public static TextView pill(Context c, String s, boolean active) {
        TextView t = text(c, s, 14, active ? BG : TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        stylePill(t, active);
        t.setClickable(true);
        return t;
    }

    public static void stylePill(TextView t, boolean active) {
        Context c = t.getContext();
        t.setTextColor(active ? BG : TEXT);
        t.setBackground(ripple(c, active ? round(c, ACCENT, 20) : outline(c, CARD, LINE, 20), 20));
    }

    public static TextView button(Context c, String s, int bg, int fg) {
        TextView t = text(c, s, 15, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 18), dp(c, 12), dp(c, 18), dp(c, 12));
        t.setBackground(ripple(c, round(c, bg, 14), 14));
        t.setClickable(true);
        return t;
    }

    public static EditText search(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(SUB);
        e.setTextColor(TEXT);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        e.setBackground(round(c, CARD, 14));
        e.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return e;
    }

    public static LinearLayout vbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout hbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }

    public static LinearLayout.LayoutParams lpm(Context c, int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return p;
    }

    public static LinearLayout.LayoutParams weight(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    public static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    public static boolean rtl(Context c) {
        return c.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    /**
     * Android 15+ draws apps edge-to-edge (behind the status and navigation bars) for apps that
     * target it. Pad the root view by the bars' size so nothing hides underneath them.
     */
    public static void fitSystemBars(final View root) {
        if (android.os.Build.VERSION.SDK_INT < 35) return; // older Android already does this itself
        final int l = root.getPaddingLeft(), t = root.getPaddingTop(), r = root.getPaddingRight(), b = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public android.view.WindowInsets onApplyWindowInsets(View v, android.view.WindowInsets in) {
                v.setPadding(l + in.getSystemWindowInsetLeft(), t + in.getSystemWindowInsetTop(),
                        r + in.getSystemWindowInsetRight(), b + in.getSystemWindowInsetBottom());
                return in.consumeSystemWindowInsets();
            }
        });
        root.requestApplyInsets();
    }

    /** Top bar with a back arrow and a title. */
    public static LinearLayout topBar(final Activity a, String title) {
        LinearLayout bar = hbox(a);
        bar.setPadding(dp(a, 8), dp(a, 8), dp(a, 16), dp(a, 8));
        TextView back = text(a, rtl(a) ? "→" : "←", 24, TEXT, false);
        back.setGravity(Gravity.CENTER);
        back.setBackground(ripple(a, round(a, BG, 24), 24));
        back.setClickable(true);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { a.finish(); }
        });
        bar.addView(back, lp(dp(a, 48), dp(a, 48)));
        TextView t = text(a, title, 21, TEXT, true);
        t.setPadding(dp(a, 8), 0, 0, 0);
        bar.addView(t, weight(0, WRAP, 1));
        return bar;
    }

    public static TextView section(Context c, String s) {
        TextView t = text(c, s.toUpperCase(), 12, ACCENT, true);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(c, 20), dp(c, 22), dp(c, 20), dp(c, 8));
        return t;
    }

    /** Formats a timestamp the way the phone's locale expects. */
    public static String when(Context c, long ts) {
        long now = System.currentTimeMillis();
        int flags = android.text.format.DateUtils.FORMAT_SHOW_TIME;
        java.util.Calendar a = java.util.Calendar.getInstance();
        java.util.Calendar b = java.util.Calendar.getInstance();
        a.setTimeInMillis(ts);
        b.setTimeInMillis(now);
        boolean sameDay = a.get(java.util.Calendar.YEAR) == b.get(java.util.Calendar.YEAR)
                && a.get(java.util.Calendar.DAY_OF_YEAR) == b.get(java.util.Calendar.DAY_OF_YEAR);
        if (!sameDay) {
            flags |= android.text.format.DateUtils.FORMAT_SHOW_DATE | android.text.format.DateUtils.FORMAT_ABBREV_MONTH;
            if (now - ts < 6 * 86400000L) flags |= android.text.format.DateUtils.FORMAT_SHOW_WEEKDAY
                    | android.text.format.DateUtils.FORMAT_ABBREV_WEEKDAY;
            if (a.get(java.util.Calendar.YEAR) != b.get(java.util.Calendar.YEAR))
                flags |= android.text.format.DateUtils.FORMAT_SHOW_YEAR;
        }
        return android.text.format.DateUtils.formatDateTime(c, ts, flags);
    }

    public static String full(Context c, long ts) {
        return android.text.format.DateUtils.formatDateTime(c, ts,
                android.text.format.DateUtils.FORMAT_SHOW_DATE | android.text.format.DateUtils.FORMAT_SHOW_TIME
                        | android.text.format.DateUtils.FORMAT_SHOW_YEAR | android.text.format.DateUtils.FORMAT_SHOW_WEEKDAY);
    }
}
