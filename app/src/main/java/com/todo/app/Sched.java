package com.todo.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

/** AlarmManager wrapper. Every scheduled item is identified by (kind, id) through the intent data. */
final class Sched {
    private Sched() {
    }

    static final String ACTION_FIRE = "app.todo.action.FIRE";
    static final String K_POMO = "pomo", K_TASK = "task", K_ALERT = "alert", K_BLOCK = "block", K_NAG = "nag", K_SNOOZE = "snooze";

    private static AlarmManager am(Context c) {
        return (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    }

    private static PendingIntent fire(Context c, String kind, int id, int flags) {
        Intent i = new Intent(c, ReminderReceiver.class).setAction(ACTION_FIRE)
                .setData(Uri.parse("todo://" + kind + "/" + id))
                .putExtra("kind", kind).putExtra("id", id);
        return PendingIntent.getBroadcast(c, 0, i, flags | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Exact trigger (falls back to inexact when exact alarms are refused). */
    static void exact(Context c, long at, String kind, int id) {
        AlarmManager am = am(c);
        if (am == null) return;
        PendingIntent pi = fire(c, kind, id, PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    static void cancel(Context c, String kind, int id) {
        AlarmManager am = am(c);
        PendingIntent pi = fire(c, kind, id, PendingIntent.FLAG_NO_CREATE);
        if (pi != null) {
            if (am != null) am.cancel(pi);
            pi.cancel();
        }
    }

    /** After a reboot, an update or a time change: book everything again. */
    static void rescheduleAll(Context c) {
        Pomo.restore(c);
        Task.scheduleAll(c);
        AlertItem.scheduleAll(c);
        Block.scheduleAll(c);
    }
}
