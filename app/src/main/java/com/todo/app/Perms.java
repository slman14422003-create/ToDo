package com.todo.app;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import androidx.core.app.NotificationManagerCompat;

/** Every special permission the app can use: its state and the system screen that grants it. */
final class Perms {
    private Perms() {
    }

    static final int NOTIF = 0, EXACT = 1, LOCK = 2, OVERLAY = 3, BATTERY = 4, DND = 5, INSTALL = 6;
    static final int COUNT = 7;

    static boolean ok(Context c, int k) {
        try {
            switch (k) {
                case NOTIF:
                    return NotificationManagerCompat.from(c).areNotificationsEnabled();
                case EXACT:
                    if (Build.VERSION.SDK_INT < 31) return true;
                    return c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
                case LOCK:
                    if (Build.VERSION.SDK_INT < 34) return true;
                    return c.getSystemService(NotificationManager.class).canUseFullScreenIntent();
                case OVERLAY:
                    return Settings.canDrawOverlays(c);
                case BATTERY:
                    return c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName());
                case DND:
                    return c.getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted();
                case INSTALL:
                    return c.getPackageManager().canRequestPackageInstalls();
                default:
                    return false;
            }
        } catch (Throwable t) {
            return false;
        }
    }

    static int granted(Context c) {
        int n = 0;
        for (int i = 0; i < COUNT; i++) if (ok(c, i)) n++;
        return n;
    }

    static void open(Context c, int k) {
        String pkg = c.getPackageName();
        Uri uri = Uri.parse("package:" + pkg);
        Intent i;
        switch (k) {
            case NOTIF:
                i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg);
                break;
            case EXACT:
                if (Build.VERSION.SDK_INT < 31) {
                    Ui.toast(c, "مفعّلة تلقائياً على جهازك");
                    return;
                }
                i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, uri);
                break;
            case LOCK:
                if (Build.VERSION.SDK_INT < 34) {
                    Ui.toast(c, "مفعّل تلقائياً على جهازك");
                    return;
                }
                i = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, uri);
                break;
            case OVERLAY:
                i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, uri);
                break;
            case BATTERY:
                i = ok(c, BATTERY)
                        ? new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        : new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, uri);
                break;
            case DND:
                i = new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
                break;
            case INSTALL:
                i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, uri);
                break;
            default:
                return;
        }
        if (!(c instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i);
        } catch (Throwable t) {
            try {
                Intent d = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri);
                if (!(c instanceof Activity)) d.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(d);
            } catch (Throwable t2) {
                Ui.toast(c, "ما قدرت أفتح الإعدادات");
            }
        }
    }
}
