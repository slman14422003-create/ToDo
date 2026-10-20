package com.todo.app;

import android.os.Bundle;
import android.widget.LinearLayout;

/** Badges computed from the study log, the flashcards and the strict sessions. */
public class AchievementsActivity extends SheetActivity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("إنجازاتي", "", null, "تم", v -> finish());

        int done = 0, all = 0;
        int[] r;

        body.addView(Ui.sectionTitle(this, "الجلسات"));
        LinearLayout g1 = addGroup();
        r = group(g1, R.drawable.ic_check_circle, "جلسات مكتملة", StudyLog.totalSessions(this), new int[]{1, 10, 50, 100, 300}, "");
        done += r[0];
        all += r[1];

        body.addView(Ui.sectionTitle(this, "وقت الدراسة"));
        LinearLayout g2 = addGroup();
        r = group(g2, R.drawable.ic_timer, "ساعات دراسة", StudyLog.totalMinutes(this) / 60, new int[]{1, 10, 50, 100, 250}, " س");
        done += r[0];
        all += r[1];

        body.addView(Ui.sectionTitle(this, "الالتزام"));
        LinearLayout g3 = addGroup();
        r = group(g3, R.drawable.ic_flag, "أيام متتالية", StudyLog.streak(this), new int[]{3, 7, 14, 30, 60}, " يوم");
        done += r[0];
        all += r[1];
        r = group(g3, R.drawable.ic_lock, "جلسات صارمة", StudyLog.strictSessions(this), new int[]{1, 10, 25, 50}, "");
        done += r[0];
        all += r[1];

        body.addView(Ui.sectionTitle(this, "المراجعة"));
        LinearLayout g4 = addGroup();
        r = group(g4, R.drawable.ic_cards, "بطاقات متراجعة", Cards.reviewedTotal(this), new int[]{20, 100, 300, 1000}, "");
        done += r[0];
        all += r[1];

        Store.putI(this, "ach_done", done);
        body.addView(Ui.footnote(this, Fmt.n(this, "فتحت " + done + " من " + all + " إنجاز")));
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
