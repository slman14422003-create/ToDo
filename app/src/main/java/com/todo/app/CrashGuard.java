package com.todo.app;

import android.app.Application;
import android.content.Context;

import java.io.File;

/** Saves a backup the moment the app crashes and offers to bring it back on the next launch. */
final class CrashGuard {
    private CrashGuard() {
    }

    private static final long GOOD_EVERY = 6L * 3600_000L;

    static void install(Application app) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            CrashActivity.save(app, e);
            try {
                Backup.writeFile(app, Backup.CRASH);
                new File(app.getFilesDir(), Backup.FLAG).createNewFile();
            } catch (Throwable ignored) {
            }
            if (prev != null) prev.uncaughtException(t, e);
            else {
                android.os.Process.killProcess(android.os.Process.myPid());
                System.exit(10);
            }
        });
        if (!pending(app)) {
            new Thread(() -> {
                try {
                    File f = new File(app.getFilesDir(), Backup.GOOD);
                    if (!f.exists() || System.currentTimeMillis() - f.lastModified() > GOOD_EVERY) Backup.writeFile(app, Backup.GOOD);
                } catch (Throwable ignored) {
                }
            }, "backup-good").start();
        }
    }

    static boolean pending(Context c) {
        return new File(c.getFilesDir(), Backup.FLAG).isFile();
    }

    static void clear(Context c) {
        new File(c.getFilesDir(), Backup.FLAG).delete();
    }

    /** Called once from the main screen: asks whether to restore the data saved at the moment of the last crash. */
    static void offerRestore(final Context c) {
        if (!pending(c)) return;
        clear(c);
        final String name = Backup.has(c, Backup.CRASH) ? Backup.CRASH : Backup.has(c, Backup.GOOD) ? Backup.GOOD : null;
        if (name == null) return;
        Pick.confirm(c, "التطبيق وقف فجأة", "حفظنا نسخة من بياناتك لحظة الوقفة. تبي ترجّعها؟", "استعادة", () -> {
            boolean ok = Backup.restore(c, Backup.readFile(c, name));
            Ui.toast(c, ok ? "انستعادت البيانات" : "النسخة تالفة، ما قدرت أستعيدها");
        });
    }
}
