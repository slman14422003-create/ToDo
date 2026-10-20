package com.todo.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;

/** Checks the GitHub releases, downloads the new APK inside the app and installs it. */
public class UpdateActivity extends SheetActivity {
    private static final int IDLE = 0, CHECKING = 1, DOWNLOADING = 2, INSTALLING = 3;

    private int state = IDLE;
    private Updater.Release release;
    private String error = "";
    private long got, total;
    private AtomicBoolean cancel = new AtomicBoolean(false);
    private boolean alive;
    private final Runnable onBus = this::onBus;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("التحديثات", "", null, "تم", v -> finish());
        alive = true;
        render();
        check();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Bus.listen(onBus);
        if (state != DOWNLOADING && state != CHECKING) render();
    }

    @Override
    protected void onPause() {
        Bus.unlisten(onBus);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        alive = false;
        cancel.set(true);
        super.onDestroy();
    }

    private void onBus() {
        String m = Store.s(this, Updater.K_MSG, "");
        if (m != null && !m.isEmpty()) {
            Store.putS(this, Updater.K_MSG, "");
            error = m;
            state = IDLE;
            render();
        }
    }

    private void check() {
        if (state == CHECKING || state == DOWNLOADING) return;
        state = CHECKING;
        error = "";
        render();
        Updater.check(this, (r, err) -> {
            if (!alive) return;
            state = IDLE;
            if (err != null) error = err;
            else release = r;
            render();
        });
    }

    private void start() {
        if (release == null || state == DOWNLOADING) return;
        if (!Perms.ok(this, Perms.INSTALL)) {
            Pick.confirm(this, "السماح بالتثبيت", "لازم تسمح للتطبيق يثبّت التحديثات، وبعدها ارجع واضغط تنزيل.", "فتح الإعدادات",
                    () -> Perms.open(this, Perms.INSTALL));
            return;
        }
        final Updater.Release r = release;
        cancel = new AtomicBoolean(false);
        final AtomicBoolean cn = cancel;
        state = DOWNLOADING;
        error = "";
        got = 0;
        total = r.size;
        render();
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            String err = null;
            File f = null;
            try {
                f = Updater.download(app, r, (g, t) -> {
                    if (!alive || cn.get()) return;
                    got = g;
                    total = t;
                    updateProgress();
                }, cn);
            } catch (Throwable t) {
                err = cn.get() ? "" : (t.getMessage() == null || t.getMessage().isEmpty() ? "فشل التنزيل" : t.getMessage());
                if (t instanceof java.net.UnknownHostException || t instanceof java.net.SocketTimeoutException) err = "انقطع الاتصال بالإنترنت";
            }
            final File apk = f;
            final String fe = err;
            runOnUiThread(() -> {
                if (!alive) return;
                if (apk == null) {
                    state = IDLE;
                    error = fe == null ? "" : fe;
                    render();
                    return;
                }
                try {
                    Updater.install(app, apk);
                    state = INSTALLING;
                } catch (Throwable t) {
                    state = IDLE;
                    error = "فشل بدء التثبيت";
                }
                render();
            });
        }, "upd-download").start();
    }

    private ProgressBar bar;
    private TextView barText;

    private void updateProgress() {
        if (bar == null || barText == null) return;
        int pct = total > 0 ? (int) Math.min(100, got * 100 / total) : 0;
        bar.setProgress(pct);
        barText.setText(Fmt.n(this, "جاري التنزيل " + pct + "% · " + mb(got) + " / " + mb(total)));
    }

    private static String mb(long b) {
        return String.format(java.util.Locale.US, "%.1f MB", b / 1048576.0);
    }

    private static String clean(String s) {
        if (s == null) return "";
        s = s.replace("\r", "").replaceAll("(?m)^#+\\s*", "").replace("**", "").replace("`", "").trim();
        if (s.length() > 700) s = s.substring(0, 700).trim() + "…";
        return s;
    }

    private void render() {
        body.removeAllViews();
        bar = null;
        barText = null;

        LinearLayout g = addGroup();
        Ui.addRow(g, Ui.row(this, R.drawable.ic_flag, R.color.ok, "الإصدار الحالي", Fmt.n(this, BuildConfig.VERSION_NAME), false, null), true);
        if (release != null) {
            Ui.addRow(g, Ui.row(this, R.drawable.ic_download, release.newer ? R.color.accent : R.color.text_hint, "آخر إصدار",
                    Fmt.n(this, Updater.label(release.tag)), false, null), true);
            if (release.newer && release.size > 0) {
                Ui.addRow(g, Ui.row(this, R.drawable.ic_info, R.color.info, "الحجم", Fmt.n(this, mb(release.size)), false, null), true);
            }
        }

        String status;
        if (state == CHECKING) status = "عم أتحقق من التحديثات...";
        else if (state == INSTALLING) status = "بانتظار تأكيد التثبيت من النظام...";
        else if (!error.isEmpty()) status = error;
        else if (release == null) status = "";
        else if (release.newer) status = "في تحديث جديد جاهز";
        else status = "عندك آخر إصدار";
        if (!status.isEmpty()) body.addView(Ui.footnote(this, status));

        if (state == DOWNLOADING) {
            bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.color(this, R.color.accent)));
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, Ui.dp(this, 8));
            bl.setMargins(Ui.dp(this, 32), Ui.dp(this, 10), Ui.dp(this, 32), 0);
            body.addView(bar, bl);
            barText = Ui.text(this, "", 13, R.color.text_secondary);
            barText.setPaddingRelative(Ui.dp(this, 32), Ui.dp(this, 6), Ui.dp(this, 32), Ui.dp(this, 6));
            body.addView(barText);
            updateProgress();
            body.addView(Forms.button(this, "إلغاء", true, v -> {
                cancel.set(true);
                state = IDLE;
                render();
            }));
            return;
        }
        if (state == INSTALLING) return;

        if (release != null && release.newer && state == IDLE) {
            body.addView(Forms.primary(this, "تنزيل وتثبيت", v -> start()));
        }
        if (state == IDLE) body.addView(Forms.button(this, "فحص التحديثات", false, v -> check()));

        if (release != null && release.newer && !clean(release.notes).isEmpty()) {
            body.addView(Ui.sectionTitle(this, "ما الجديد"));
            LinearLayout n = Ui.group(this);
            TextView t = Ui.text(this, clean(release.notes), 15, R.color.text_primary);
            t.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
            n.addView(t);
            body.addView(n);
        }
        LinearLayout lg = addGroup();
        Ui.addRow(lg, Ui.row(this, R.drawable.ic_share, R.color.info, "صفحة الإصدارات على GitHub", null, true, v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Updater.PAGE)));
            } catch (Throwable ignored) {
                Ui.toast(this, "ما قدرت أفتح الرابط");
            }
        }), true);
    }
}
