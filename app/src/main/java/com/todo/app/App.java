package com.todo.app;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;


import java.util.ArrayList;
import java.util.List;

/** Process setup: signature guard, crash guard, language, appearance, notification channels and the open-activity list. */
public class App extends Application {
    private static final List<Activity> OPEN = new ArrayList<>();

    static List<Activity> openActivities() {
        synchronized (OPEN) {
            return new ArrayList<>(OPEN);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (!SigGuard.ok(this)) {
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(0);
        }
        try {
            CrashGuard.install(this);
        } catch (Throwable e) {
            CrashActivity.save(this, e);
        }
        try {
            Lang.init(this);
        } catch (Throwable e) {
            CrashActivity.save(this, e);
        }
        try {
            Appearance.applyMode(this);
        } catch (Throwable e) {
            CrashActivity.save(this, e);
        }
        try {
            Notif.init(this);
        } catch (Throwable e) {
            CrashActivity.save(this, e);
        }
        Bus.attach(this);
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity a, Bundle b) {
                synchronized (OPEN) {
                    OPEN.add(a);
                }
            }

            @Override public void onActivityStarted(Activity a) { }

            @Override public void onActivityResumed(Activity a) { }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivityStopped(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }

            @Override
            public void onActivityDestroyed(Activity a) {
                synchronized (OPEN) {
                    OPEN.remove(a);
                }
            }
        });
    }
}
