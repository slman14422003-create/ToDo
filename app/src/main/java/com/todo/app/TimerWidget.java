package com.todo.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;

/** Home-screen timer: remaining time, the linked task or subject and a start / pause button. */
public class TimerWidget extends AppWidgetProvider {
    static final String A_TOGGLE = "app.todo.action.WIDGET_TOGGLE";

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        try {
            push(c, m, ids);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onReceive(Context c, Intent in) {
        try {
            if (in != null && A_TOGGLE.equals(in.getAction())) {
                toggle(c);
                return;
            }
            super.onReceive(c, in);
        } catch (Throwable ignored) {
        }
    }

    private static void toggle(Context c) {
        int st = Pomo.state(c);
        if (st == Pomo.RUNNING) {
            if (Pomo.strict(c)) return;
            Pomo.pause(c);
        } else {
            Pomo.start(c, false);
        }
        refresh(c);
    }

    /** Redraws every placed widget; cheap when none is placed. */
    static void refresh(Context c) {
        try {
            Context a = c.getApplicationContext();
            AppWidgetManager m = AppWidgetManager.getInstance(a);
            int[] ids = m.getAppWidgetIds(new ComponentName(a, TimerWidget.class));
            if (ids == null || ids.length == 0) return;
            push(a, m, ids);
        } catch (Throwable ignored) {
        }
    }

    private static void push(Context c, AppWidgetManager m, int[] ids) {
        RemoteViews rv = build(c);
        for (int id : ids) m.updateAppWidget(id, rv);
    }

    private static RemoteViews build(Context c) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.timer_widget);
        int st = Pomo.state(c);
        long rem = Pomo.remaining(c);
        if (st == Pomo.RUNNING) {
            rv.setViewVisibility(R.id.widget_time, View.GONE);
            rv.setViewVisibility(R.id.widget_chrono, View.VISIBLE);
            rv.setChronometerCountDown(R.id.widget_chrono, true);
            rv.setChronometer(R.id.widget_chrono, SystemClock.elapsedRealtime() + rem, null, true);
        } else {
            rv.setViewVisibility(R.id.widget_chrono, View.GONE);
            rv.setViewVisibility(R.id.widget_time, View.VISIBLE);
            rv.setTextViewText(R.id.widget_time, Fmt.n(c, Fmt.clock(rem)));
        }
        rv.setTextViewText(R.id.widget_task, label(c));
        rv.setImageViewResource(R.id.widget_toggle, st == Pomo.RUNNING ? R.drawable.ic_pause_fill : R.drawable.ic_play_fill);
        rv.setContentDescription(R.id.widget_toggle, c.getString(st == Pomo.RUNNING ? R.string.cd_pause : R.string.cd_play));
        Intent in = new Intent(c, TimerWidget.class).setAction(A_TOGGLE);
        rv.setOnClickPendingIntent(R.id.widget_toggle,
                PendingIntent.getBroadcast(c, 21, in, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        rv.setOnClickPendingIntent(R.id.widget_root, Notif.openTab(c, NavBar.TIMER));
        return rv;
    }

    private static String label(Context c) {
        int tid = Pomo.task(c);
        if (tid > 0) {
            Task t = Task.get(c, tid);
            if (t != null && !t.title.isEmpty()) return t.title;
        }
        String s = Subject.name(c, Pomo.subject(c));
        if (!s.isEmpty()) return s;
        return Pomo.MODES[Math.max(0, Math.min(2, Pomo.mode(c)))];
    }
}
