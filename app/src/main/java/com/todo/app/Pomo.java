package com.todo.app;

import android.content.Context;

/**
 * The timer engine. The whole state lives in Store so the screen, the strict mode, the notification buttons and the
 * alarm receiver all see the same session. Time is wall-clock based: the alarm fires even when the app is closed.
 */
final class Pomo {
    private Pomo() {
    }

    static final int IDLE = 0, RUNNING = 1, PAUSED = 2;
    static final int FOCUS = 0, SHORT = 1, LONG = 2;
    static final String[] MODES = {"تركيز", "استراحة قصيرة", "استراحة طويلة"};

    static int state(Context c) {
        return Store.i(c, "t_state", IDLE);
    }

    static int mode(Context c) {
        return Store.i(c, "t_mode", FOCUS);
    }

    static boolean strict(Context c) {
        return Store.b(c, "t_strict", false) && state(c) != IDLE;
    }

    static int subject(Context c) {
        return Store.i(c, "t_subject", 0);
    }

    static int task(Context c) {
        return Store.i(c, "t_task", 0);
    }

    static int distractions(Context c) {
        return Store.i(c, "t_dist", 0);
    }

    static long endAt(Context c) {
        return Store.l(c, "t_end", 0);
    }

    static long defaultMs(Context c, int mode) {
        int m = mode == FOCUS ? Store.i(c, "focus_min", 25) : mode == SHORT ? Store.i(c, "short_min", 5) : Store.i(c, "long_min", 15);
        return Math.max(1, m) * 60000L;
    }

    static long total(Context c) {
        long t = Store.l(c, "t_total", 0);
        return t > 0 ? t : defaultMs(c, mode(c));
    }

    static long remaining(Context c) {
        int s = state(c);
        if (s == RUNNING) return Math.max(0, Store.l(c, "t_end", 0) - System.currentTimeMillis());
        if (s == PAUSED) return Math.max(0, Store.l(c, "t_rem", total(c)));
        return total(c);
    }

    /** 0 at the start of the session, 1 when it is over. */
    static float progress(Context c) {
        long t = total(c);
        if (t <= 0) return 0f;
        float p = 1f - remaining(c) / (float) t;
        return Math.max(0f, Math.min(1f, p));
    }

    static void setSubject(Context c, int id) {
        Store.putI(c, "t_subject", id);
        if (state(c) != IDLE) Notif.running(c);
        Bus.changed();
    }

    /** Links the next session to a task (and its subject). */
    static void setTask(Context c, int taskId, int subjectId) {
        Store.putI(c, "t_task", taskId);
        if (subjectId > 0) Store.putI(c, "t_subject", subjectId);
        if (state(c) != IDLE) Notif.running(c);
        Bus.changed();
    }

    /** Switching mode drops whatever session is going on. */
    static synchronized void setMode(Context c, int mode) {
        stopAll(c);
        Store.putI(c, "t_mode", mode);
        Store.putL(c, "t_total", defaultMs(c, mode));
        Bus.changed();
    }

    /** Forgets a custom duration: the session length goes back to the default of the current mode. */
    static void restoreDefault(Context c) {
        Store.putL(c, "t_total", 0);
        Bus.changed();
    }

    static void setTotal(Context c, long ms) {
        if (state(c) != IDLE || ms < 60000L) return;
        Store.putL(c, "t_total", ms);
        Bus.changed();
    }

    static synchronized void start(Context c, boolean strict) {
        int s = state(c);
        if (s == RUNNING) return;
        long rem = remaining(c);
        if (rem <= 0) rem = total(c);
        long end = System.currentTimeMillis() + rem;
        if (s == IDLE) {
            Store.putI(c, "t_dist", 0);
            Store.putB(c, "t_strict", strict && mode(c) == FOCUS);
        }
        Store.putI(c, "t_state", RUNNING);
        Store.putL(c, "t_end", end);
        Sched.exact(c, end, Sched.K_POMO, 1);
        Notif.cancelDone(c);
        Notif.running(c);
        if (mode(c) == FOCUS) Dnd.engage(c);
        Bus.changed();
    }

    static synchronized void pause(Context c) {
        if (state(c) != RUNNING || strict(c)) return;
        Store.putL(c, "t_rem", remaining(c));
        Store.putI(c, "t_state", PAUSED);
        Sched.cancel(c, Sched.K_POMO, 1);
        Dnd.release(c);
        Notif.running(c);
        Bus.changed();
    }

    static synchronized void reset(Context c) {
        stopAll(c);
        Bus.changed();
    }

    /** Drops the current session (nothing is logged) and moves to the next mode: focus -> short break -> focus. */
    static synchronized void skip(Context c) {
        if (strict(c)) return;
        int next = mode(c) == FOCUS ? SHORT : FOCUS;
        stopAll(c);
        Notif.cancelDone(c);
        Store.putI(c, "t_mode", next);
        Store.putL(c, "t_total", defaultMs(c, next));
        Bus.changed();
    }

    private static void stopAll(Context c) {
        Sched.cancel(c, Sched.K_POMO, 1);
        Sched.cancel(c, Sched.K_NAG, 1);
        Notif.cancelRunning(c);
        Notif.cancelNag(c);
        Dnd.release(c);
        Store.putI(c, "t_state", IDLE);
        Store.putB(c, "t_strict", false);
        Store.putI(c, "t_dist", 0);
        Store.putL(c, "t_total", defaultMs(c, mode(c)) == total(c) ? 0 : total(c));
    }

    static void addDistraction(Context c) {
        Store.putI(c, "t_dist", distractions(c) + 1);
    }

    /** Called by the screen every frame and by the alarm; only the first caller really finishes the session. */
    static synchronized boolean complete(Context c) {
        if (state(c) != RUNNING) return false;
        if (Store.l(c, "t_end", 0) - System.currentTimeMillis() > 1000) return false;
        int mode = mode(c);
        long total = total(c);
        boolean strict = Store.b(c, "t_strict", false);
        int dist = distractions(c);
        int subject = subject(c);
        int task = task(c);

        Sched.cancel(c, Sched.K_POMO, 1);
        Sched.cancel(c, Sched.K_NAG, 1);
        Notif.cancelNag(c);
        Notif.cancelRunning(c);
        Dnd.release(c);

        String msg;
        if (mode == FOCUS) {
            int min = (int) Math.round(total / 60000.0);
            StudyLog.add(c, subject, min, strict, dist);
            if (task > 0) Task.addSpent(c, task);
            msg = Phrases.random(Phrases.DONE, null);
        } else {
            msg = Phrases.random(Phrases.BREAK_END, null);
        }
        Notif.done(c, mode, msg);
        if (Store.b(c, "noise_stop", true)) NoiseService.stop(c);

        int next = mode;
        if (Store.b(c, "auto_cycle", true)) {
            if (mode == FOCUS) {
                int n = Store.i(c, "t_cycle", 0) + 1;
                if (n >= 4) {
                    n = 0;
                    next = LONG;
                } else {
                    next = SHORT;
                }
                Store.putI(c, "t_cycle", n);
            } else {
                next = FOCUS;
            }
        }
        Store.putI(c, "t_state", IDLE);
        Store.putB(c, "t_strict", false);
        Store.putI(c, "t_mode", next);
        Store.putL(c, "t_total", defaultMs(c, next));
        Store.putB(c, "t_finished", true);
        if (Store.b(c, "auto_start", false)) start(c, false);
        Bus.changed();
        return true;
    }

    /** True once after a session finished while the screen was closed (the screen shows a small celebration). */
    static boolean takeFinished(Context c) {
        if (!Store.b(c, "t_finished", false)) return false;
        Store.putB(c, "t_finished", false);
        return true;
    }

    /** After a reboot / update / time change. */
    static synchronized void restore(Context c) {
        TimerWidget.refresh(c);
        int s = state(c);
        if (s == RUNNING) {
            long end = Store.l(c, "t_end", 0);
            if (end <= System.currentTimeMillis() + 1000) complete(c);
            else {
                Sched.exact(c, end, Sched.K_POMO, 1);
                Notif.running(c);
                if (mode(c) == FOCUS) Dnd.engage(c);
            }
        } else if (s == PAUSED) {
            Notif.running(c);
            Dnd.release(c);
        } else {
            Dnd.release(c);
        }
    }
}
