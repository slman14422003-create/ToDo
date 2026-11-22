package com.todo.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** StandBy: a dark full-screen clock for the timer that also shows over the lock screen. Swipe changes the face, tap shows controls. */
public class StandByActivity extends BaseActivity {
    static final String KEY_STYLE = "sb_style", KEY_AUTO = "sb_auto";
    static final String[] STYLE_NAMES = {"أرقام كبيرة", "حلقة", "قرص", "ليلي", "روبوت", "ساعة عقارب", "ساعة رملية", "نبات", "بسيط"};

    private final Handler ui = new Handler(Looper.getMainLooper());
    private StandByView face;
    private TextView close, toggle, sound;
    private boolean startedSound;
    private GestureDetector gd;
    private long shiftAt;
    private boolean ended;

    private int autoHideMs = 3500;
    private boolean nightDim, burnIn = true;
    private int taskMode;

    /** True when the auto-open schedule is off, or now falls inside the chosen window (minutes of day, may cross midnight). */
    static boolean inSchedule(Context c) {
        if (!Store.b(c, "sb_schedule_on", false)) return true;
        java.util.Calendar n = java.util.Calendar.getInstance();
        int m = n.get(java.util.Calendar.HOUR_OF_DAY) * 60 + n.get(java.util.Calendar.MINUTE);
        int from = Store.i(c, "sb_from", 20 * 60), to = Store.i(c, "sb_to", 6 * 60);
        return from <= to ? (m >= from && m < to) : (m >= from || m < to);
    }

    private static boolean isNightNow(Context c) {
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        return h >= 22 || h < 6;
    }

    private static android.graphics.Typeface fontFor(int i) {
        switch (i) {
            case 1: return Ui.thin();
            case 2: return Ui.light();
            case 3: return Ui.medium();
            case 4: return android.graphics.Typeface.DEFAULT_BOLD;
            case 5: return android.graphics.Typeface.MONOSPACE;
            case 6: return android.graphics.Typeface.SERIF;
            default: return null;
        }
    }

    /** Reads every sb_* key and pushes it to the face. Called on resume so changes from the settings screen apply. */
    private void applyOptions() {
        try {
            int accent = Store.i(this, "sb_color", 0);
            int size = Math.max(50, Math.min(150, Store.i(this, "sb_size", 100)));
            int bg = Math.max(0, Math.min(2, Store.i(this, "sb_bg", 0)));
            int alpha = Math.max(0, Math.min(100, Store.i(this, "sb_bg_alpha", 35)));
            face.setOptions(accent, fontFor(Store.i(this, "sb_font", 0)), size / 100f, bg,
                    Store.i(this, "sb_bg_color", 0xFF0A84FF), alpha / 100f,
                    Store.b(this, "sb_date", false), Store.b(this, "sb_real_clock", true));
            autoHideMs = Math.max(0, Store.i(this, "sb_autohide_sec", 4)) * 1000;
            nightDim = Store.b(this, "sb_night_dim", false);
            burnIn = Store.b(this, "sb_burnin", true);
            taskMode = Store.i(this, "sb_task", 0);
            if (bg == 2) {
                String uri = Store.s(this, "sb_bg_img", "");
                if (!uri.isEmpty()) loadBackground(uri);
            } else {
                face.setBackgroundImage(null);
            }
        } catch (Throwable ignored) {
        }
    }

    private void loadBackground(String uri) {
        try (java.io.InputStream in = getContentResolver().openInputStream(android.net.Uri.parse(uri))) {
            if (in == null) return;
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inSampleSize = 2;
            face.setBackgroundImage(android.graphics.BitmapFactory.decodeStream(in, null, o));
        } catch (Throwable ignored) {
        }
    }

    private String taskLine() {
        try {
            if (taskMode == 1) {
                Task t = Pomo.task(this) > 0 ? Task.get(this, Pomo.task(this)) : null;
                return t == null ? "" : t.title;
            }
            if (taskMode == 2) {
                for (Task t : Task.sorted(this)) if (!t.done) return t.title;
                return "";
            }
            if (taskMode == 3) {
                Block b = Block.next(this, false);
                if (b == null) return "";
                String n = Subject.name(this, b.subjectId);
                return (n.isEmpty() ? Block.TYPES[b.type] : n) + " · بعد " + Fmt.dur(Block.minutesUntil(b));
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    private int robotState() {
        int st = Pomo.state(this);
        if (st == Pomo.PAUSED) return RobotArt.PAUSED;
        if (st == Pomo.RUNNING) return Pomo.strict(this) ? RobotArt.STRICT : Pomo.mode(this) == Pomo.FOCUS ? RobotArt.FOCUS : RobotArt.BREAK;
        return RobotArt.IDLE;
    }

    private final Runnable hideRun = () -> {
        close.animate().alpha(0f).setDuration(200).start();
        toggle.animate().alpha(0f).setDuration(200).start();
        sound.animate().alpha(0f).setDuration(200).start();
    };

    private final Runnable frameRun = new Runnable() {
        @Override
        public void run() {
            frame();
            if (!ended) ui.postDelayed(this, 100);
        }
    };

    @Override
    protected int transition() {
        return ZOOM;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        face = new StandByView(this);
        face.setStyle(Store.i(this, KEY_STYLE, 0));
        root.addView(face, new FrameLayout.LayoutParams(-1, -1));

        close = pill("✕");
        close.setOnClickListener(v -> finishOut());
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        cl.setMargins(Ui.dp(this, 18), Ui.dp(this, 18), 0, 0);
        root.addView(close, cl);

        toggle = pill("⏯");
        toggle.setOnClickListener(v -> {
            int st = Pomo.state(this);
            if (st == Pomo.RUNNING) Pomo.pause(this);
            else Pomo.start(this, false);
            showControls();
        });
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        tl.setMargins(0, Ui.dp(this, 18), Ui.dp(this, 18), 0);
        root.addView(toggle, tl);

        sound = pill("♪");
        sound.setOnClickListener(v -> {
            showControls();
            chooseSound();
        });
        root.addView(sound, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        ((FrameLayout.LayoutParams) sound.getLayoutParams()).setMargins(0, Ui.dp(this, 18), 0, 0);
        close.setAlpha(0f);
        toggle.setAlpha(0f);
        sound.setAlpha(0f);
        updateSoundPill();

        // optional calm sound that starts with StandBy and stops when it closes
        int auto = Store.i(this, "sb_sound", -1);
        if (auto >= 0 && auto < NoiseService.COUNT && !Store.b(this, "noise_on", false)) {
            NoiseService.play(this, auto);
            startedSound = true;
            updateSoundPill();
        }

        gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                showControls();
                return true;
            }

            @Override
            public boolean onFling(MotionEvent a, MotionEvent e, float vx, float vy) {
                if (a == null || e == null) return false;
                float d = e.getX() - a.getX();
                if (Math.abs(d) < Ui.dp(StandByActivity.this, 60) || Math.abs(d) < Math.abs(e.getY() - a.getY())) return false;
                setStyle(face.style() + (d < 0 ? 1 : -1));
                return true;
            }
        });
        root.setOnTouchListener((v, ev) -> gd.onTouchEvent(ev));
        setContentView(root);

        try {
            WindowInsetsControllerCompat ic = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            ic.hide(WindowInsetsCompat.Type.systemBars());
            ic.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        } catch (Throwable ignored) {
        }
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finishOut();
            }
        });
        applyBrightness();
    }

    private TextView pill(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Color.WHITE);
        t.setTextSize(20);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.rect(0x33FFFFFF, Ui.dpf(this, 100)));
        t.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        return t;
    }

    private void updateSoundPill() {
        boolean on = Store.b(this, "noise_on", false);
        sound.setText(on ? "♪ " + NoiseService.name(this) : "♪");
        sound.setBackground(Ui.rect(on ? 0x55FFFFFF : 0x33FFFFFF, Ui.dpf(this, 100)));
    }

    private void chooseSound() {
        final String[] items = new String[NoiseService.COUNT + 1];
        System.arraycopy(NoiseService.NAMES, 0, items, 0, NoiseService.COUNT);
        items[NoiseService.COUNT] = "إيقاف الصوت";
        int cur = Store.b(this, "noise_on", false) ? Store.i(this, "noise_type", 0) : NoiseService.COUNT;
        Pick.choose(this, "أصوات التركيز", items, cur, w -> {
            if (w >= NoiseService.COUNT) {
                NoiseService.stop(this);
                startedSound = false;
            } else {
                NoiseService.play(this, w);
                startedSound = true;
            }
            updateSoundPill();
        });
    }

    private void showControls() {
        ui.removeCallbacks(hideRun);
        close.animate().alpha(1f).setDuration(150).start();
        toggle.animate().alpha(1f).setDuration(150).start();
        sound.animate().alpha(1f).setDuration(150).start();
        if (autoHideMs > 0) ui.postDelayed(hideRun, autoHideMs);
    }

    private void setStyle(int s) {
        face.animate().alpha(0f).setDuration(130).withEndAction(() -> {
            face.setStyle(s);
            Store.putI(this, KEY_STYLE, face.style());
            applyBrightness();
            face.animate().alpha(1f).setDuration(180).start();
        }).start();
    }

    private void applyBrightness() {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = face.style() == StandByView.NIGHT ? 0.03f
                : (nightDim && isNightNow(this)) ? 0.08f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(lp);
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyOptions();
        applyBrightness();
        ui.removeCallbacks(frameRun);
        ui.post(frameRun);
    }

    @Override
    protected void onPause() {
        ui.removeCallbacks(frameRun);
        super.onPause();
    }

    private void frame() {
        long now = System.currentTimeMillis();
        int st = Pomo.state(this);
        long rem = Pomo.remaining(this);
        if (st == Pomo.RUNNING && rem <= 0) Pomo.complete(this);
        st = Pomo.state(this);
        rem = Pomo.remaining(this);
        String t = Fmt.clock(rem);
        if (t.startsWith("00:")) t = t.substring(3);
        else if (t.startsWith("0")) t = t.substring(1);
        String sub = Pomo.subject(this) > 0 ? Subject.name(this, Pomo.subject(this)) : "";
        String state = st == Pomo.RUNNING ? "" : st == Pomo.PAUSED ? "متوقف مؤقتاً" : "جاهز";
        if (!sub.isEmpty() && !state.isEmpty()) sub = sub + " · " + state;
        else if (sub.isEmpty()) sub = state;
        String clock = new SimpleDateFormat(Fmt.is24(this) ? "HH:mm" : "h:mm", Locale.getDefault()).format(new Date(now));
        face.setData(Fmt.n(this, t), Pomo.MODES[Math.max(0, Math.min(2, Pomo.mode(this)))], Fmt.n(this, sub), Fmt.n(this, clock),
                st == Pomo.IDLE ? 0f : Pomo.progress(this));
        face.setRobot(robotState(), StudyLog.streak(this));
        face.setExtra(Store.b(this, "sb_date", false) ? new SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(new Date(now)) : "", taskLine());
        boolean focusRun = st == Pomo.RUNNING && Pomo.mode(this) == Pomo.FOCUS;
        face.setPhrase(focusRun && Phrases.sarcasmOn(this) ? Phrases.sarcasm() : "");
        if (!burnIn) {
            face.setShift(0f, 0f);
        } else if (now - shiftAt > 60000L) {
            shiftAt = now;
            float m = Ui.dpf(this, 8);
            face.setShift((float) (Math.random() * 2 - 1) * m, (float) (Math.random() * 2 - 1) * m);
        }
    }

    private void finishOut() {
        if (ended) return;
        ended = true;
        ui.removeCallbacksAndMessages(null);
        if (startedSound && Store.i(this, "sb_sound_stop", 1) == 1) NoiseService.stop(this);
        finish();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    static boolean isCharging(Context c) {
        try {
            Intent i = c.registerReceiver((BroadcastReceiver) null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (i == null) return false;
            int s = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            return s == BatteryManager.BATTERY_STATUS_CHARGING || s == BatteryManager.BATTERY_STATUS_FULL;
        } catch (Throwable t) {
            return false;
        }
    }
}
