package com.todo.app;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import java.util.ArrayList;
import java.util.List;

/** Notification channels and every notification the app posts. */
final class Notif {
    private Notif() {
    }

    static final String CH_DONE = "done", CH_DONE_QUIET = "done_quiet", CH_TIMER = "timer", CH_TASK = "task",
            CH_ALERT = "alert", CH_PLAN = "plan", CH_NAG = "nag", CH_NOISE = "noise";
    private static final String TAG_TIMER = "timer", TAG_DONE = "done", TAG_TASK = "task", TAG_ALERT = "alert",
            TAG_BLOCK = "block", TAG_NAG = "nag";
    private static final long[] BUZZ = {0, 450, 220, 450, 220, 700};

    static void init(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        Uri alarm = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (alarm == null) alarm = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        AudioAttributes aa = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        List<NotificationChannel> list = new ArrayList<>();

        NotificationChannel done = new NotificationChannel(CH_DONE, "نهاية الجلسة (بصوت)", NotificationManager.IMPORTANCE_HIGH);
        done.setSound(alarm, aa);
        done.enableVibration(true);
        done.setVibrationPattern(BUZZ);
        done.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        list.add(done);

        NotificationChannel quiet = new NotificationChannel(CH_DONE_QUIET, "نهاية الجلسة (صامت)", NotificationManager.IMPORTANCE_HIGH);
        quiet.setSound(null, null);
        quiet.enableVibration(true);
        quiet.setVibrationPattern(BUZZ);
        list.add(quiet);

        NotificationChannel timer = new NotificationChannel(CH_TIMER, "المؤقت الجاري", NotificationManager.IMPORTANCE_LOW);
        timer.setShowBadge(false);
        list.add(timer);

        list.add(new NotificationChannel(CH_TASK, "تذكير المهام", NotificationManager.IMPORTANCE_HIGH));

        NotificationChannel al = new NotificationChannel(CH_ALERT, "التنبيهات", NotificationManager.IMPORTANCE_HIGH);
        al.enableVibration(true);
        list.add(al);

        list.add(new NotificationChannel(CH_PLAN, "جلسات البرنامج", NotificationManager.IMPORTANCE_DEFAULT));

        NotificationChannel nag = new NotificationChannel(CH_NAG, "تنبيه الوضع الصارم", NotificationManager.IMPORTANCE_HIGH);
        nag.setSound(alarm, aa);
        nag.enableVibration(true);
        nag.setVibrationPattern(BUZZ);
        list.add(nag);

        NotificationChannel noise = new NotificationChannel(CH_NOISE, "أصوات التركيز", NotificationManager.IMPORTANCE_LOW);
        noise.setShowBadge(false);
        list.add(noise);
        nm.createNotificationChannels(list);
    }

    static PendingIntent receiverAction(Context c, String action, int id) {
        Intent i = new Intent(c, ReminderReceiver.class).setAction(action)
                .setData(Uri.parse("todo://act/" + action + "/" + id)).putExtra("id", id);
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static PendingIntent openTab(Context c, int tab) {
        Intent i = new Intent(c, MainActivity.class).setData(Uri.parse("todo://open/" + tab)).putExtra("tab", tab)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @SuppressLint("MissingPermission")
    private static void post(Context c, String tag, int id, Notification n) {
        try {
            NotificationManagerCompat.from(c).notify(tag, id, n);
        } catch (SecurityException ignored) {
        }
    }

    static void cancelTag(Context c, String tag, int id) {
        try {
            NotificationManagerCompat.from(c).cancel(tag, id);
        } catch (Exception ignored) {
        }
    }

    /** Ongoing notification of a running / paused session with a live countdown. */
    static void running(Context c) {
        int st = Pomo.state(c);
        if (st == Pomo.IDLE) {
            cancelRunning(c);
            return;
        }
        int mode = Pomo.mode(c);
        String title = mode == Pomo.FOCUS ? "جلسة تركيز" : "استراحة";
        String sub = Subject.name(c, Pomo.subject(c));
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_TIMER)
                .setSmallIcon(R.drawable.ic_timer)
                .setContentTitle(title)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setContentIntent(openTab(c, NavBar.TIMER));
        if (st == Pomo.RUNNING) {
            b.setUsesChronometer(true).setChronometerCountDown(true).setShowWhen(true).setWhen(Pomo.endAt(c));
            b.setContentText(sub.isEmpty() ? "ركّز.. الوقت عم يمشي" : sub);
            if (!Pomo.strict(c)) b.addAction(0, "إيقاف مؤقت", receiverAction(c, ReminderReceiver.A_PAUSE, 1));
        } else {
            b.setShowWhen(false);
            b.setContentText("متوقف · " + Fmt.clock(Pomo.remaining(c)));
            b.addAction(0, "متابعة", receiverAction(c, ReminderReceiver.A_RESUME, 1));
        }
        if (!Pomo.strict(c)) b.addAction(0, "إلغاء", receiverAction(c, ReminderReceiver.A_RESET, 1));
        post(c, TAG_TIMER, 1, b.build());
    }

    static void cancelRunning(Context c) {
        cancelTag(c, TAG_TIMER, 1);
    }

    /** Session over: loud when the sound switch is on. */
    static void done(Context c, int finishedMode, String message) {
        boolean sound = Store.b(c, "sound", true);
        String title = finishedMode == Pomo.FOCUS ? "خلصت الجلسة! برافو عليك" : "خلصت الاستراحة";
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, sound ? CH_DONE : CH_DONE_QUIET)
                .setSmallIcon(R.drawable.ic_timer)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openTab(c, NavBar.TIMER));
        if (Build.VERSION.SDK_INT < 26) {
            b.setVibrate(BUZZ);
            if (sound) b.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
        }
        post(c, TAG_DONE, 1, b.build());
    }

    static void cancelDone(Context c) {
        cancelTag(c, TAG_DONE, 1);
    }

    static void task(Context c, Task t) {
        String text = t.notes.isEmpty() ? t.dueLabel(c) : t.notes;
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_TASK)
                .setSmallIcon(R.drawable.ic_check_circle)
                .setContentTitle(t.title)
                .setContentText(text)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openTab(c, NavBar.TASKS))
                .addAction(0, "تمت", receiverAction(c, ReminderReceiver.A_TASK_DONE, t.id));
        post(c, TAG_TASK, t.id, b.build());
    }

    static void cancelTask(Context c, int id) {
        cancelTag(c, TAG_TASK, id);
    }

    static void alert(Context c, AlertItem a) {
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_ALERT)
                .setSmallIcon(R.drawable.ic_bell)
                .setContentTitle(a.title.isEmpty() ? "تنبيه" : a.title)
                .setContentText(a.when(c))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(openTab(c, NavBar.ALERTS))
                .addAction(0, "غفوة ١٠ د", receiverAction(c, ReminderReceiver.A_ALERT_SNOOZE, a.id))
                .addAction(0, "تمام", receiverAction(c, ReminderReceiver.A_ALERT_DONE, a.id));
        post(c, TAG_ALERT, a.id, b.build());
    }

    static void cancelAlert(Context c, int id) {
        cancelTag(c, TAG_ALERT, id);
    }

    /** "Your study block starts soon". */
    static void block(Context c, Block bl) {
        int lead = Store.i(c, "p_lead", 10);
        String what = bl.type == Block.LECTURE ? "محاضرة" : bl.type == Block.REVIEW ? "مراجعة" : "جلسة دراسة";
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_PLAN)
                .setSmallIcon(R.drawable.ic_calendar)
                .setContentTitle(what + " " + bl.title(c))
                .setContentText(Fmt.n(c, "بتبدأ بعد " + lead + " دقيقة · " + bl.range(c)))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(openTab(c, NavBar.PLAN));
        post(c, TAG_BLOCK, bl.id, b.build());
    }

    /** Strict mode: the student left the app during a session. */
    static void nag(Context c) {
        PendingIntent strict = PendingIntent.getActivity(c, 7,
                new Intent(c, StrictActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_NAG)
                .setSmallIcon(R.drawable.ic_lock)
                .setContentTitle("ارجع للدراسة!")
                .setContentText(Phrases.random(Phrases.SCOLD, null))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setOnlyAlertOnce(false)
                .setAutoCancel(true)
                .setContentIntent(strict)
                .setFullScreenIntent(strict, true);
        post(c, TAG_NAG, 1, b.build());
    }

    static void cancelNag(Context c) {
        cancelTag(c, TAG_NAG, 1);
    }
}
