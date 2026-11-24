package com.todo.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;

/** Result of the update install session: asks the user to confirm, or leaves a short message for the update screen. */
public class InstallReceiver extends BroadcastReceiver {
    static final String ACTION = "app.todo.action.INSTALL_RESULT";

    @SuppressWarnings("deprecation")
    @Override
    public void onReceive(Context c, Intent in) {
        try {
            int status = in.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = Build.VERSION.SDK_INT >= 33
                        ? in.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class)
                        : (Intent) in.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        c.startActivity(confirm);
                    } catch (Throwable t) {
                        Store.putS(c, Updater.K_MSG, "افتح شاشة التحديث وجرّب التثبيت مرة ثانية");
                        Bus.changed();
                    }
                }
                return;
            }
            String raw = in.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            if (raw == null) raw = "";
            String msg;
            switch (status) {
                case PackageInstaller.STATUS_SUCCESS:
                    msg = "";
                    break;
                case PackageInstaller.STATUS_FAILURE_ABORTED:
                    msg = "انلغى التثبيت";
                    break;
                case PackageInstaller.STATUS_FAILURE_CONFLICT:
                case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE:
                    msg = "التحديث موقّع بمفتاح مختلف. خذ نسخة احتياطية من المزيد، احذف التطبيق، ثم ثبّت الإصدار الجديد";
                    break;
                case PackageInstaller.STATUS_FAILURE_STORAGE:
                    msg = "المساحة ما بتكفي للتثبيت";
                    break;
                case PackageInstaller.STATUS_FAILURE_BLOCKED:
                    msg = "النظام منع التثبيت";
                    break;
                default:
                    msg = "فشل التثبيت";
                    break;
            }
            if (status != PackageInstaller.STATUS_SUCCESS && status != PackageInstaller.STATUS_FAILURE_ABORTED) {
                if (raw.contains("VERSION_DOWNGRADE")) {
                    msg = "رقم نسخة التحديث أقدم من المثبّتة";
                } else if (raw.contains("UPDATE_INCOMPATIBLE") || raw.contains("SIGNATURE")) {
                    msg = "التحديث موقّع بمفتاح مختلف. خذ نسخة احتياطية من المزيد، احذف التطبيق، ثم ثبّت الإصدار الجديد";
                } else if (raw.contains("OLDER_SDK") || raw.contains("NEWER_SDK")) {
                    msg = "إصدار أندرويد ما بيناسب هالتحديث";
                } else if (!raw.isEmpty()) {
                    msg = msg + ": " + raw;
                }
            }
            Store.putS(c, Updater.K_MSG, msg);
            Bus.changed();
        } catch (Throwable ignored) {
        }
    }
}
