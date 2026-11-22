package com.todo.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Fires the periodic digests: morning summary, weekly report, evening streak warning and the folder backup. */
public class WeeklyReportReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        try {
            handle(c, in);
        } catch (Throwable ignored) {
        }
    }

    private void handle(Context c, Intent in) {
        String kind = in.getStringExtra("kind");
        if (kind == null) return;
        switch (kind) {
            case Sched.K_SUMMARY:
                Notif.summary(c);
                Sched.scheduleSummary(c);
                break;
            case Sched.K_WEEKLY:
                if (Store.b(c, "n_weekly", true)) Notif.weekly(c);
                Sched.scheduleWeekly(c);
                break;
            case Sched.K_STREAK:
                if (Store.b(c, "n_streak", true) && StudyLog.streak(c) > 0 && StudyLog.todayMinutes(c) == 0) Notif.streakWarning(c);
                Sched.scheduleStreak(c);
                break;
            case Sched.K_BACKUP:
                Backup.autoIfDue(c);
                Sched.scheduleBackup(c);
                break;
            default:
                break;
        }
    }
}
