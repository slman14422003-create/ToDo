package com.todo.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.splashscreen.SplashScreen;

/** Timer, Tasks, Plan, Alerts and More live here as five tabs. */
public class MainActivity extends BaseActivity implements TabView.Host {
    private final TabView[] tabs = new TabView[5];
    private NavBar nav;
    private FrameLayout stageView;
    private LinearLayout rootView;
    private boolean revealed;
    private boolean holdReveal;
    private boolean introStarted;
    private int tab = NavBar.TIMER;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private OnBackPressedCallback backCb;
    private LinearLayout pill;
    private SoundBar soundBar;
    private View fab;
    private int planBadge;
    private TextView pillMsg;
    private Runnable undoAction;
    private final Runnable hideUndo = this::hidePill;
    private final Runnable onBus = this::refreshAll;
    private final Runnable onBlocks = this::updatePlanBadge;
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (tabs[tab] != null) tabs[tab].tick();
            ui.postDelayed(this, 1000 - System.currentTimeMillis() % 1000);
        }
    };

    private java.util.function.Consumer<String> voiceCb;
    private final ActivityResultLauncher<Intent> voiceLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), r -> {
                java.util.function.Consumer<String> cb = voiceCb;
                voiceCb = null;
                if (cb == null || r.getResultCode() != RESULT_OK || r.getData() == null) return;
                java.util.ArrayList<String> list = r.getData().getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
                if (list != null && !list.isEmpty()) cb.accept(list.get(0));
            });

    private final ActivityResultLauncher<String> notifPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> { });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen splash = SplashScreen.installSplashScreen(this);
        splash.setOnExitAnimationListener(provider -> {
            try {
                final View sv = provider.getView();
                View ic = provider.getIconView();
                long wait = 0;
                try {
                    long end = provider.getIconAnimationStartMillis() + provider.getIconAnimationDurationMillis();
                    wait = Math.max(0L, Math.min(650L, end - System.currentTimeMillis()));
                } catch (Throwable ignored) {
                }
                final long delay = wait;
                if (holdReveal) ui.postDelayed(this::startSetup, delay + 40);
                else reveal(delay + 90);
                if (ic != null) {
                    ic.animate().setStartDelay(delay).scaleX(1.7f).scaleY(1.7f).alpha(0f).setDuration(Anim.D_MED)
                            .setInterpolator(Anim.IN).start();
                }
                if (sv != null) {
                    sv.animate().setStartDelay(delay + 90).alpha(0f).setDuration(Anim.D_MED).setInterpolator(Anim.OUT)
                            .withEndAction(provider::remove).start();
                } else {
                    provider.remove();
                }
            } catch (Throwable t) {
                if (holdReveal) startSetup();
                else reveal(0);
                try {
                    provider.remove();
                } catch (Throwable ignored) {
                }
            }
        });
        super.onCreate(savedInstanceState);
        holdReveal = savedInstanceState == null && firstRun(this);
        try {
            build(savedInstanceState);
        } catch (Throwable t) {
            CrashActivity.save(this, t);
            holdReveal = false;
            reveal(0);
            CrashActivity.showPending(this);
        }
    }

    private void build(Bundle savedInstanceState) {
        LinearLayout root = new LinearLayout(this);
        rootView = root;
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(this, R.color.bg));
        FrameLayout stage = new FrameLayout(this);
        root.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
        root.setAlpha(0f);
        root.setScaleX(1.05f);
        root.setScaleY(1.05f);
        if (holdReveal) ui.postDelayed(this::startSetup, 1700);
        else ui.postDelayed(() -> reveal(0), 1600);

        tabs[0] = new TimerTab(this, this);
        tabs[1] = new TasksTab(this, this);
        tabs[2] = new PlanTab(this, this);
        tabs[3] = new AlertsTab(this, this);
        tabs[4] = new MoreTab(this, this);
        for (TabView t : tabs) stage.addView(t, new FrameLayout.LayoutParams(-1, -1));

        pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(Ui.rect(0xF0262628, Ui.dpf(this, 100)));
        pill.setPadding(Ui.dp(this, 18), Ui.dp(this, 11), Ui.dp(this, 18), Ui.dp(this, 11));
        pill.setElevation(Ui.dp(this, 6));
        pillMsg = Ui.text(this, "", 15, R.color.text_primary);
        pillMsg.setTextColor(0xFFFFFFFF);
        pill.addView(pillMsg);
        TextView act = Ui.text(this, "تراجع", 15, R.color.text_primary);
        act.setTextColor(0xFF5CC0FF);
        act.setTypeface(Ui.medium());
        act.setPadding(Ui.dp(this, 16), 0, 0, 0);
        act.setOnClickListener(v -> {
            Runnable r = undoAction;
            hidePill();
            if (r != null) r.run();
        });
        pill.addView(act);
        pill.setVisibility(View.GONE);
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        pl.bottomMargin = Ui.dp(this, 66);
        stage.addView(pill, pl);

        soundBar = new SoundBar(this, false, false,
                () -> Ui.openSheet(this, new Intent(this, NoiseActivity.class)), null);
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        sl.bottomMargin = Ui.dp(this, 10);
        stage.addView(soundBar, sl);

        fab = buildFab();
        FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56), Gravity.BOTTOM | Gravity.END);
        fl.setMargins(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 16));
        stage.addView(fab, fl);

        stageView = stage;
        planBadge = remainingStudyToday();
        applyNavMode();

        backCb = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                showTab(NavBar.TIMER);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, backCb);

        showTab(NavBar.TIMER, false);
        if (savedInstanceState == null) handle(getIntent());
        if (savedInstanceState == null && !holdReveal) CrashGuard.offerRestore(this);

        CrashActivity.showPending(this);

        if (!holdReveal) afterReveal(900);
    }

    static boolean firstRun(android.content.Context c) {
        return !Store.b(c, "setup_done", false) && !Store.b(c, "intro_done", false);
    }

    static void finishSetup(android.app.Activity a, int tab) {
        Store.putB(a, "setup_done", true);
        Intent in = new Intent(a, MainActivity.class).putExtra("setup_done", true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (tab >= 0) in.putExtra("tab", tab);
        a.startActivity(in);
        a.finish();
        a.overridePendingTransition(R.anim.setup_hold, R.anim.setup_exit);
    }

    private void startSetup() {
        if (introStarted || isFinishing()) return;
        introStarted = true;
        startActivity(new Intent(this, IntroActivity.class).putExtra("first", true));
        overridePendingTransition(R.anim.setup_enter, R.anim.setup_hold);
    }

    private void afterReveal(long delay) {
        ui.postDelayed(() -> {
            if (isFinishing()) return;
            Updater.background(this);
            if (Build.VERSION.SDK_INT >= 33 && !Store.b(this, "asked_notif", false)
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                Store.putB(this, "asked_notif", true);
                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }, delay);
    }

    private void reveal(long delay) {
        if (holdReveal || revealed || rootView == null) return;
        revealed = true;
        rootView.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(delay).setDuration(Anim.D_LONG)
                .setInterpolator(Anim.OUT).start();
        if (nav != null) {
            View bar = nav.view();
            bar.setTranslationY(Ui.dp(this, 90));
            bar.animate().translationY(0f).setStartDelay(delay + 120).setDuration(Anim.D_LONG).setInterpolator(Anim.SPRING).start();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handle(intent);
        if (holdReveal && intent != null && intent.getBooleanExtra("setup_done", false)) {
            intent.removeExtra("setup_done");
            holdReveal = false;
            revealed = false;
            reveal(220);
            final int shown = tab;
            ui.postDelayed(() -> {
                if (tabs[shown] != null) tabs[shown].playEnter();
            }, 420);
            afterReveal(1500);
        }
    }

    private void handle(Intent in) {
        if (in == null) return;
        if (in.hasExtra("tab")) {
            int t = in.getIntExtra("tab", NavBar.TIMER);
            if (t >= 0 && t < tabs.length) showTab(t);
            in.removeExtra("tab");
        }
    }

    private void showTab(int i) {
        showTab(i, true);
    }

    private void showTab(int i, boolean animate) {
        int prev = tab;
        tab = i;
        if (prev != i && tabs[prev] != null) tabs[prev].hidden();
        for (int k = 0; k < tabs.length; k++) tabs[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
        tabs[i].refresh();
        tabs[i].animate().cancel();
        if (animate && prev != i && Anim.level(this) != Anim.OFF) {
            // the tab fades in while its content rises in step by step; no full-screen slide (cheap on weak GPUs)
            tabs[i].setTranslationX(0f);
            tabs[i].setAlpha(0f);
            tabs[i].animate().alpha(1f).setStartDelay(0).setDuration(Anim.dur(this, Anim.D_SHORT)).setInterpolator(Anim.OUT).start();
            tabs[i].playEnter();
        } else {
            tabs[i].setAlpha(1f);
            tabs[i].setTranslationX(0f);
        }
        nav.render(i);
        updateFab(animate && prev != i);
        backCb.setEnabled(i != NavBar.TIMER);
    }

    private void refreshAll() {
        for (TabView t : tabs) t.refresh();
    }

    private int remainingStudyToday() {
        java.util.Calendar now = java.util.Calendar.getInstance();
        int dow = now.get(java.util.Calendar.DAY_OF_WEEK);
        int min = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE);
        int n = 0;
        for (Block b : Block.all(this)) {
            if (b.type == Block.STUDY && b.day == dow && b.end > min) n++;
        }
        return n;
    }

    private void updatePlanBadge() {
        int n = remainingStudyToday();
        if (n == planBadge) return;
        planBadge = n;
        if (nav != null) nav.setPlanBadge(n);
    }

    private View buildFab() {
        android.widget.ImageButton b = new android.widget.ImageButton(this);
        b.setImageResource(R.drawable.ic_add);
        b.setImageTintList(android.content.res.ColorStateList.valueOf(Ui.color(this, R.color.on_accent)));
        b.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        b.setBackground(Ui.oval(Ui.color(this, R.color.accent)));
        b.setElevation(Ui.dp(this, 6));
        b.setContentDescription(getString(R.string.cd_add));
        b.setMinimumWidth(Ui.dp(this, Ui.T.MIN_TOUCH));
        b.setMinimumHeight(Ui.dp(this, Ui.T.MIN_TOUCH));
        b.setOnClickListener(v -> {
            Ui.tick(v);
            if (tabs[tab] != null) tabs[tab].fabAction();
        });
        b.setVisibility(View.GONE);
        return b;
    }

    private void updateFab(boolean animate) {
        if (fab == null) return;
        boolean want = tab == NavBar.PLAN || tab == NavBar.TASKS;
        fab.animate().cancel();
        if (want) {
            if (fab.getVisibility() == View.VISIBLE) return;
            fab.setVisibility(View.VISIBLE);
            if (animate && Anim.level(this) != Anim.OFF) {
                fab.setScaleX(0.6f);
                fab.setScaleY(0.6f);
                fab.setAlpha(0f);
                fab.animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(0).setDuration(Anim.dur(this, Anim.D_SHORT))
                        .setInterpolator(Anim.OUT).start();
            } else {
                fab.setScaleX(1f);
                fab.setScaleY(1f);
                fab.setAlpha(1f);
            }
        } else if (fab.getVisibility() == View.VISIBLE) {
            if (animate && Anim.level(this) != Anim.OFF) {
                fab.animate().scaleX(0.6f).scaleY(0.6f).alpha(0f).setStartDelay(0).setDuration(Anim.dur(this, Anim.D_SHORT))
                        .setInterpolator(Anim.IN).withEndAction(() -> fab.setVisibility(View.GONE)).start();
            } else {
                fab.setVisibility(View.GONE);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Bus.listen(onBus);
        Bus.listen(Bus.BLOCKS, onBlocks);
        refreshAll();
        updatePlanBadge();
        ui.removeCallbacks(ticker);
        ui.post(ticker);
    }

    @Override
    protected void onPause() {
        Bus.unlisten(onBus);
        Bus.unlisten(onBlocks);
        ui.removeCallbacks(ticker);
        tabs[tab].hidden();
        super.onPause();
    }

    // ---- TabView.Host

    @Override
    public void undo(CharSequence message, Runnable undo) {
        undoAction = undo;
        pillMsg.setText(message);
        pill.animate().cancel();
        pill.setVisibility(View.VISIBLE);
        pill.setAlpha(0f);
        pill.setTranslationY(Ui.dp(this, 36));
        pill.setScaleX(0.92f);
        pill.setScaleY(0.92f);
        pill.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(Anim.D_LONG)
                .setInterpolator(Anim.SPRING).start();
        ui.removeCallbacks(hideUndo);
        ui.postDelayed(hideUndo, 4500);
    }

    private void hidePill() {
        undoAction = null;
        ui.removeCallbacks(hideUndo);
        if (pill.getVisibility() != View.VISIBLE) return;
        pill.animate().cancel();
        pill.animate().alpha(0f).translationY(Ui.dp(this, 20)).setStartDelay(0).setDuration(Anim.D_SHORT)
                .setInterpolator(Anim.IN).withEndAction(() -> pill.setVisibility(View.GONE)).start();
    }

    @Override
    public void editTask(int id) {
        Ui.openSheet(this, new Intent(this, TaskEditActivity.class).putExtra("id", id));
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration cfg) {
        super.onConfigurationChanged(cfg);
        if (cfg.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                && Store.b(this, StandByActivity.KEY_AUTO, false) && StandByActivity.inSchedule(this)
                && Pomo.state(this) != Pomo.IDLE && StandByActivity.isCharging(this)
                && !Pomo.strict(this)) {
            Ui.openZoom(this, new Intent(this, StandByActivity.class));
        }
    }

    @Override
    public void editAlert(int id) {
        Ui.openSheet(this, new Intent(this, AlertEditActivity.class).putExtra("id", id));
    }

    @Override
    public void voice(java.util.function.Consumer<String> result) {
        voiceCb = result;
        try {
            voiceLauncher.launch(new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "ar"));
        } catch (Throwable t) {
            voiceCb = null;
            Ui.toast(this, "الإدخال الصوتي غير متوفر على جهازك");
        }
    }

    @Override
    public void toTimer() {
        showTab(NavBar.TIMER);
    }

    /** Chooses the side rail (tablet / wide landscape) or the floating bottom bar and re-attaches the nav. */
    private void applyNavMode() {
        if (rootView == null || stageView == null) return;
        int sel = tab;
        if (nav != null) nav.detach();
        boolean rail = NavBar.wantsRail(this);
        rootView.setOrientation(rail ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        rootView.removeView(stageView);
        rootView.addView(stageView, 0, rail ? new LinearLayout.LayoutParams(0, -1, 1f) : new LinearLayout.LayoutParams(-1, 0, 1f));
        int max = Screen.contentMaxWidth(this);
        for (TabView t : tabs) {
            if (t == null) continue;
            FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(max == Integer.MAX_VALUE ? -1 : max, -1);
            tl.gravity = Gravity.CENTER_HORIZONTAL;
            t.setLayoutParams(tl);
        }
        nav = NavBar.attach(this, rootView, sel, idx -> showTab(idx), rail);
        nav.setOnReselect(i -> tabs[i].scrollToTop());
        nav.setPlanBadge(planBadge);
        if (!rail && insetBottom > 0) {
            // keep the floating bar clear of the gesture area
            View b = nav.view();
            ViewGroup.MarginLayoutParams mp = (ViewGroup.MarginLayoutParams) b.getLayoutParams();
            if (mp != null) mp.bottomMargin = Ui.dp(this, 10);
        }
    }

    @Override
    protected void onScreenChanged() {
        applyNavMode();
        for (TabView t : tabs) {
            try {
                t.onScreenChanged();
            } catch (Throwable ignored) {
            }
        }
    }
}
