package com.todo.app;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * Strict study session: full screen, screen kept on, no pause, back is disabled and the way out is a three second long
 * press. Leaving the app counts as a distraction and starts a repeating "come back" notification.
 */
public class StrictActivity extends BaseActivity {
    private static final int BG = 0xFF000000, FG = 0xFFFFFFFF, SUB = 0xFF98989F, ACCENT = 0xFF0A84FF;
    private static final long HOLD_MS = 3000;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private FocusDial dial;
    private TextView time, phrase, dist, exit;
    private long holdStart;
    private boolean leaving;
    private boolean ended;
    private long phraseAt;
    private String lastPhrase;

    private final Runnable frameRun = new Runnable() {
        @Override
        public void run() {
            frame();
            if (!ended) ui.postDelayed(this, 33);
        }
    };

    private final Runnable holdRun = new Runnable() {
        @Override
        public void run() {
            long el = System.currentTimeMillis() - holdStart;
            if (el >= HOLD_MS) {
                giveUp();
                return;
            }
            exit.setText(Fmt.n(StrictActivity.this, "كمّل الضغط... " + ((HOLD_MS - el) / 1000 + 1)));
            ui.postDelayed(this, 100);
        }
    };

    @Override
    protected int transition() {
        return ZOOM;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Pomo.state(this) != Pomo.RUNNING || !Pomo.strict(this)) {
            ended = true;
            finish();
            return;
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setBackgroundDrawable(new ColorDrawable(BG));
        paintSystemBars(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(BG);
        root.setPadding(Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24));

        TextView title = Ui.text(this, "\uD83D\uDD12 وضع الدراسة الصارم", 16, R.color.text_primary);
        title.setTextColor(SUB);
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        String sub = Subject.name(this, Pomo.subject(this));
        TextView subject = Ui.text(this, sub.isEmpty() ? "ركّز على اللي قدامك" : sub, 22, R.color.text_primary);
        subject.setTextColor(FG);
        subject.setTypeface(Ui.medium());
        subject.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = Ui.dp(this, 6);
        root.addView(subject, sl);

        int size = Math.min(Screen.minSide(this) - Screen.s(this, 64), Screen.s(this, 320));
        dial = new FocusDial(this);
        dial.setColors(ACCENT, 0x66FFFFFF, BG);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(size, size);
        dl.topMargin = Ui.dp(this, 20);
        root.addView(dial, dl);

        time = Ui.tabular(Ui.text(this, "00:00:00", 48, R.color.text_primary));
        time.setTextColor(FG);
        time.setTypeface(Ui.light());
        time.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = Ui.dp(this, 18);
        root.addView(time, tl);

        phrase = Ui.text(this, "", 17, R.color.text_secondary);
        phrase.setTextColor(SUB);
        phrase.setGravity(Gravity.CENTER);
        phrase.setMinLines(2);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, -2);
        pl.topMargin = Ui.dp(this, 6);
        root.addView(phrase, pl);

        dist = Ui.text(this, "", 14, R.color.text_secondary);
        dist.setTextColor(SUB);
        dist.setGravity(Gravity.CENTER);
        root.addView(dist, new LinearLayout.LayoutParams(-1, -2));

        root.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1f));

        TextView idea = Ui.text(this, "\uD83D\uDCA1 فكرة مشتتة؟ سجّلها", 16, R.color.accent);
        idea.setTextColor(ACCENT);
        idea.setGravity(Gravity.CENTER);
        idea.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        idea.setOnClickListener(v -> IdeasActivity.quickAdd(this));
        root.addView(idea, new LinearLayout.LayoutParams(-2, -2));

        exit = Ui.text(this, "اضغط مطوّلاً للخروج", 15, R.color.text_secondary);
        exit.setTextColor(0xFFFF453A);
        exit.setGravity(Gravity.CENTER);
        exit.setBackground(Ui.rect(0x22FF453A, Ui.dpf(this, 100)));
        exit.setPadding(Ui.dp(this, 22), Ui.dp(this, 13), Ui.dp(this, 22), Ui.dp(this, 13));
        exit.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    holdStart = System.currentTimeMillis();
                    ui.post(holdRun);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    ui.removeCallbacks(holdRun);
                    exit.setText("اضغط مطوّلاً للخروج");
                    return true;
                default:
                    return true;
            }
        });
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-2, -2);
        el.topMargin = Ui.dp(this, 8);
        root.addView(exit, el);
        setContentView(root);
        Anim.stagger(root, 150L);

        try {
            WindowInsetsControllerCompat ic = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            ic.hide(WindowInsetsCompat.Type.systemBars());
            ic.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        } catch (Throwable ignored) {
        }
        try {
            startLockTask();
        } catch (Throwable ignored) {
        }
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Ui.toast(StrictActivity.this, "الوضع الصارم: اضغط مطوّلاً على زر الخروج");
            }
        });
        showPhrase(true);
        showDist();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ended) return;
        Overlay.hide();
        if (leaving) {
            leaving = false;
            Sched.cancel(this, Sched.K_NAG, 1);
            Notif.cancelNag(this);
            Ui.toast(this, Phrases.random(Phrases.SCOLD, null));
            showDist();
        }
        ui.removeCallbacks(frameRun);
        ui.post(frameRun);
    }

    @Override
    protected void onPause() {
        ui.removeCallbacks(frameRun);
        ui.removeCallbacks(holdRun);
        super.onPause();
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (ended || Pomo.state(this) != Pomo.RUNNING || !Pomo.strict(this)) return;
        leaving = true;
        Pomo.addDistraction(this);
        Sched.exact(this, System.currentTimeMillis() + 8000L, Sched.K_NAG, 1);
        Overlay.show(this);
    }

    private void frame() {
        if (ended) return;
        if (Pomo.state(this) != Pomo.RUNNING) {
            closeOut();
            return;
        }
        long rem = Pomo.remaining(this);
        if (rem <= 0 && Pomo.complete(this)) {
            Ui.toast(this, "خلصت الجلسة بنجاح!");
            closeOut();
            return;
        }
        dial.setProgress(Pomo.progress(this));
        time.setText(Fmt.n(this, Fmt.clock(rem)));
        showPhrase(false);
    }

    private void showPhrase(boolean force) {
        long now = System.currentTimeMillis();
        if (Phrases.sarcasmOn(this)) {
            String sar = Phrases.sarcasm();
            if (!force && sar.equals(lastPhrase)) return;
            phraseAt = now;
            lastPhrase = sar;
            phrase.setText(sar);
            return;
        }
        if (!force && now - phraseAt < 12000) return;
        phraseAt = now;
        lastPhrase = Phrases.random(Phrases.STUDY, lastPhrase);
        phrase.setText(lastPhrase);
    }

    private void showDist() {
        int d = Pomo.distractions(this);
        dist.setText(d == 0 ? "ولا تشتّت لحد هلق، كمّل هيك" : Fmt.n(this, "مرات التشتّت: " + d));
    }

    private void giveUp() {
        Ui.toast(this, "طلعت قبل ما تخلّص.. المرة الجاية أحسن");
        Pomo.reset(this);
        closeOut();
    }

    private void closeOut() {
        if (ended) return;
        ended = true;
        ui.removeCallbacksAndMessages(null);
        Overlay.hide();
        Sched.cancel(this, Sched.K_NAG, 1);
        Notif.cancelNag(this);
        try {
            stopLockTask();
        } catch (Throwable ignored) {
        }
        finish();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
