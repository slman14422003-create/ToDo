package com.todo.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Books every alarm again after a reboot, an app update or a clock / time-zone change. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        try {
            Sched.rescheduleAll(c);
        } catch (Throwable ignored) {
        }
        try {
            Backup.autoIfDue(c);
        } catch (Throwable ignored) {
        }
    }
}
