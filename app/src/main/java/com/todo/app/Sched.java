package com.todo.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

import java.util.Calendar;

/** AlarmManager wrapper. Every scheduled item is identified by (kind, id) through the intent data. */
final class Sched {
    private Sched() {
    }

    static final String ACTION_FIRE = "app.todo.action.FIRE";
    static final String K_POMO = "pomo", K_TASK = "task", K_ALERT = "alert", K_BLOCK = "block", K_NAG = "nag", K_SNOOZE = "snooze",
            K_BSTART = "bstart", K_BEND = "bend", K_SUMMARY = "summary", K_WEEKLY = "weekly", K_STREAK = "streak", K_BACKUP = "backup";

    /** Evening hour (minutes of day) of the streak warning and weekday / minute of the weekly report. */
    static final int STREAK_AT = 21 * 60, WEEKLY_AT = 19 * 60, WEEKLY_DAY = Calendar.FRIDAY, BACKUP_AT = 3 * 60 + 30;

    /** Periodic digests and the folder backup are handled by WeeklyReportReceiver, everything else by ReminderReceiver. */
    private static Class<?> target(String kind) {
        switch (kind) {
            case K_SUMMARY:
            case K_WEEKLY:
            case K_STREAK:
            case K_BACKUP:
                return WeeklyReportReceiver.class;
            default:
                return ReminderReceiver.class;
        }
    }

    private static AlarmManager am(Context c) {
        return (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    }

    private static PendingIntent fire(Context c, String kind, int id, int flags) {
        Intent i = new Intent(c, target(kind)).setAction(ACTION_FIRE)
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
        Task.catchUp(c);
        AlertItem.scheduleAll(c);
        Block.scheduleAll(c);
        scheduleSummary(c);
        scheduleReports(c);
        scheduleBackup(c);
    }

    /** Next time the clock shows {@code minuteOfDay} (on {@code dow}, or any day when dow is 0), strictly after now. */
    static long nextDaily(int minuteOfDay, int dow) {
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        for (int off = 0; off < 9; off++) {
            cal.setTimeInMillis(now);
            cal.add(Calendar.DAY_OF_MONTH, off);
            if (dow != 0 && cal.get(Calendar.DAY_OF_WEEK) != dow) continue;
            cal.set(Calendar.HOUR_OF_DAY, minuteOfDay / 60);
            cal.set(Calendar.MINUTE, minuteOfDay % 60);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            if (cal.getTimeInMillis() > now) return cal.getTimeInMillis();
        }
        return 0;
    }

    /** The morning summary ("p_summary_time" = minutes of day, -1 = off). */
    static void scheduleSummary(Context c) {
        cancel(c, K_SUMMARY, 0);
        int t = Store.i(c, "p_summary_time", -1);
        if (t < 0 || t >= 24 * 60) return;
        long at = nextDaily(t, 0);
        if (at > 0) exact(c, at, K_SUMMARY, 0);
    }

    static void scheduleWeekly(Context c) {
        cancel(c, K_WEEKLY, 0);
        if (!Store.b(c, "n_weekly", true)) return;
        long at = nextDaily(WEEKLY_AT, WEEKLY_DAY);
        if (at > 0) exact(c, at, K_WEEKLY, 0);
    }

    static void scheduleStreak(Context c) {
        cancel(c, K_STREAK, 0);
        if (!Store.b(c, "n_streak", true)) return;
        long at = nextDaily(STREAK_AT, 0);
        if (at > 0) exact(c, at, K_STREAK, 0);
    }

    static void scheduleReports(Context c) {
        scheduleWeekly(c);
        scheduleStreak(c);
    }

    /** Daily check that copies the data to the chosen folder when it is due. */
    static void scheduleBackup(Context c) {
        cancel(c, K_BACKUP, 0);
        if (!Backup.autoOn(c)) return;
        long at = nextDaily(BACKUP_AT, 0);
        if (at > 0) exact(c, at, K_BACKUP, 0);
    }
}
