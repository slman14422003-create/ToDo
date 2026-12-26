package com.todo.app;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** In-app bottom sheets for choosing a date or a time. */
final class Picker {
    interface DateCb { void on(int y, int m, int d); }
    interface TimeCb { void on(int h, int m); }

    static void date(Context c, long initial, long min, String extra, Runnable onExtra, DateCb cb) {
        Calendar sel = Calendar.getInstance();
        if (initial > 0) sel.setTimeInMillis(initial);
        Calendar month = (Calendar) sel.clone();
        month.set(Calendar.DAY_OF_MONTH, 1);
        LinearLayout body = column(c);
        Runnable[] draw = new Runnable[1];
        draw[0] = () -> {
            body.removeAllViews();
            LinearLayout head = new LinearLayout(c);
            head.addView(cell(c, "\u203a", false, v -> { month.add(Calendar.MONTH, -1); draw[0].run(); }), weight(1));
            head.addView(cell(c, new SimpleDateFormat("MMMM yyyy", new Locale("ar")).format(month.getTime()), false, null), weight(5));
            head.addView(cell(c, "\u2039", false, v -> { month.add(Calendar.MONTH, 1); draw[0].run(); }), weight(1));
            body.addView(head);
            LinearLayout row = new LinearLayout(c);
            for (String s : new String[]{"سبت", "أحد", "اثنين", "ثلاثا", "أربعا", "خميس", "جمعة"}) {
                TextView t = cell(c, s, false, null);
                t.setTextSize(11);
                row.addView(t, weight(1));
            }
            body.addView(row);
            int offset = month.get(Calendar.DAY_OF_WEEK) % 7; // week starts Saturday
            int days = month.getActualMaximum(Calendar.DAY_OF_MONTH);
            for (int i = 0; i < 42; i++) {
                if (i % 7 == 0) { row = new LinearLayout(c); body.addView(row); }
                int day = i - offset + 1;
                if (day < 1 || day > days) { row.addView(new View(c), weight(1)); continue; }
                Calendar x = (Calendar) month.clone();
                x.set(Calendar.DAY_OF_MONTH, day);
                boolean on = x.get(Calendar.YEAR) == sel.get(Calendar.YEAR)
                        && x.get(Calendar.DAY_OF_YEAR) == sel.get(Calendar.DAY_OF_YEAR);
                boolean off = min > 0 && x.getTimeInMillis() < Fmt.startOfDay(min);
                TextView t = cell(c, String.valueOf(day), on, off ? null : v -> {
                    sel.setTimeInMillis(x.getTimeInMillis());
                    draw[0].run();
                });
                if (off) t.setAlpha(0.3f);
                row.addView(t, weight(1));
            }
        };
        draw[0].run();
        show(c, "اختر التاريخ", body, extra, onExtra,
                () -> cb.on(sel.get(Calendar.YEAR), sel.get(Calendar.MONTH), sel.get(Calendar.DAY_OF_MONTH)));
    }

    static void time(Context c, int hour, int minute, String extra, Runnable onExtra, TimeCb cb) {
        int[] v = {hour, minute};
        LinearLayout body = column(c);
        Runnable[] draw = new Runnable[1];
        draw[0] = () -> {
            body.removeAllViews();
            TextView big = cell(c, String.format(Locale.US, "%02d:%02d", v[0], v[1]), false, null);
            big.setTextSize(32);
            body.addView(big);
            for (int part = 0; part < 2; part++) {
                final int p = part;
                body.addView(cell(c, p == 0 ? "الساعة" : "الدقيقة", false, null));
                LinearLayout row = null;
                for (int i = 0; i < (p == 0 ? 24 : 12); i++) {
                    if (i % 6 == 0) {
                        row = new LinearLayout(c);
                        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                        body.addView(row);
                    }
                    final int n = p == 0 ? i : i * 5;
                    row.addView(cell(c, String.format(Locale.US, "%02d", n), v[p] == n,
                            x -> { v[p] = n; draw[0].run(); }), weight(1));
                }
            }
        };
        draw[0].run();
        show(c, "اختر الوقت", body, extra, onExtra, () -> cb.on(v[0], v[1]));
    }

    private static void show(Context c, String title, View body, String extra, Runnable onExtra, Runnable ok) {
        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = column(c);
        int p = Ui.dp(c, 16);
        root.setPadding(p, p, p, p);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(round(c, R.color.surface, 24));
        root.addView(Ui.text(c, title, Ui.T.BODY, R.color.text_primary));
        ScrollView scroll = new ScrollView(c);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 1f));
        LinearLayout actions = new LinearLayout(c);
        actions.addView(cell(c, "تم", true, v -> { d.dismiss(); ok.run(); }), weight(2));
        if (extra != null) actions.addView(cell(c, extra, false, v -> { d.dismiss(); onExtra.run(); }), weight(1));
        actions.addView(cell(c, "إلغاء", false, v -> d.dismiss()), weight(1));
        root.addView(actions);
        d.setContentView(root);
        d.show();
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setLayout(-1, -2);
        w.setGravity(Gravity.BOTTOM);
    }

    private static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private static LinearLayout.LayoutParams weight(int w) {
        return new LinearLayout.LayoutParams(0, -2, w);
    }

    private static GradientDrawable round(Context c, int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(c.getColor(color));
        g.setCornerRadius(Ui.dp(c, radius));
        return g;
    }

    private static TextView cell(Context c, String s, boolean on, View.OnClickListener l) {
        TextView t = Ui.text(c, s, Ui.T.BODY, on ? R.color.on_accent : R.color.text_primary);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(c, 40));
        if (on) t.setBackground(round(c, R.color.accent, 20));
        if (l != null) t.setOnClickListener(l);
        return t;
    }
}
