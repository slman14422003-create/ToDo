package com.todo.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

/** Strict mode: a floating "back to study" pill drawn over other apps while the student is away from the session. */
final class Overlay {
    private Overlay() {
    }

    static final String K_ON = "overlay_on";
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static TextView view;
    private static Context app;

    private static final Runnable TICK = new Runnable() {
        @Override
        public void run() {
            if (view == null || app == null) return;
            if (Pomo.state(app) != Pomo.RUNNING || !Pomo.strict(app)) {
                hide();
                return;
            }
            String clock = Fmt.clock(Pomo.remaining(app));
            if (clock.startsWith("00:")) clock = clock.substring(3);
            view.setText(Fmt.n(app, "ارجع للدراسة  " + clock));
            H.postDelayed(this, 1000);
        }
    };

    static boolean allowed(Context c) {
        return Store.b(c, K_ON, true) && Settings.canDrawOverlays(c);
    }

    static void show(Context c) {
        try {
            if (view != null || !allowed(c)) return;
            app = c.getApplicationContext();
            final TextView t = new TextView(app);
            t.setTextSize(16);
            t.setTextColor(0xFFFFFFFF);
            t.setTypeface(Ui.medium());
            t.setGravity(Gravity.CENTER);
            t.setBackground(Ui.rect(0xF2FF3B30, Ui.dpf(app, 100)));
            t.setPadding(Ui.dp(app, 20), Ui.dp(app, 12), Ui.dp(app, 20), Ui.dp(app, 12));
            t.setElevation(Ui.dp(app, 8));
            t.setOnClickListener((View v) -> {
                hide();
                app.startActivity(new Intent(app, StrictActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            });
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.y = Ui.dp(app, 64);
            app.getSystemService(WindowManager.class).addView(t, lp);
            view = t;
            H.removeCallbacks(TICK);
            H.post(TICK);
        } catch (Throwable ignored) {
            view = null;
        }
    }

    static void hide() {
        H.removeCallbacks(TICK);
        try {
            if (view != null && app != null) app.getSystemService(WindowManager.class).removeView(view);
        } catch (Throwable ignored) {
        }
        view = null;
    }
}
