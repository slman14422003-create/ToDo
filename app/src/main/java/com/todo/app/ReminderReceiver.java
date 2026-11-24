package com.todo.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** Every alarm and every notification button ends up here. */
public class ReminderReceiver extends BroadcastReceiver {
    static final String A_PAUSE = "app.todo.action.PAUSE", A_RESUME = "app.todo.action.RESUME", A_RESET = "app.todo.action.RESET",
            A_TASK_DONE = "app.todo.action.TASK_DONE", A_ALERT_SNOOZE = "app.todo.action.ALERT_SNOOZE", A_ALERT_DONE = "app.todo.action.ALERT_DONE", A_SKIP = "app.todo.action.SKIP";

    @Override
    public void onReceive(Context c, Intent in) {
        try {
            handle(c, in);
        } catch (Throwable ignored) {
        }
    }

    private void handle(Context c, Intent in) {
        String a = in.getAction();
        if (a == null) return;
        int id = in.getIntExtra("id", 0);
        switch (a) {
            case Sched.ACTION_FIRE:
                fire(c, in.getStringExtra("kind"), id);
                break;
            case A_PAUSE:
                Pomo.pause(c);
                break;
            case A_RESUME:
                Pomo.start(c, false);
                break;
            case A_RESET:
                Pomo.reset(c);
                break;
            case A_SKIP:
                Pomo.skip(c);
                break;
            case A_TASK_DONE:
                Task.setDone(c, id, true);
                break;
            case A_ALERT_DONE:
                Notif.cancelAlert(c, id);
                break;
            case A_ALERT_SNOOZE:
                Notif.cancelAlert(c, id);
                Sched.exact(c, System.currentTimeMillis() + 10 * 60000L, Sched.K_SNOOZE, id);
                break;
            default:
                break;
        }
    }

    private void fire(Context c, String kind, int id) {
        if (kind == null) return;
        switch (kind) {
            case Sched.K_POMO:
                Pomo.complete(c);
                break;
            case Sched.K_TASK: {
                Task t = Task.get(c, id);
                if (t != null && !t.done) {
                    Store.putL(c, "tn_" + id, t.remindAt());
                    Notif.task(c, t);
                }
                break;
            }
            case Sched.K_ALERT: {
                AlertItem x = AlertItem.get(c, id);
                if (x != null && x.enabled) {
                    Notif.alert(c, x);
                    AlertItem.afterFire(c, x);
                }
                break;
            }
            case Sched.K_SNOOZE: {
                AlertItem x = AlertItem.get(c, id);
                if (x != null) Notif.alert(c, x);
                break;
            }
            case Sched.K_BLOCK: {
                Block b = Block.get(c, id);
                if (b != null) {
                    Notif.block(c, b);
                    Block.schedule(c, b);
                }
                break;
            }
            case Sched.K_BSTART: {
                Block b = Block.get(c, id);
                if (b != null && (b.type == Block.STUDY || b.type == Block.REVIEW)) Dnd.engageBlock(c);
                if (b != null) Block.schedule(c, b);
                break;
            }
            case Sched.K_BEND: {
                Block b = Block.get(c, id);
                Dnd.releaseBlock(c);
                if (b != null) Block.schedule(c, b);
                break;
            }
            case Sched.K_NAG:
                if (Pomo.state(c) == Pomo.RUNNING && Pomo.strict(c)) {
                    Notif.nag(c);
                    Sched.exact(c, System.currentTimeMillis() + 25000L, Sched.K_NAG, 1);
                }
                break;
            default:
                break;
        }
    }
}
