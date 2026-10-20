package com.todo.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** The timer: ring of ticks with a growing blue band, the time, a line of encouragement and the three round buttons. */
final class TimerTab extends TabView {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Header header;
    private final ImageButton strictBtn;
    private final TextView banner;
    private final LinearLayout seg;
    private final LinearLayout presetRow;
    private final FocusDial dial;
    private final TextView timeText;
    private final TextView phraseText;
    private final TextView subjectChip;
    private final TextView taskText;
    private final TextView infoText;
    private final ImageButton playBtn;
    private final ImageButton bellBtn;
    private final ImageButton resetBtn;
    private final LinearLayout stack;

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
        header = new Header(c, "المؤقت");
        strictBtn = header.addButton(R.drawable.ic_lock, R.string.cd_strict, false, v -> toggleStrict());
        header.addButton(R.drawable.ic_clock, R.string.cd_standby, false,
                v -> Ui.openZoom((Activity) c, new Intent(c, StandByActivity.class)));
        header.addButton(R.drawable.ic_chart, R.string.cd_stats, false,
                v -> c.startActivity(new Intent(c, StatsActivity.class)));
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

        int sw = c.getResources().getDisplayMetrics().widthPixels;
        int size = Math.min(sw - Ui.dp(c, 56), Ui.dp(c, 320));
        FrameLayout dialBox = new FrameLayout(c);
        dial = new FocusDial(c);
        dialBox.addView(dial, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, size);
        dl.topMargin = Ui.dp(c, 14);
        col.addView(dialBox, dl);

        timeText = Ui.tabular(Ui.text(c, "00:25:00", 44, R.color.text_primary));
        timeText.setTypeface(Ui.light());
        timeText.setGravity(Gravity.CENTER);
        timeText.setOnClickListener(v -> {
            if (Pomo.state(c) == Pomo.IDLE) customDialog();
        });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = Ui.dp(c, 16);
        col.addView(timeText, tl);

        phraseText = Ui.text(c, "", 17, R.color.text_secondary);
        phraseText.setGravity(Gravity.CENTER);
        phraseText.setMinLines(2);
        phraseText.setMaxLines(3);
        phraseText.setOnClickListener(v -> phrase(true));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, -2);
        pl.topMargin = Ui.dp(c, 6);
        col.addView(phraseText, pl);

        subjectChip = new TextView(c);
        subjectChip.setTextSize(14);
        subjectChip.setTypeface(Ui.medium());
        subjectChip.setTextColor(Ui.color(c, R.color.text_primary));
        subjectChip.setBackground(Ui.rect(Ui.color(c, R.color.neutral_soft), Ui.dpf(c, 100)));
        subjectChip.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 8));
        subjectChip.setOnClickListener(v -> pickSubject());
        Ui.press(c, subjectChip);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
        cl.topMargin = Ui.dp(c, 10);
        col.addView(subjectChip, cl);

        taskText = Ui.text(c, "", 13, R.color.accent);
        taskText.setGravity(Gravity.CENTER);
        taskText.setOnClickListener(v -> {
            Store.putI(c, "t_task", 0);
            refresh();
        });
        LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(-2, -2);
        kl.topMargin = Ui.dp(c, 6);
        col.addView(taskText, kl);

        infoText = Ui.text(c, "", 13, R.color.text_secondary);
        infoText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(-2, -2);
        il.topMargin = Ui.dp(c, 6);
        col.addView(infoText, il);

        View spacer = new View(c);
        col.addView(spacer, new LinearLayout.LayoutParams(0, 0, 1f));

        LinearLayout controls = new LinearLayout(c);
        controls.setOrientation(HORIZONTAL);
        controls.setGravity(Gravity.CENTER);
        controls.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        bellBtn = Ui.iconButton(c, R.drawable.ic_bell, R.string.cd_sound, false, v -> toggleSound());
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
        LinearLayout.LayoutParams ctl = new LinearLayout.LayoutParams(-1, -2);
        ctl.topMargin = Ui.dp(c, 18);
        col.addView(controls, ctl);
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
        dial.setProgress(Pomo.progress(c));
        timeText.setText(Fmt.n(c, Fmt.clock(rem)));
        playBtn.setImageResource(st == Pomo.RUNNING ? R.drawable.ic_pause_fill : R.drawable.ic_play_fill);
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

    private void buildPresets(int mode) {
        Context c = getContext();
        presetMode = mode;
        presetRow.removeAllViews();
        int[] mins = mode == Pomo.FOCUS ? new int[]{15, 25, 30, 45, 50, 60, 90}
                : mode == Pomo.SHORT ? new int[]{3, 5, 10} : new int[]{15, 20, 30};
        for (int m : mins) {
            final int mm = m;
            presetRow.addView(Ui.chipView(c, Fmt.n(c, mm + " د"), v -> Pomo.setTotal(c, mm * 60000L)));
        }
        presetRow.addView(Ui.chipView(c, "مخصص", v -> customDialog()));
    }

    private void customDialog() {
        final Context c = getContext();
        if (Pomo.state(c) != Pomo.IDLE) return;
        int mins = (int) (Pomo.total(c) / 60000L);
        final WheelView h = new WheelView(c);
        final WheelView m = new WheelView(c);
        h.setItems(Wheels.range(0, 5, true));
        m.setItems(Wheels.range(0, 59, true));
        h.setUnit("س");
        m.setUnit("د");
        m.setLoop(true);
        h.setIndex(Math.min(5, mins / 60));
        m.setIndex(mins % 60);
        new Dlg(c).setTitle("مدة الجلسة").setView(Wheels.group(c, h, m))
                .setPositiveButton("تم", (d, w) -> {
                    int tot = h.getIndex() * 60 + m.getIndex();
                    if (tot < 1) tot = 1;
                    Pomo.setTotal(c, tot * 60000L);
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    private void onPlay() {
        Context c = getContext();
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

    private void pickSubject() {
        final Context c = getContext();
        final List<Subject> subs = Subject.all(c);
        if (subs.isEmpty()) {
            SubjectsActivity.edit(c, null, id -> {
                if (id > 0) Pomo.setSubject(c, id);
            });
            return;
        }
        final String[] labels = new String[subs.size() + 2];
        int cur = 0;
        for (int i = 0; i < subs.size(); i++) {
            labels[i] = subs.get(i).name;
            if (subs.get(i).id == Pomo.subject(c)) cur = i;
        }
        labels[subs.size()] = "بدون مادة";
        labels[subs.size() + 1] = "＋ مادة جديدة";
        if (Pomo.subject(c) == 0) cur = subs.size();
        Pick.choose(c, "المادة", labels, cur, w -> {
            if (w < subs.size()) Pomo.setSubject(c, subs.get(w).id);
            else if (w == subs.size()) Pomo.setSubject(c, 0);
            else SubjectsActivity.edit(c, null, id -> {
                    if (id > 0) Pomo.setSubject(c, id);
                });
        });
    }
}
