package com.todo.app;

import android.app.NotificationManager;
import android.content.Context;

/**
 * "Do not disturb" during a focus session. The previous filter is remembered and put back when the session ends,
 * pauses or is cancelled; alarms (including the end-of-session sound) still ring.
 */
final class Dnd {
    private Dnd() {
    }

    static final String K_ON = "dnd_focus", K_PREV = "dnd_prev", K_BLOCK = "dnd_block";

    private static NotificationManager nm(Context c) {
        return c.getSystemService(NotificationManager.class);
    }

    static boolean granted(Context c) {
        try {
            return nm(c).isNotificationPolicyAccessGranted();
        } catch (Throwable t) {
            return false;
        }
    }

    static void engage(Context c) {
        apply(c, K_ON);
    }

    /** A study or review block of the plan has started (switch "dnd_block"). */
    static void engageBlock(Context c) {
        apply(c, K_BLOCK);
    }

    /** A plan block ended: put the filter back unless a focus session that asked for do-not-disturb is still running. */
    static void releaseBlock(Context c) {
        if (Store.b(c, K_ON, false) && Pomo.state(c) == Pomo.RUNNING && Pomo.mode(c) == Pomo.FOCUS) return;
        release(c);
    }

    private static void apply(Context c, String key) {
        try {
            if (!Store.b(c, key, false) || !granted(c)) return;
            NotificationManager n = nm(c);
            if (Store.i(c, K_PREV, -1) == -1) {
                int cur = n.getCurrentInterruptionFilter();
                if (cur == NotificationManager.INTERRUPTION_FILTER_ALARMS || cur == NotificationManager.INTERRUPTION_FILTER_NONE) return;
                Store.putI(c, K_PREV, cur == NotificationManager.INTERRUPTION_FILTER_UNKNOWN ? NotificationManager.INTERRUPTION_FILTER_ALL : cur);
            }
            n.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS);
        } catch (Throwable ignored) {
        }
    }

    static void release(Context c) {
        try {
            int prev = Store.i(c, K_PREV, -1);
            if (prev == -1) return;
            Store.putI(c, K_PREV, -1);
            NotificationManager n = nm(c);
            if (granted(c) && n.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_ALARMS) {
                n.setInterruptionFilter(prev);
            }
        } catch (Throwable ignored) {
        }
    }
}
