package com.todo.app;

import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

/** Tiny in-process change bus: repositories call changed(), open screens refresh themselves. */
final class Bus {
    private Bus() {
    }

    private static final List<Runnable> LISTENERS = new ArrayList<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile android.content.Context app;

    /** Called once from App so the home-screen widget can be refreshed from any change. */
    static void attach(android.content.Context c) {
        app = c.getApplicationContext();
    }

    static synchronized void listen(Runnable r) {
        if (!LISTENERS.contains(r)) LISTENERS.add(r);
    }

    static synchronized void unlisten(Runnable r) {
        LISTENERS.remove(r);
    }

    static void changed() {
        final List<Runnable> copy;
        synchronized (Bus.class) {
            copy = new ArrayList<>(LISTENERS);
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
