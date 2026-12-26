package com.todo.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.List;

/** The timer: ring of ticks with a growing blue band, the time, a line of encouragement and the three round buttons. */
final class TimerTab extends TabView {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Header header;
    private final ImageButton strictBtn;
    private final TextView banner;
    private final LinearLayout seg;
    private final LinearLayout presetRow;
    private FocusDial dial;
    private RobotView robot;
    private FrameLayout dialBox;
    private int faceMode = -1;
    private int faceSize;
    private final TextView timeText;
    private final TextView phraseText;
    private final TextView subjectChip;
    private final TextView taskText;
    private final TextView infoText;
    private final ImageButton playBtn;
    private final ImageButton bellBtn;
    private final ImageButton resetBtn;
    private final LinearLayout stack;

    private LinearLayout summary;
    private TextView sumTasks, sumGoal, sumNext, sumExam;
    private View goalFill;
    private final List<Integer> presetVals = new ArrayList<>();
    private int dragFrom = -1, dragTo = -1;
    private boolean dragMoved;
    private float dragX0;
    private LinearLayout mainRow, sidePane, controls;
    private View spacer;
    private int presetMode = -1;
    private int lastKind = -1;
    private long phraseAt;
    private String lastPhrase;

    private final Runnable frameRun = new Runnable() {
        @Override
        public void run() {
            frame();
            if (Pomo.state(getContext()) == Pomo.RUNNING && isShown()) ui.postDelayed(this, frameGap());
        }
    };

    TimerTab(Context c, Host h) {
        super(c, h);
        header = new Header(c, "المؤقت").tab(0);
        strictBtn = header.addButton(R.drawable.ic_lock, R.string.cd_strict, false, v -> toggleStrict());
        header.addButton(R.drawable.ic_clock, R.string.cd_standby, false,
                v -> Ui.openZoom((Activity) c, new Intent(c, StandByActivity.class)));
        header.addButton(R.drawable.ic_chart, R.string.cd_stats, false,
                v -> Ui.go(c, new Intent(c, StatsActivity.class)));
        addView(header, new LayoutParams(-1, -2));

        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(true);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        header.bindScroll(sv);
        addView(sv, new LayoutParams(-1, 0, 1f));

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(c, 20), Ui.dp(c, 2), Ui.dp(c, 20), Ui.dp(c, 12));
        sv.addView(col, new ViewGroup.LayoutParams(-1, -2));
        stack = col;

        buildSummary(c, col);

        banner = Ui.text(c, "جلسة صارمة جارية — اضغط للرجوع إليها", 14, R.color.on_accent);
        banner.setGravity(Gravity.CENTER);
        banner.setTypeface(Ui.medium());
        banner.setBackground(Ui.rect(Ui.color(c, R.color.accent), Ui.dpf(c, 100)));
        banner.setPadding(Ui.dp(c, 16), Ui.dp(c, 9), Ui.dp(c, 16), Ui.dp(c, 9));
        banner.setOnClickListener(v -> openStrict());
        banner.setVisibility(GONE);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, -2);
        bl.bottomMargin = Ui.dp(c, 8);
        col.addView(banner, bl);

        seg = Ui.segmented(c, new CharSequence[]{"تركيز", "استراحة قصيرة", "استراحة طويلة"}, 0, idx -> onMode(idx));
        col.addView(seg, new LinearLayout.LayoutParams(-1, -2));

        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
        presetRow = new LinearLayout(c);
        presetRow.setOrientation(HORIZONTAL);
        presetRow.setGravity(Gravity.CENTER_VERTICAL);
        hs.addView(presetRow, new ViewGroup.LayoutParams(-2, -2));
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.topMargin = Ui.dp(c, 12);
        col.addView(hs, hl);

        faceSize = faceSizeFor(c);
        dialBox = new FrameLayout(c);

        timeText = Ui.tabular(Ui.text(c, "00:25:00", 44, R.color.text_primary));
        timeText.setTypeface(Ui.light());
        timeText.setGravity(Gravity.CENTER);
        timeText.setOnClickListener(v -> {
            if (Pomo.state(c) == Pomo.IDLE) customDialog();
        });

        phraseText = Ui.text(c, "", 17, R.color.text_secondary);
        phraseText.setGravity(Gravity.CENTER);
        phraseText.setMinLines(2);
        phraseText.setMaxLines(3);
        phraseText.setOnClickListener(v -> phrase(true));

        subjectChip = new TextView(c);
        subjectChip.setTextSize(14);
        subjectChip.setTypeface(Ui.medium());
        subjectChip.setTextColor(Ui.color(c, R.color.text_primary));
        subjectChip.setBackground(Ui.rect(Ui.color(c, R.color.neutral_soft), Ui.dpf(c, 100)));
        subjectChip.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 8));
        subjectChip.setMinHeight(Ui.dp(c, 48));
        subjectChip.setGravity(Gravity.CENTER_VERTICAL);
        subjectChip.setOnClickListener(v -> linkSheet(0));
        Ui.press(c, subjectChip);

        taskText = Ui.text(c, "", 13, R.color.accent);
        taskText.setGravity(Gravity.CENTER);
        taskText.setOnClickListener(v -> {
            Store.putI(c, "t_task", 0);
            refresh();
        });

        applyFace(c);

        infoText = Ui.text(c, "", 13, R.color.text_secondary);
        infoText.setGravity(Gravity.CENTER);

        spacer = new View(c);

        controls = new LinearLayout(c);
        controls.setOrientation(HORIZONTAL);
        controls.setGravity(Gravity.CENTER);
        controls.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        bellBtn = Ui.iconButton(c, R.drawable.ic_bell, R.string.cd_timer_sound, false, v -> toggleSound());
        resetBtn = Ui.iconButton(c, R.drawable.ic_refresh, R.string.cd_reset, false, v -> onReset());
        playBtn = new ImageButton(c);
        playBtn.setImageResource(R.drawable.ic_play_fill);
        playBtn.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        playBtn.setImageTintList(ColorStateList.valueOf(Ui.color(c, R.color.accent)));
        playBtn.setBackground(Ui.oval(Ui.color(c, R.color.surface)));
        playBtn.setElevation(Ui.dp(c, 6));
        playBtn.setContentDescription(c.getString(R.string.cd_play));
        playBtn.setOnClickListener(v -> onPlay());
        Ui.press(c, playBtn);
        controls.addView(wrap(c, bellBtn, 52), new LinearLayout.LayoutParams(0, Ui.dp(c, 84), 1f));
        controls.addView(wrap(c, playBtn, 76), new LinearLayout.LayoutParams(0, Ui.dp(c, 84), 1f));
        controls.addView(wrap(c, resetBtn, 52), new LinearLayout.LayoutParams(0, Ui.dp(c, 84), 1f));
        arrange();
    }

    private static boolean wideLayout(Context c) {
        return Screen.isLandscape(c) && c.getResources().getConfiguration().screenWidthDp >= 600;
    }

    private static int faceSizeFor(Context c) {
        float d = c.getResources().getDisplayMetrics().density;
        int size = Math.min(Screen.minSide(c) - Screen.s(c, 56), Screen.s(c, 320));
        if (wideLayout(c)) {
            Configuration cfg = c.getResources().getConfiguration();
            int byHeight = Math.round((cfg.screenHeightDp - 120) * d);
            int byWidth = Math.round((cfg.screenWidthDp / 2f - 40) * d);
            size = Math.max(Math.round(140 * d), Math.min(Math.min(byHeight, byWidth), Screen.s(c, 320)));
        } else if (Screen.isLandscape(c)) {
            size = Math.min(size, Math.round(Screen.minSide(c) * 0.55f));
        }
        return size;
    }

    private static void detach(View v) {
        if (v != null && v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
    }

    /** Portrait: one column. Wide landscape (>= 600dp): the face on one side, time, chips and controls on the other. */
    private void arrange() {
        Context c = getContext();
        View[] all = {dialBox, timeText, phraseText, subjectChip, taskText, infoText, spacer, controls};
        for (View v : all) detach(v);
        if (mainRow != null) {
            detach(mainRow);
            mainRow.removeAllViews();
        }
        boolean wide = wideLayout(c);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(wide ? 0 : -1, faceSize, wide ? 1f : 0f);
        dl.topMargin = Ui.dp(c, 14);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = Ui.dp(c, wide ? 0 : 16);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, -2);
        pl.topMargin = Ui.dp(c, 6);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
        cl.topMargin = Ui.dp(c, 10);
        LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(-2, -2);
        kl.topMargin = Ui.dp(c, 6);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(-2, -2);
        il.topMargin = Ui.dp(c, 6);
        LinearLayout.LayoutParams ctl = new LinearLayout.LayoutParams(-1, -2);
        ctl.topMargin = Ui.dp(c, wide ? 10 : 18);
        if (!wide) {
            stack.addView(dialBox, dl);
            stack.addView(timeText, tl);
            stack.addView(phraseText, pl);
            stack.addView(subjectChip, cl);
            stack.addView(taskText, kl);
            stack.addView(infoText, il);
            stack.addView(spacer, new LinearLayout.LayoutParams(0, 0, 1f));
            stack.addView(controls, ctl);
            return;
        }
        if (mainRow == null) {
            mainRow = new LinearLayout(c);
            mainRow.setOrientation(HORIZONTAL);
            mainRow.setGravity(Gravity.CENTER_VERTICAL);
            sidePane = new LinearLayout(c);
            sidePane.setOrientation(VERTICAL);
            sidePane.setGravity(Gravity.CENTER_HORIZONTAL);
        }
        sidePane.removeAllViews();
        detach(sidePane);
        sidePane.addView(timeText, tl);
        sidePane.addView(phraseText, pl);
        sidePane.addView(subjectChip, cl);
        sidePane.addView(taskText, kl);
        sidePane.addView(infoText, il);
        sidePane.addView(controls, ctl);
        mainRow.addView(dialBox, dl);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, -2, 1f);
        sl.leftMargin = sl.rightMargin = Ui.dp(c, 12);
        mainRow.addView(sidePane, sl);
        stack.addView(mainRow, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Shows the robot or the classic dial depending on the "main_face" setting (0 = robot, 1 = classic). */
    private void applyFace(Context c) {
        int mode = Store.i(c, "main_face", 0) == 1 ? 1 : 0;
        if (mode == faceMode) return;
        faceMode = mode;
        dialBox.removeAllViews();
        if (mode == 0) {
            if (robot == null) {
                robot = new RobotView(c);
                robot.setOnToggle(this::onPlay);
                robot.setOnMenu(this::faceMenu);
            }
            dialBox.addView(robot, new FrameLayout.LayoutParams(faceSize, faceSize, Gravity.CENTER));
            phraseText.setVisibility(GONE);
        } else {
            if (dial == null) dial = new FocusDial(c);
            dialBox.addView(dial, new FrameLayout.LayoutParams(faceSize, faceSize, Gravity.CENTER));
            phraseText.setVisibility(VISIBLE);
        }
        lastPhrase = null;
    }

    private int robotState(Context c) {
        int st = Pomo.state(c);
        int mode = Pomo.mode(c);
        if (st == Pomo.PAUSED) return RobotView.PAUSED;
        if (st == Pomo.RUNNING) {
            if (Pomo.strict(c)) return RobotView.STRICT;
            return mode == Pomo.FOCUS ? RobotView.FOCUS : RobotView.BREAK;
        }
        if (Store.b(c, "t_finished", false)) return RobotView.DONE;
        if (mode == Pomo.FOCUS && overdueTasks(c) > 0 && StudyLog.todayMinutes(c) == 0) return RobotView.OVERDUE;
        return RobotView.IDLE;
    }

    private int overdueTasks(Context c) {
        try {
            long now = System.currentTimeMillis();
            int n = 0;
            for (Task t : Task.all(c)) if (!t.done && t.due > 0 && t.due < now - 86400000L) n++;
            return n;
        } catch (Throwable e) {
            return 0;
        }
    }

    /** Long press on the robot: skip, reset, change preset, link a task. */
    private void faceMenu() {
        final Context c = getContext();
        final String[] labels = {"تخطّي", "إعادة ضبط", "تغيير المدة", "ربط مهمة"};
        Pick.choose(c, "خيارات الجلسة", labels, -1, w -> {
            if (w == 0) {
                if (Pomo.state(c) == Pomo.IDLE) Pomo.skip(c);
                else Pick.confirm(c, "تخطّي", "الجلسة الحالية رح تتلغى. بدك تكمّل؟", "تخطّي", () -> Pomo.skip(c));
            } else if (w == 1) {
                onReset();
            } else if (w == 2) {
                customDialog();
            } else {
                linkSheet(1);
            }
        });
    }

    @Override
    void onScreenChanged() {
        Context c = getContext();
        if (dialBox == null || controls == null) return;
        faceSize = faceSizeFor(c);
        arrange();
        View f = faceMode == 0 ? robot : dial;
        if (f != null) f.setLayoutParams(new FrameLayout.LayoutParams(faceSize, faceSize, Gravity.CENTER));
        frame();
    }

    private static FrameLayout wrap(Context c, View v, int sizeDp) {
        FrameLayout f = new FrameLayout(c);
        f.addView(v, new FrameLayout.LayoutParams(Ui.dp(c, sizeDp), Ui.dp(c, sizeDp), Gravity.CENTER));
        return f;
    }

    // ------------------------------------------------------------------ refresh / frame

    @Override
    void refresh() {
        Context c = getContext();
        applyFace(c);
        int mode = Pomo.mode(c);
        int st = Pomo.state(c);
        Ui.setSegment(seg, mode);
        if (presetMode != mode) buildPresets(mode);
        presetRow.setAlpha(st == Pomo.IDLE ? 1f : 0.35f);
        presetRow.setEnabled(st == Pomo.IDLE);
        for (int i = 0; i < presetRow.getChildCount(); i++) presetRow.getChildAt(i).setEnabled(st == Pomo.IDLE);

        boolean strictOn = Store.b(c, "strict", false);
        strictBtn.setImageTintList(ColorStateList.valueOf(Ui.color(c, strictOn ? R.color.accent : R.color.text_primary)));
        banner.setVisibility(Pomo.strict(c) && st == Pomo.RUNNING ? VISIBLE : GONE);
        bellBtn.setAlpha(Store.b(c, "sound", true) ? 1f : 0.35f);
        resetBtn.setAlpha(st == Pomo.IDLE ? 0.5f : 1f);

        showSubject(c);
        showInfo(c);
        showSummary(c);
        setKeepScreenOn(st == Pomo.RUNNING && Store.b(c, "keep_on", true));
        if (Pomo.takeFinished(c)) {
            Anim.pulse(timeText);
            Ui.tick(timeText);
        }
        phrase(false);
        ui.removeCallbacks(frameRun);
        frame();
        if (st == Pomo.RUNNING && isShown()) ui.postDelayed(frameRun, frameGap());
    }

    /** Redraw gap of the dial while running: 30 fps normally, 10 fps on weak devices (the hand moves a fraction of a degree). */
    private long frameGap() {
        return Anim.level(getContext()) == Anim.FULL ? 33L : 100L;
    }

    @Override
    ViewGroup enterTarget() {
        return stack;
    }

    private void frame() {
        Context c = getContext();
        int st = Pomo.state(c);
        long rem = Pomo.remaining(c);
        if (st == Pomo.RUNNING && rem <= 0 && Pomo.complete(c)) return;
        if (faceMode == 0 && robot != null) {
            robot.setCharacter(Store.i(c, "robot_char", 0));
            robot.reloadAccessories();
            robot.setState(robotState(c));
            robot.setProgress(Pomo.progress(c));
            robot.setStreak(StudyLog.streak(c));
        } else if (dial != null) {
            dial.setProgress(Pomo.progress(c));
        }
        timeText.setText(Fmt.n(c, Fmt.clock(rem)));
        playBtn.setImageResource(st == Pomo.RUNNING ? R.drawable.ic_pause_fill : R.drawable.ic_play_fill);
        playBtn.setContentDescription(getContext().getString(st == Pomo.RUNNING ? R.string.cd_pause : R.string.cd_play));
    }

    @Override
    void tick() {
        phrase(false);
    }

    @Override
    void hidden() {
        ui.removeCallbacks(frameRun);
    }

    @Override
    protected void onDetachedFromWindow() {
        ui.removeCallbacks(frameRun);
        super.onDetachedFromWindow();
    }

    private void showSubject(Context c) {
        int id = Pomo.subject(c);
        Subject s = Subject.get(c, id);
        SpannableStringBuilder b = new SpannableStringBuilder();
        if (s == null) {
            b.append("اختار المادة  \u25BE");
        } else {
            b.append("\u25CF ");
            b.setSpan(new ForegroundColorSpan(s.color), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.append(s.name).append("  \u25BE");
        }
        subjectChip.setText(b);
        Task t = Pomo.task(c) > 0 ? Task.get(c, Pomo.task(c)) : null;
        if (t == null) {
            taskText.setVisibility(GONE);
        } else {
            taskText.setVisibility(VISIBLE);
            taskText.setText("المهمة: " + t.title + "  \u2715");
        }
    }

    private void showInfo(Context c) {
        int min = StudyLog.todayMinutes(c);
        int goal = Store.i(c, "goal_min", 120);
        int streak = StudyLog.streak(c);
        String s = "اليوم: " + Fmt.dur(min) + " من " + Fmt.dur(goal) + " · " + StudyLog.todaySessions(c) + " جلسات";
        if (streak > 1) s += " · \uD83D\uDD25 " + streak + " أيام";
        infoText.setText(Fmt.n(c, s));
    }

    // ------------------------------------------------------------------ phrases

    private void phrase(boolean force) {
        Context c = getContext();
        int st = Pomo.state(c);
        int mode = Pomo.mode(c);
        int kind;
        if (st == Pomo.PAUSED) kind = Phrases.PAUSE;
        else if (st == Pomo.IDLE) kind = mode == Pomo.FOCUS ? Phrases.IDLE : Phrases.BREAK;
        else kind = mode == Pomo.FOCUS ? Phrases.STUDY : Phrases.BREAK;
        long now = System.currentTimeMillis();
        final String p;
        if (kind == Phrases.STUDY && st == Pomo.RUNNING && Phrases.sarcasmOn(c)) {
            p = Phrases.sarcasm();
            if (!force && p.equals(lastPhrase)) return;
        } else {
            if (!force && kind == lastKind && now - phraseAt < 12000) return;
            p = Phrases.random(kind, lastPhrase);
        }
        boolean first = lastPhrase == null;
        lastKind = kind;
        lastPhrase = p;
        phraseAt = now;
        if (faceMode == 0 && robot != null) {
            robot.setPhrase(p);
            return;
        }
        phraseText.animate().cancel();
        if (first) {
            phraseText.setText(p);
            return;
        }
        phraseText.animate().alpha(0f).setDuration(Anim.D_SHORT).withEndAction(() -> {
            phraseText.setText(p);
            phraseText.animate().alpha(1f).setDuration(Anim.D_MED).start();
        }).start();
    }

    // ------------------------------------------------------------------ actions

    private void onMode(int idx) {
        Context c = getContext();
        if (idx == Pomo.mode(c)) return;
        if (Pomo.state(c) == Pomo.IDLE) {
            Pomo.setMode(c, idx);
            return;
        }
        Ui.setSegment(seg, Pomo.mode(c));
        Pick.confirm(c, "تغيير الوضع", "الجلسة الحالية رح تتلغى. بدك تكمّل؟", "تغيير", () -> Pomo.setMode(c, idx));
    }

    private static int[] defaultPresets(int mode) {
        return mode == Pomo.FOCUS ? new int[]{15, 25, 30, 45, 50, 60, 90}
                : mode == Pomo.SHORT ? new int[]{3, 5, 10} : new int[]{15, 20, 30};
    }

    private static List<Integer> presets(Context c, int mode) {
        List<Integer> out = new ArrayList<>();
        String raw = Store.s(c, "pre_" + mode, "");
        if (raw != null && !raw.isEmpty()) {
            for (String x : raw.split(",")) {
                try {
                    int v = Integer.parseInt(x.trim());
                    if (v >= 1 && v <= 600 && out.size() < 12 && !out.contains(v)) out.add(v);
                } catch (NumberFormatException ignored) {
                    // a damaged entry is skipped
                }
            }
        }
        if (out.isEmpty()) for (int v : defaultPresets(mode)) out.add(v);
        return out;
    }

    private static void savePresets(Context c, int mode, List<Integer> list) {
        StringBuilder b = new StringBuilder();
        for (int v : list) {
            if (b.length() > 0) b.append(',');
            b.append(v);
        }
        Store.putS(c, "pre_" + mode, b.toString());
    }

    private void buildPresets(int mode) {
        final Context c = getContext();
        presetMode = mode;
        presetRow.removeAllViews();
        presetVals.clear();
        presetVals.addAll(presets(c, mode));
        for (int i = 0; i < presetVals.size(); i++) {
            final int idx = i;
            final int mm = presetVals.get(i);
            TextView chip = Ui.chipView(c, Fmt.n(c, mm + " د"), v -> Pomo.setTotal(c, mm * 60000L));
            chip.setMinHeight(Ui.dp(c, 48));
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setOnLongClickListener(v -> {
                if (Pomo.state(c) != Pomo.IDLE) return true;
                dragFrom = idx;
                dragTo = idx;
                dragMoved = false;
                if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                v.setElevation(Ui.dp(c, 6));
                if (Anim.level(c) == Anim.OFF) {
                    v.setScaleX(1.06f);
                    v.setScaleY(1.06f);
                } else {
                    v.animate().scaleX(1.08f).scaleY(1.08f).setDuration(Anim.D_SHORT).start();
                }
                Ui.tick(v);
                return true;
            });
            chip.setOnTouchListener((v, e) -> onChipTouch(v, e, idx));
            presetRow.addView(chip);
        }
        TextView custom = Ui.chipView(c, "مخصص", v -> customDialog());
        custom.setMinHeight(Ui.dp(c, 48));
        custom.setGravity(Gravity.CENTER_VERTICAL);
        custom.setOnLongClickListener(v -> {
            presetMenu(-1);
            return true;
        });
        presetRow.addView(custom);
    }

    private boolean onChipTouch(View v, MotionEvent e, int idx) {
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN) {
            dragFrom = -1;
            dragMoved = false;
            dragX0 = e.getRawX();
            return false;
        }
        if (dragFrom != idx) return false;
        if (act == MotionEvent.ACTION_MOVE) {
            float dx = e.getRawX() - dragX0;
            if (Math.abs(dx) > ViewConfiguration.get(getContext()).getScaledTouchSlop()) dragMoved = true;
            if (dragMoved) {
                v.setTranslationX(dx);
                updateDragTarget(v);
            }
            return true;
        }
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            endDrag(v, act == MotionEvent.ACTION_UP);
            return true;
        }
        return false;
    }

    /** Works out where the dragged chip would land and slides the chips in between out of its way. */
    private void updateDragTarget(View v) {
        Context c = getContext();
        int n = presetVals.size();
        float center = v.getLeft() + v.getWidth() / 2f + v.getTranslationX();
        int best = dragFrom;
        float bd = Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            View ch = presetRow.getChildAt(i);
            float d = Math.abs(center - (ch.getLeft() + ch.getWidth() / 2f));
            if (d < bd) {
                bd = d;
                best = i;
            }
        }
        dragTo = best;
        View from = presetRow.getChildAt(dragFrom);
        float shift = from.getWidth() + Ui.dp(c, 8);
        for (int i = 0; i < n; i++) {
            if (i == dragFrom) continue;
            View ch = presetRow.getChildAt(i);
            boolean between = (dragTo > dragFrom && i > dragFrom && i <= dragTo) || (dragTo < dragFrom && i < dragFrom && i >= dragTo);
            float t = between ? (ch.getLeft() > from.getLeft() ? -shift : shift) : 0f;
            if (ch.getTranslationX() == t) continue;
            if (Anim.level(c) == Anim.OFF) ch.setTranslationX(t);
            else ch.animate().translationX(t).setDuration(Anim.D_TAP).start();
        }
    }

    private void endDrag(View v, boolean commit) {
        int from = dragFrom, to = dragTo;
        boolean moved = dragMoved;
        dragFrom = -1;
        dragTo = -1;
        dragMoved = false;
        v.animate().cancel();
        v.setScaleX(1f);
        v.setScaleY(1f);
        v.setTranslationX(0f);
        v.setElevation(0f);
        for (int i = 0; i < presetRow.getChildCount(); i++) {
            View ch = presetRow.getChildAt(i);
            ch.animate().cancel();
            ch.setTranslationX(0f);
        }
        if (!commit || from < 0) return;
        if (moved && to != from && to >= 0) {
            Integer val = presetVals.remove(from);
            presetVals.add(to, val);
            savePresets(getContext(), presetMode, presetVals);
            buildPresets(presetMode);
        } else if (!moved) {
            presetMenu(from);
        }
    }

    /** Long press without moving: edit or delete the chip. Long press on "custom": add a chip or restore the defaults. */
    private void presetMenu(final int idx) {
        final Context c = getContext();
        if (Pomo.state(c) != Pomo.IDLE) return;
        final int mode = presetMode;
        final String[] labels = idx >= 0
                ? new String[]{"تعديل المدة", "حذف", "إضافة مدة", "استعادة الافتراضي"}
                : new String[]{"إضافة مدة", "استعادة الافتراضي"};
        Pick.choose(c, "المدد السريعة", labels, -1, w -> {
            int act = idx >= 0 ? w : (w == 0 ? 2 : 3);
            if (act == 0) {
                askMinutes("تعديل المدة", presetVals.get(idx), v -> {
                    List<Integer> l = new ArrayList<>(presetVals);
                    if (l.contains(v) && l.get(idx) != v) l.remove(idx);
                    else l.set(idx, v);
                    savePresets(c, mode, l);
                    buildPresets(mode);
                });
            } else if (act == 1) {
                List<Integer> l = new ArrayList<>(presetVals);
                l.remove(idx);
                if (l.isEmpty()) Store.putS(c, "pre_" + mode, "");
                else savePresets(c, mode, l);
                buildPresets(mode);
            } else if (act == 2) {
                if (presetVals.size() >= 12) {
                    Ui.toast(c, "وصلت للحد الأقصى من المدد");
                    return;
                }
                askMinutes("مدة جديدة", 25, v -> {
                    List<Integer> l = new ArrayList<>(presetVals);
                    if (!l.contains(v)) l.add(v);
                    savePresets(c, mode, l);
                    buildPresets(mode);
                });
            } else {
                Store.putS(c, "pre_" + mode, "");
                buildPresets(mode);
            }
        });
    }

    private void askMinutes(CharSequence title, int mins, final Ui.IntCb cb) {
        final Context c = getContext();
        final WheelView h = new WheelView(c);
        final WheelView m = new WheelView(c);
        h.setItems(Wheels.range(0, 9, true));
        m.setItems(Wheels.range(0, 59, true));
        h.setUnit("س");
        m.setUnit("د");
        m.setLoop(true);
        h.setIndex(Math.min(9, mins / 60));
        m.setIndex(mins % 60);
        new Dlg(c).setTitle(title).setView(Wheels.group(c, h, m))
                .setPositiveButton("تم", (d, w) -> cb.on(Math.max(1, Math.min(600, h.getIndex() * 60 + m.getIndex()))))
                .setNegativeButton(R.string.cancel, null).show();
    }

    private void customDialog() {
        final Context c = getContext();
        if (Pomo.state(c) != Pomo.IDLE) return;
        int mins = (int) (Pomo.total(c) / 60000L);
        askMinutes("مدة الجلسة", Math.min(599, mins), v -> Pomo.setTotal(c, v * 60000L));
    }

    private void onPlay() {
        Context c = getContext();
        Ui.tick(playBtn);
        int st = Pomo.state(c);
        if (st == Pomo.RUNNING) {
            if (Pomo.strict(c)) {
                openStrict();
                return;
            }
            Pomo.pause(c);
            return;
        }
        boolean strict = st == Pomo.IDLE && Pomo.mode(c) == Pomo.FOCUS && Store.b(c, "strict", false);
        Pomo.start(c, strict);
        if (strict) openStrict();
    }

    private void openStrict() {
        Context c = getContext();
        if (c instanceof Activity) Ui.openZoom((Activity) c, new Intent(c, StrictActivity.class));
    }

    private void onReset() {
        final Context c = getContext();
        if (Pomo.state(c) == Pomo.IDLE) {
            Pomo.restoreDefault(c);
            return;
        }
        Pick.confirm(c, "إلغاء الجلسة", "بدك تلغي الجلسة الحالية؟", "إلغاء الجلسة", () -> {
            Ui.tick(playBtn);
            Pomo.reset(c);
            Pomo.restoreDefault(c);
        });
    }

    private void toggleSound() {
        Context c = getContext();
        boolean on = !Store.b(c, "sound", true);
        Store.putB(c, "sound", on);
        Ui.toast(c, on ? "صوت التنبيه شغّال" : "صوت التنبيه مكتوم (اهتزاز فقط)");
        refresh();
    }

    private void toggleStrict() {
        Context c = getContext();
        boolean on = !Store.b(c, "strict", false);
        Store.putB(c, "strict", on);
        Ui.toast(c, on ? "الوضع الصارم شغّال: الجلسة الجاية بتقفل عليك" : "الوضع الصارم مطفي");
        refresh();
    }

    /** Bottom sheet that links the next session to a subject (tab 0) or to a task (tab 1). */
    private void linkSheet(int startTab) {
        final Context c = getContext();
        final LinearLayout root = new LinearLayout(c);
        root.setOrientation(VERTICAL);
        root.setPadding(0, Ui.dp(c, 14), 0, Ui.dp(c, 12));
        final LinearLayout list = new LinearLayout(c);
        list.setOrientation(VERTICAL);
        final ScrollView lsv = new ScrollView(c);
        lsv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        lsv.addView(list, new ViewGroup.LayoutParams(-1, -2));
        final AlertDialog[] box = new AlertDialog[1];
        LinearLayout seg = Ui.segmented(c, new CharSequence[]{"مادة", "مهمة"}, startTab, idx -> fillSheet(list, lsv, idx, box));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.setMargins(Ui.dp(c, 16), 0, Ui.dp(c, 16), Ui.dp(c, 8));
        root.addView(seg, sl);
        root.addView(lsv, new LinearLayout.LayoutParams(-1, -2));
        fillSheet(list, lsv, startTab, box);
        AlertDialog d = new Dlg(c).setView(root).create();
        box[0] = d;
        d.show();
        Window w = d.getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(-1, -2);
            w.setBackgroundDrawable(Ui.groupShape(c, true, false, R.color.surface));
            if (Anim.level(c) != Anim.OFF) w.setWindowAnimations(R.style.SheetDialogAnim);
        }
    }

    private void fillSheet(LinearLayout list, ScrollView lsv, int tab, final AlertDialog[] box) {
        final Context c = getContext();
        list.removeAllViews();
        int rows = 0;
        if (tab == 0) {
            final List<Subject> subs = Subject.all(c);
            for (final Subject sb : subs) {
                list.addView(sheetRow(c, sb.name, sb.color, sb.id == Pomo.subject(c), v -> {
                    Pomo.setSubject(c, sb.id);
                    if (box[0] != null) box[0].dismiss();
                }));
                rows++;
            }
            list.addView(sheetRow(c, "بدون مادة", 0, Pomo.subject(c) == 0, v -> {
                Pomo.setSubject(c, 0);
                if (box[0] != null) box[0].dismiss();
            }));
            list.addView(sheetRow(c, "＋ مادة جديدة", 0, false, v -> {
                if (box[0] != null) box[0].dismiss();
                SubjectsActivity.edit(c, null, id -> {
                    if (id > 0) Pomo.setSubject(c, id);
                });
            }));
            rows += 2;
        } else {
            for (final Task t : Task.sorted(c)) {
                if (t.done) continue;
                int col = t.subjectId > 0 ? Subject.color(c, t.subjectId) : 0;
                list.addView(sheetRow(c, t.title, col, t.id == Pomo.task(c), v -> {
                    Pomo.setTask(c, t.id, t.subjectId);
                    if (box[0] != null) box[0].dismiss();
                }));
                rows++;
            }
            list.addView(sheetRow(c, "بدون مهمة", 0, Pomo.task(c) == 0, v -> {
                Pomo.setTask(c, 0, Pomo.subject(c));
                if (box[0] != null) box[0].dismiss();
            }));
            rows++;
        }
        int maxH = Math.round(c.getResources().getDisplayMetrics().heightPixels * 0.5f);
        int want = Ui.dp(c, 54) * rows;
        ViewGroup.LayoutParams lp = lsv.getLayoutParams();
        lp.height = want > maxH ? maxH : ViewGroup.LayoutParams.WRAP_CONTENT;
        lsv.setLayoutParams(lp);
    }

    private static View sheetRow(Context c, CharSequence label, int dot, boolean on, View.OnClickListener l) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(c, 54));
        row.setPaddingRelative(Ui.dp(c, 22), Ui.dp(c, 8), Ui.dp(c, 22), Ui.dp(c, 8));
        if (dot != 0) {
            View d = new View(c);
            d.setBackground(Ui.oval(dot));
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(Ui.dp(c, 12), Ui.dp(c, 12));
            dp.setMarginEnd(Ui.dp(c, 12));
            row.addView(d, dp);
        }
        TextView t = Ui.text(c, label, 17, R.color.text_primary);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        if (on) {
            android.widget.ImageView ck = new android.widget.ImageView(c);
            ck.setImageResource(R.drawable.ic_check);
            ck.setImageTintList(ColorStateList.valueOf(Ui.color(c, R.color.accent)));
            row.addView(ck, new LinearLayout.LayoutParams(Ui.dp(c, 22), Ui.dp(c, 22)));
        }
        row.setOnClickListener(l);
        Ui.ripple(c, row);
        return row;
    }

    // ------------------------------------------------------------------ home summary

    private void buildSummary(Context c, LinearLayout col) {
        summary = new LinearLayout(c);
        summary.setOrientation(VERTICAL);
        summary.setBackground(Ui.rect(Ui.color(c, R.color.surface), Ui.dpf(c, 16)));
        summary.setPadding(Ui.dp(c, 16), Ui.dp(c, 12), Ui.dp(c, 16), Ui.dp(c, 12));
        sumTasks = Ui.text(c, "", 14, R.color.text_primary);
        sumGoal = Ui.text(c, "", 14, R.color.text_primary);
        sumNext = Ui.text(c, "", 13, R.color.text_secondary);
        sumExam = Ui.text(c, "", 13, R.color.warn);
        LinearLayout top = new LinearLayout(c);
        top.setOrientation(HORIZONTAL);
        top.addView(sumTasks, new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(sumGoal, new LinearLayout.LayoutParams(-2, -2));
        summary.addView(top, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(HORIZONTAL);
        bar.setWeightSum(1f);
        bar.setBackground(Ui.rect(Ui.color(c, R.color.neutral_soft), Ui.dpf(c, 4)));
        goalFill = new View(c);
        goalFill.setBackground(Ui.rect(Ui.color(c, R.color.accent), Ui.dpf(c, 4)));
        bar.addView(goalFill, new LinearLayout.LayoutParams(0, -1, 0f));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, Ui.dp(c, 6));
        bp.topMargin = Ui.dp(c, 8);
        summary.addView(bar, bp);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2);
        nl.topMargin = Ui.dp(c, 8);
        summary.addView(sumNext, nl);
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-2, -2);
        el.topMargin = Ui.dp(c, 2);
        summary.addView(sumExam, el);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.bottomMargin = Ui.dp(c, 10);
        col.addView(summary, sl);
    }

    private void showSummary(Context c) {
        int total = 0, done = 0;
        for (Task t : Task.all(c)) {
            if (t.due > 0 && Fmt.daysFromToday(t.due) == 0) {
                total++;
                if (t.done) done++;
            }
        }
        sumTasks.setPaddingRelative(Ui.dp(c, 12), 0, 0, 0);
        sumTasks.setText(total == 0 ? "ما في مهام لليوم" : Fmt.n(c, "مهام اليوم: " + done + " من " + total));
        int min = StudyLog.todayMinutes(c);
        int goal = Math.max(1, Store.i(c, "goal_min", 120));
        sumGoal.setText(Fmt.n(c, Fmt.dur(min) + " / " + Fmt.dur(goal)));
        LinearLayout.LayoutParams gp = (LinearLayout.LayoutParams) goalFill.getLayoutParams();
        float p = Math.max(0f, Math.min(1f, min / (float) goal));
        if (gp.weight != p) {
            gp.weight = p;
            goalFill.setLayoutParams(gp);
        }
        Block nb = Block.next(c, false);
        if (nb == null) {
            sumNext.setVisibility(GONE);
        } else {
            sumNext.setVisibility(VISIBLE);
            boolean today = nb.day == Fmt.dow(System.currentTimeMillis()) && Block.minutesUntil(nb) < 1440;
            sumNext.setText(Fmt.n(c, "الجلسة الجاية: " + nb.title(c) + " · " + (today ? "اليوم" : Fmt.DAYS[nb.day]) + " " + Fmt.minOfDay(c, nb.start)));
        }
        List<Exam> ex = Exam.upcoming(c);
        if (ex.isEmpty()) {
            sumExam.setVisibility(GONE);
        } else {
            Exam e = ex.get(0);
            sumExam.setVisibility(VISIBLE);
            sumExam.setText("\uD83D\uDCDD امتحان " + Subject.name(c, e.subjectId) + " " + Fmt.dayWord(c, Fmt.daysFromToday(e.date)));
        }
    }
}
