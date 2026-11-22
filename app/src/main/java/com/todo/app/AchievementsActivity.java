package com.todo.app;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/** Badges, points and level, weekly challenges and the robot accessories they unlock. */
public class AchievementsActivity extends SheetActivity {
    static final int ACC_HAT = 1, ACC_BOWTIE = 2, ACC_HEADPHONES = 4;
    private static final int[] TIER_POINTS = {10, 25, 50, 100, 200};
    private static final int POINTS_PER_LEVEL = 120;
    private static final int CHALLENGE_POINTS = 30;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("إنجازاتي", "", null, "تم", v -> finish());

        int sessions = StudyLog.totalSessions(this);
        int hours = StudyLog.totalMinutes(this) / 60;
        int streak = StudyLog.streak(this);
        claimChallenges(this);
        unlockAccessories(this);

        LinearLayout top = addGroup();
        addLevelCard(top);

        body.addView(Ui.sectionTitle(this, "تحديات هالأسبوع"));
        addChallenges(addGroup());

        int done = 0, all = 0;
        int[] r;

        body.addView(Ui.sectionTitle(this, "الجلسات"));
        LinearLayout g1 = addGroup();
        r = group(g1, R.drawable.ic_check_circle, "جلسات مكتملة", sessions, new int[]{1, 10, 50, 100, 300}, "");
        done += r[0];
        all += r[1];

        body.addView(Ui.sectionTitle(this, "وقت الدراسة"));
        LinearLayout g2 = addGroup();
        r = group(g2, R.drawable.ic_timer, "ساعات دراسة", hours, new int[]{1, 10, 50, 100, 250}, " س");
        done += r[0];
        all += r[1];

        body.addView(Ui.sectionTitle(this, "الالتزام"));
        LinearLayout g3 = addGroup();
        r = group(g3, R.drawable.ic_flag, "أيام متتالية", streak, new int[]{3, 7, 14, 30, 60}, " يوم");
        done += r[0];
        all += r[1];
        r = group(g3, R.drawable.ic_lock, "جلسات صارمة", StudyLog.strictSessions(this), new int[]{1, 10, 25, 50}, "");
        done += r[0];
        all += r[1];
        r = group(g3, R.drawable.ic_calendar, "أيام نشطة بآخر ٣٠ يوم", activeDays(this, 30), new int[]{5, 15, 25}, " يوم");
        done += r[0];
        all += r[1];

        body.addView(Ui.sectionTitle(this, "المهام"));
        LinearLayout g5 = addGroup();
        r = group(g5, R.drawable.ic_check, "مهام منجزة", tasksDone(this), new int[]{1, 10, 50, 200}, "");
        done += r[0];
        all += r[1];

        body.addView(Ui.sectionTitle(this, "المراجعة"));
        LinearLayout g4 = addGroup();
        r = group(g4, R.drawable.ic_cards, "بطاقات متراجعة", Cards.reviewedTotal(this), new int[]{20, 100, 300, 1000}, "");
        done += r[0];
        all += r[1];

        body.addView(Ui.sectionTitle(this, "إكسسوارات الروبوت"));
        addAccessories(addGroup(), sessions, streak, hours);

        Store.putI(this, "ach_done", done);
        body.addView(Ui.footnote(this, Fmt.n(this, "فتحت " + done + " من " + all + " إنجاز")));
    }

    // ------------------------------------------------------------------ points and level

    /** Points from every unlocked badge level plus the weekly challenge bonuses already claimed. */
    static int totalPoints(Context c) {
        int pts = Store.i(c, "ach_bonus", 0);
        pts += tierPoints(StudyLog.totalSessions(c), new int[]{1, 10, 50, 100, 300});
        pts += tierPoints(StudyLog.totalMinutes(c) / 60, new int[]{1, 10, 50, 100, 250});
        pts += tierPoints(StudyLog.streak(c), new int[]{3, 7, 14, 30, 60});
        pts += tierPoints(StudyLog.strictSessions(c), new int[]{1, 10, 25, 50});
        pts += tierPoints(activeDays(c, 30), new int[]{5, 15, 25});
        pts += tierPoints(tasksDone(c), new int[]{1, 10, 50, 200});
        pts += tierPoints(Cards.reviewedTotal(c), new int[]{20, 100, 300, 1000});
        return pts;
    }

    static int levelOf(int points) {
        return 1 + points / POINTS_PER_LEVEL;
    }

    private static int tierPoints(int value, int[] levels) {
        int p = 0;
        for (int i = 0; i < levels.length; i++) if (value >= levels[i]) p += TIER_POINTS[Math.min(i, TIER_POINTS.length - 1)];
        return p;
    }

    static int tasksDone(Context c) {
        int n = 0;
        for (Task t : Task.all(c)) if (t.done) n++;
        return n;
    }

    static int activeDays(Context c, int days) {
        int n = 0;
        for (int m : StudyLog.lastDays(c, days)) if (m > 0) n++;
        return n;
    }

    private void addLevelCard(LinearLayout g) {
        int pts = totalPoints(this);
        int lv = levelOf(pts);
        int into = pts % POINTS_PER_LEVEL;
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        TextView title = Ui.text(this, Fmt.n(this, "المستوى " + lv), 24, R.color.text_primary);
        title.setTypeface(Ui.medium());
        card.addView(title);
        TextView sub = Ui.text(this, Fmt.n(this, pts + " نقطة · " + (POINTS_PER_LEVEL - into) + " للمستوى الجاي"), 14, R.color.text_secondary);
        card.addView(sub);
        View track = new View(this);
        track.setBackground(Ui.rect(Ui.color(this, R.color.neutral_soft), Ui.dpf(this, 4)));
        final View fill = new View(this);
        fill.setBackground(Ui.rect(Ui.color(this, R.color.accent), Ui.dpf(this, 4)));
        android.widget.FrameLayout bar = new android.widget.FrameLayout(this);
        bar.addView(track, new android.widget.FrameLayout.LayoutParams(-1, Ui.dp(this, 8)));
        final float frac = into / (float) POINTS_PER_LEVEL;
        android.widget.FrameLayout.LayoutParams fl = new android.widget.FrameLayout.LayoutParams(0, Ui.dp(this, 8));
        bar.addView(fill, fl);
        bar.post(() -> {
            android.widget.FrameLayout.LayoutParams p = (android.widget.FrameLayout.LayoutParams) fill.getLayoutParams();
            p.width = Math.round(bar.getWidth() * frac);
            fill.setLayoutParams(p);
        });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.topMargin = Ui.dp(this, 12);
        card.addView(bar, bl);
        g.addView(card);
    }

    // ------------------------------------------------------------------ weekly challenges

    private static int weekKey() {
        Calendar cal = Calendar.getInstance();
        cal.setFirstDayOfWeek(Calendar.SATURDAY);
        return cal.get(Calendar.YEAR) * 100 + cal.get(Calendar.WEEK_OF_YEAR);
    }

    /** {minutes studied, active days, tasks finished} over the last 7 days. */
    private static int[] weekStats(Context c) {
        int[] d = StudyLog.lastDays(c, 7);
        int minutes = 0, active = 0;
        for (int m : d) {
            minutes += m;
            if (m > 0) active++;
        }
        long since = System.currentTimeMillis() - 7L * 86400000L;
        int tasks = 0;
        for (Task t : Task.all(c)) if (t.done && t.doneAt >= since) tasks++;
        return new int[]{minutes, active, tasks};
    }

    private static final int[] GOALS = {300, 5, 5};

    /** Adds the bonus once per week for each challenge that is complete. */
    static void claimChallenges(Context c) {
        int[] s = weekStats(c);
        int key = weekKey();
        int claimed = Store.i(c, "ach_wk_" + key, 0);
        int added = 0;
        for (int i = 0; i < 3; i++) {
            if (s[i] >= GOALS[i] && (claimed & (1 << i)) == 0) {
                claimed |= 1 << i;
                added += CHALLENGE_POINTS;
            }
        }
        if (added > 0) {
            Store.putI(c, "ach_wk_" + key, claimed);
            Store.putI(c, "ach_bonus", Store.i(c, "ach_bonus", 0) + added);
        }
    }

    private void addChallenges(LinearLayout g) {
        int[] s = weekStats(this);
        String[] names = {"ادرس ٥ ساعات", "ادرس ٥ أيام", "خلّص ٥ مهام"};
        int[] icons = {R.drawable.ic_timer, R.drawable.ic_calendar, R.drawable.ic_check_circle};
        for (int i = 0; i < 3; i++) {
            boolean ok = s[i] >= GOALS[i];
            String shown;
            if (ok) shown = "\u2713 +" + CHALLENGE_POINTS;
            else if (i == 0) shown = Fmt.n(this, Fmt.dur(s[i]) + " / " + Fmt.dur(GOALS[i]));
            else shown = Fmt.n(this, s[i] + " / " + GOALS[i]);
            Ui.addRow(g, Ui.row(this, icons[i], ok ? R.color.ok : R.color.warn, names[i], shown, false, null), true);
        }
    }

    // ------------------------------------------------------------------ accessories

    /** Unlocks the robot accessories the badges earn. Never removes one. */
    static void unlockAccessories(Context c) {
        int mask = Store.i(c, "accessories", 0);
        int now = mask;
        if (StudyLog.totalSessions(c) >= 10) now |= ACC_HAT;
        if (StudyLog.streak(c) >= 7) now |= ACC_BOWTIE;
        if (StudyLog.totalMinutes(c) / 60 >= 10) now |= ACC_HEADPHONES;
        if (now != mask) Store.putI(c, "accessories", now);
    }

    private void addAccessories(LinearLayout g, int sessions, int streak, int hours) {
        int mask = Store.i(this, "accessories", 0);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_trophy, (mask & ACC_HAT) != 0 ? R.color.ok : R.color.text_hint, "قبعة",
                (mask & ACC_HAT) != 0 ? "\u2713" : Fmt.n(this, Math.min(sessions, 10) + " / 10 جلسات"), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_flag, (mask & ACC_BOWTIE) != 0 ? R.color.ok : R.color.text_hint, "ربطة عنق",
                (mask & ACC_BOWTIE) != 0 ? "\u2713" : Fmt.n(this, Math.min(streak, 7) + " / 7 أيام"), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_headphones, (mask & ACC_HEADPHONES) != 0 ? R.color.ok : R.color.text_hint, "سماعات",
                (mask & ACC_HEADPHONES) != 0 ? "\u2713" : Fmt.n(this, Math.min(hours, 10) + " / 10 ساعات"), false, null), true);
    }

    /** One row per level; returns {unlocked, total}. */
    private int[] group(LinearLayout g, int icon, String title, int value, int[] levels, String unit) {
        int unlocked = 0;
        for (int lv : levels) {
            boolean ok = value >= lv;
            if (ok) unlocked++;
            String shown = ok ? "\u2713" : Fmt.n(this, Math.min(value, lv) + " / " + lv);
            Ui.addRow(g, Ui.row(this, icon, ok ? R.color.ok : R.color.text_hint, Fmt.n(this, title + " " + lv + unit), shown, false, null), true);
        }
        return new int[]{unlocked, levels.length};
    }
}
