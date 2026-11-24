package com.todo.app;

import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

/** Tiny in-process change bus: repositories call changed(), open screens refresh themselves. */
final class Bus {
    private Bus() {
    }

    static final int SUBJECTS = 1, BLOCKS = 2, EXAMS = 4, TASKS = 8, ALL = 15;

    private static final List<Runnable> LISTENERS = new ArrayList<>();
    private static final java.util.Map<Runnable, Integer> MASKS = new java.util.HashMap<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile android.content.Context app;

    /** Called once from App so the home-screen widget can be refreshed from any change. */
    static void attach(android.content.Context c) {
        app = c.getApplicationContext();
    }

    static synchronized void listen(Runnable r) {
        listen(ALL, r);
    }

    /** Only changes whose mask intersects {@code mask} wake this listener. */
    static synchronized void listen(int mask, Runnable r) {
        if (!LISTENERS.contains(r)) LISTENERS.add(r);
        MASKS.put(r, mask);
    }

    static synchronized void unlisten(Runnable r) {
        LISTENERS.remove(r);
        MASKS.remove(r);
    }

    static void changed() {
        changed(ALL);
    }

    static void changed(int mask) {
        final List<Runnable> copy = new ArrayList<>();
        synchronized (Bus.class) {
            for (Runnable r : LISTENERS) {
                Integer m = MASKS.get(r);
                if (m == null || (m & mask) != 0) copy.add(r);
            }
        }
        MAIN.post(() -> {
            android.content.Context a = app;
            if (a != null) TimerWidget.refresh(a);
            for (Runnable r : copy) {
                try {
                    r.run();
                } catch (Throwable ignored) {
                    // one broken screen must not stop the others from refreshing
                }
            }
        });
    }
}
