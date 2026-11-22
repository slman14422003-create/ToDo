package com.todo.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

/** Plain screen that shows the last startup error so it can be copied and sent. Uses no app helpers on purpose. */
public class CrashActivity extends Activity {
    static final String FILE = "last_crash.txt";
    private static final String EXTRA = "trace";

    static String describe(Context c, Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        String ver = "";
        try {
            ver = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Throwable ignored) {
        }
        return "app " + ver + " | android " + Build.VERSION.SDK_INT + " | " + Build.MANUFACTURER + " " + Build.MODEL + "\n\n" + sw;
    }

    /** Stores the error so the next launch can show it, even when the process dies right after. */
    static void save(Context c, Throwable t) {
        try (FileOutputStream o = new FileOutputStream(new File(c.getFilesDir(), FILE))) {
            o.write(describe(c, t).getBytes("UTF-8"));
        } catch (Throwable ignored) {
        }
    }

    static void show(Context c, String trace) {
        try {
            Intent i = new Intent(c, CrashActivity.class).putExtra(EXTRA, trace).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    /** Shows (once) the error that stopped the app on the previous run. */
    static void showPending(Context c) {
        File f = new File(c.getFilesDir(), FILE);
        if (!f.isFile()) return;
        String s = "";
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) Math.min(f.length(), 20000)];
            int n = in.read(b);
            s = new String(b, 0, Math.max(0, n), "UTF-8");
        } catch (Throwable ignored) {
        }
        f.delete();
        if (!s.isEmpty()) show(c, s);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final String trace = getIntent() == null || getIntent().getStringExtra(EXTRA) == null ? "" : getIntent().getStringExtra(EXTRA);
        float d = getResources().getDisplayMetrics().density;
        int p = (int) (16 * d);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setPadding(p, p * 2, p, p);
        TextView title = new TextView(this);
        title.setText("صار خطأ بالتطبيق");
        title.setTextSize(20);
        title.setTextColor(Color.BLACK);
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));
        TextView hint = new TextView(this);
        hint.setText("اضغط «نسخ» وابعت النص للمطوّر.");
        hint.setTextColor(0xFF555555);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, p / 2, 0, p / 2);
        root.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        ScrollView sv = new ScrollView(this);
        TextView body = new TextView(this);
        body.setText(trace);
        body.setTextSize(11);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextColor(Color.BLACK);
        body.setTextIsSelectable(true);
        body.setLayoutDirection(LinearLayout.LAYOUT_DIRECTION_LTR);
        sv.addView(body, new ViewGroup.LayoutParams(-1, -2));
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        Button copy = new Button(this);
        copy.setText("نسخ");
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("crash", trace));
            copy.setText("تم النسخ");
        });
        root.addView(copy, new LinearLayout.LayoutParams(-1, (int) (52 * d)));
        Button share = new Button(this);
        share.setText("مشاركة");
        share.setOnClickListener(v -> startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, trace), null)));
        root.addView(share, new LinearLayout.LayoutParams(-1, (int) (52 * d)));
        Button close = new Button(this);
        close.setText("إغلاق");
        close.setOnClickListener(v -> finish());
        root.addView(close, new LinearLayout.LayoutParams(-1, (int) (52 * d)));
        setContentView(root);
    }
}
