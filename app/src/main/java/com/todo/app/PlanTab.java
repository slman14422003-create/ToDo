package com.todo.app;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The university study plan, drawn in one of four layouts chosen by the student: week grid, day agenda, timeline, by subject. */
final class PlanTab extends TabView {
    private final Header header;
    private final ScrollView sv;
    private final LinearLayout content;
    private int selDay = Fmt.dow(System.currentTimeMillis());

    PlanTab(Context c, Host h) {
        super(c, h);
        header = new Header(c, "البرنامج");
        header.addButton(R.drawable.ic_sliders, R.string.cd_prefs, false, v -> c.startActivity(new Intent(c, PlanPrefsActivity.class)));
        header.addButton(R.drawable.ic_add, R.string.cd_add, true, v -> menu());
        addView(header, new LayoutParams(-1, -2));
        sv = new ScrollView(c);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setClipToPadding(false);
        content = new LinearLayout(c);
        content.setOrientation(VERTICAL);
        content.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 24));
        sv.addView(content, new ViewGroup.LayoutParams(-1, -2));
        addView(sv, new LayoutParams(-1, 0, 1f));
        header.bindScroll(sv);
    }

    @Override
    void scrollToTop() {
        sv.smoothScrollTo(0, 0);
    }

    @Override
    ViewGroup enterTarget() {
        return content;
    }

    // ------------------------------------------------------------------ menu

    private void menu() {
        final Context c = getContext();
        String[] items = {"جلسة دراسة جديدة", "محاضرة جديدة", "امتحان جديد", "موادي (إضافة وحذف)", "مسح كل البرنامج"};
        Pick.choose(c, "إضافة", items, -1, w -> {
            switch (w) {
                case 0:
                    editBlock(0, Block.STUDY);
                    break;
                case 1:
                    editBlock(0, Block.LECTURE);
                    break;
                case 2:
                    addExam(c);
                    break;
                case 3:
                    c.startActivity(new Intent(c, SubjectsActivity.class));
                    break;
                default:
                    clearAll(c);
                    break;
            }
        });
    }

    private void clearAll(final Context c) {
        Pick.confirm(c, "مسح كل البرنامج", "كل الجلسات والمحاضرات رح تنمسح. المواد والامتحانات بتبقى.", "مسح", () -> {
            final List<Block> old = Block.all(c);
            Block.replaceAll(c, new ArrayList<Block>());
            host.undo("انمسح البرنامج", () -> Block.replaceAll(c, old));
        });
    }

    private void editBlock(int id, int type) {
        Context c = getContext();
        c.startActivity(new Intent(c, BlockEditActivity.class).putExtra("id", id).putExtra("type", type));
    }

    private void editBlockAt(int day, int start, int type) {
        Context c = getContext();
        c.startActivity(new Intent(c, BlockEditActivity.class).putExtra("id", 0).putExtra("type", type)
                .putExtra("day", day).putExtra("start", start));
    }

    static void addExam(final Context c) {
        final List<Subject> subs = Subject.all(c);
        if (subs.isEmpty()) {
            Ui.toast(c, "أضف موادك أول");
            c.startActivity(new Intent(c, SubjectsActivity.class));
            return;
        }
        String[] names = new String[subs.size()];
        for (int i = 0; i < names.length; i++) names[i] = subs.get(i).name;
        Pick.choose(c, "امتحان أي مادة؟", names, -1, w -> {
            final Subject s = subs.get(w);
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_MONTH, 7);
            DatePickerDialog d = new DatePickerDialog(c, (view, y, m, day) -> {
                Calendar x = Calendar.getInstance();
                x.set(y, m, day, 0, 0, 0);
                x.set(Calendar.MILLISECOND, 0);
                Exam e = new Exam();
                e.subjectId = s.id;
                e.date = x.getTimeInMillis();
                Exam.save(c, e);
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
            d.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
            d.show();
        });
    }

    // ------------------------------------------------------------------ rendering

    @Override
    void refresh() {
        final Context c = getContext();
        content.removeAllViews();
        List<Block> blocks = Block.sorted(c);
        int style = Math.max(0, Math.min(3, Store.i(c, "p_style", 1)));

        List<Exam> exams = Exam.upcoming(c);
        if (blocks.isEmpty()) {
            header.setSubtitle("");
        } else {
            int study = 0;
            for (Block b : blocks) if (b.type != Block.LECTURE && b.type != Block.OTHER) study += b.end - b.start;
            header.setSubtitle(Fmt.n(c, "وقت الدراسة بالأسبوع: " + Fmt.dur(study)));
        }

        if (!exams.isEmpty()) {
            HorizontalScrollView hs = new HorizontalScrollView(c);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(HORIZONTAL);
            row.setPadding(Ui.dp(c, 16), Ui.dp(c, 2), Ui.dp(c, 8), Ui.dp(c, 8));
            for (Exam e : exams) {
                final Exam ex = e;
                int d = Fmt.daysFromToday(e.date);
                TextView chip = Ui.chipView(c, "\uD83D\uDCDD " + Subject.name(c, e.subjectId) + " · " + Fmt.dayWord(c, d),
                        v -> Pick.confirm(c, "الامتحان", "بدك تحذف هالامتحان؟", "حذف", () -> Exam.delete(c, ex.id)));
                if (d <= 3) chip.setTextColor(Ui.color(c, R.color.bad));
                row.addView(chip);
            }
            hs.addView(row);
            content.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        }

        if (blocks.isEmpty()) {
            LinearLayout e = Ui.empty(c, R.drawable.ic_calendar, "ما في برنامج لسا",
                    "أضف موادك، وبعدين حدّد بنفسك كل مادة وبأي يوم وساعة.");
            e.setPadding(Ui.dp(c, 40), Ui.dp(c, 40), Ui.dp(c, 40), Ui.dp(c, 10));
            content.addView(e, new LinearLayout.LayoutParams(-1, -2));
            content.addView(Forms.primary(c, "أضف جلسة", v -> editBlock(0, Block.STUDY)));
            content.addView(Forms.button(c, "موادي (إضافة وحذف)", false, v -> c.startActivity(new Intent(c, SubjectsActivity.class))));
            content.addView(Forms.button(c, "جولة سريعة بالتطبيق", false, v -> c.startActivity(new Intent(c, IntroActivity.class))));
            return;
        }

        LinearLayout seg = Ui.segmented(c, new CharSequence[]{"أسبوعي", "يومي", "زمني", "بالمواد"}, style, i -> {
            Store.putI(c, "p_style", i);
            refresh();
        });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.setMargins(Ui.dp(c, 16), Ui.dp(c, 2), Ui.dp(c, 16), Ui.dp(c, 10));
        content.addView(seg, sl);

        switch (style) {
            case 1:
                renderDay(c, blocks);
                break;
            case 2:
                renderTimeline(c, blocks);
                break;
            case 3:
                renderSubjects(c, blocks);
                break;
            default:
                renderWeek(c, blocks);
                break;
        }
    }

    private void renderWeek(Context c, List<Block> blocks) {
        WeekGridView g = new WeekGridView(c);
        g.setBlocks(blocks, new WeekGridView.Cb() {
            @Override
            public void onBlock(Block b) {
                editBlock(b.id, b.type);
            }

            @Override
            public void onEmpty(int day, int startMinute) {
                editBlockAt(day, startMinute, Block.STUDY);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(Ui.dp(c, 8), 0, Ui.dp(c, 8), 0);
        content.addView(g, lp);
        content.addView(Ui.footnote(c, "اضغط على مربع لتعديله، أو على خانة فاضية لإضافة جلسة."));
    }

    private void renderDay(Context c, List<Block> blocks) {
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(HORIZONTAL);
        row.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 8), Ui.dp(c, 8));
        int today = Fmt.dow(System.currentTimeMillis());
        for (final int d : Fmt.ORDER) {
            int cnt = 0;
            for (Block b : blocks) if (b.day == d) cnt++;
            String label = Fmt.DAYS[d] + (d == today ? " •" : "") + (cnt > 0 ? Fmt.n(c, "  " + cnt) : "");
            TextView chip = Ui.chipView(c, label, v -> {
                selDay = d;
                refresh();
            });
            if (d == selDay) {
                chip.setBackground(Ui.rect(Ui.color(c, R.color.accent), Ui.dpf(c, 100)));
                chip.setTextColor(Ui.color(c, R.color.on_accent));
            }
            row.addView(chip);
        }
        hs.addView(row);
        content.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        int sessions = 0, minutes = 0;
        for (Block b : blocks) {
            if (b.day != selDay) continue;
            sessions++;
            if (b.type != Block.LECTURE && b.type != Block.OTHER) minutes += b.end - b.start;
        }
        if (sessions > 0) {
            content.addView(Ui.footnote(c, Fmt.n(c, Fmt.DAYS[selDay] + ": " + sessions + (sessions <= 2 ? " بند" : " بنود") + (minutes > 0 ? " · دراسة " + Fmt.dur(minutes) : ""))));
        }
        for (Block b : blocks) {
            if (b.day != selDay) continue;
            content.addView(blockCard(c, b));
        }
        if (sessions == 0) content.addView(Ui.footnote(c, "ما في شي بهالنهار، يوم راحة أو أضف جلسة."));
        final int dayNow = selDay;
        content.addView(Forms.button(c, "＋ أضف جلسة لهذا اليوم", false, v -> editBlockAt(dayNow, 16 * 60, Block.STUDY)));
    }

    private void renderTimeline(Context c, List<Block> blocks) {
        int today = Fmt.dow(System.currentTimeMillis());
        for (int d : Fmt.ORDER) {
            List<Block> day = new ArrayList<>();
            for (Block b : blocks) if (b.day == d) day.add(b);
            if (day.isEmpty()) continue;
            content.addView(Ui.sectionTitle(c, Fmt.DAYS[d] + (d == today ? "  ·  اليوم" : "")));
            for (int i = 0; i < day.size(); i++) {
                Block b = day.get(i);
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(HORIZONTAL);
                row.setPaddingRelative(Ui.dp(c, 20), 0, Ui.dp(c, 16), 0);
                FrameLayout rail = new FrameLayout(c);
                View lineV = new View(c);
                lineV.setBackgroundColor(Ui.color(c, R.color.stroke));
                FrameLayout.LayoutParams ll = new FrameLayout.LayoutParams(Ui.dp(c, 2), -1, Gravity.CENTER_HORIZONTAL);
                if (i == 0) ll.topMargin = Ui.dp(c, 26);
                if (i == day.size() - 1) ll.bottomMargin = Ui.dp(c, 40);
                rail.addView(lineV, ll);
                View dot = new View(c);
                int col = b.subjectId > 0 ? Subject.color(c, b.subjectId) : Ui.color(c, R.color.text_hint);
                dot.setBackground(Ui.oval(col));
                rail.addView(dot, new FrameLayout.LayoutParams(Ui.dp(c, 14), Ui.dp(c, 14), Gravity.CENTER_HORIZONTAL | Gravity.TOP));
                ((FrameLayout.LayoutParams) dot.getLayoutParams()).topMargin = Ui.dp(c, 20);
                row.addView(rail, new LinearLayout.LayoutParams(Ui.dp(c, 24), -1));
                View card = blockCard(c, b);
                LinearLayout.LayoutParams cl = (LinearLayout.LayoutParams) card.getLayoutParams();
                cl.setMargins(Ui.dp(c, 6), Ui.dp(c, 4), 0, Ui.dp(c, 4));
                row.addView(card, new LinearLayout.LayoutParams(0, -2, 1f));
                ((LinearLayout.LayoutParams) card.getLayoutParams()).setMargins(Ui.dp(c, 6), Ui.dp(c, 4), 0, Ui.dp(c, 4));
                content.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
        }
    }

    private void renderSubjects(Context c, List<Block> blocks) {
        Map<Integer, List<Block>> by = new LinkedHashMap<>();
        for (Block b : blocks) {
            List<Block> l = by.get(b.subjectId);
            if (l == null) {
                l = new ArrayList<>();
                by.put(b.subjectId, l);
            }
            l.add(b);
        }
        for (Map.Entry<Integer, List<Block>> en : by.entrySet()) {
            int sid = en.getKey();
            int col = sid > 0 ? Subject.color(c, sid) : Ui.color(c, R.color.text_hint);
            int study = 0;
            for (Block b : en.getValue()) if (b.type != Block.LECTURE) study += b.end - b.start;
            LinearLayout card = new LinearLayout(c);
            card.setOrientation(VERTICAL);
            card.setBackground(Ui.rect(Ui.color(c, R.color.surface), Ui.dpf(c, 12)));
            card.setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 12));
            LinearLayout head = new LinearLayout(c);
            head.setOrientation(HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            View dot = new View(c);
            dot.setBackground(Ui.oval(col));
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(Ui.dp(c, 14), Ui.dp(c, 14));
            dp.setMarginEnd(Ui.dp(c, 10));
            head.addView(dot, dp);
            TextView name = Ui.text(c, sid > 0 ? Subject.name(c, sid) : "بدون مادة", 18, R.color.text_primary);
            name.setTypeface(Ui.medium());
            head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            head.addView(Ui.text(c, Fmt.n(c, Fmt.dur(study)), 14, R.color.text_secondary));
            card.addView(head);
            Exam ex = sid > 0 ? Exam.nextFor(c, sid) : null;
            if (ex != null) {
                TextView t = Ui.text(c, "\uD83D\uDCDD الامتحان " + Fmt.dayWord(c, Fmt.daysFromToday(ex.date)), 13, R.color.warn);
                card.addView(t, new LinearLayout.LayoutParams(-2, -2));
            }
            HorizontalScrollView hs = new HorizontalScrollView(c);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(HORIZONTAL);
            for (Block b : en.getValue()) {
                final Block bb = b;
                row.addView(Ui.chipView(c, Fmt.DAYS_SHORT[b.day] + " " + Fmt.minOfDay(c, b.start), v -> editBlock(bb.id, bb.type)));
            }
            hs.addView(row);
            LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
            hl.topMargin = Ui.dp(c, 10);
            card.addView(hs, hl);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
            cl.setMargins(Ui.dp(c, 16), Ui.dp(c, 4), Ui.dp(c, 16), Ui.dp(c, 6));
            content.addView(card, cl);
        }
    }

    private View blockCard(final Context c, final Block b) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.rect(Ui.color(c, R.color.surface), Ui.dpf(c, 12)));
        row.setPaddingRelative(0, 0, Ui.dp(c, 6), 0);
        int col = b.subjectId > 0 ? Subject.color(c, b.subjectId) : Ui.color(c, R.color.text_hint);
        View bar = new View(c);
        bar.setBackground(Ui.rect(col, Ui.dpf(c, 3)));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(Ui.dp(c, 5), Ui.dp(c, 44));
        bp.setMargins(Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10));
        row.addView(bar, bp);
        LinearLayout col2 = new LinearLayout(c);
        col2.setOrientation(VERTICAL);
        col2.addView(Ui.text(c, b.title(c), 17, R.color.text_primary));
        TextView sub = Ui.text(c, Fmt.n(c, b.range(c)) + " · " + Block.TYPES[b.type], 13, R.color.text_secondary);
        col2.addView(sub, new LinearLayout.LayoutParams(-2, -2));
        row.addView(col2, new LinearLayout.LayoutParams(0, -2, 1f));
        if (b.type == Block.STUDY || b.type == Block.REVIEW) {
            ImageButton play = Ui.iconButton(c, R.drawable.ic_play_fill, R.string.cd_play, true, v -> startBlock(b));
            row.addView(play, new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));
        }
        ImageButton del = Ui.iconButton(c, R.drawable.ic_delete, R.string.cd_delete, false, v -> deleteBlock(b));
        del.setImageTintList(ColorStateList.valueOf(Ui.color(c, R.color.bad)));
        row.addView(del, new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));
        row.setOnClickListener(v -> editBlock(b.id, b.type));
        Ui.ripple(c, row);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(Ui.dp(c, 16), Ui.dp(c, 4), Ui.dp(c, 16), Ui.dp(c, 4));
        row.setLayoutParams(lp);
        return row;
    }

    /** Deletes a block at once and offers to bring it back. */
    private void deleteBlock(final Block b) {
        final Context c = getContext();
        Block.delete(c, b.id);
        host.undo("انحذف من البرنامج", () -> Block.save(c, b));
    }

    private void startBlock(Block b) {
        Context c = getContext();
        if (Pomo.state(c) != Pomo.IDLE) {
            Ui.toast(c, "في جلسة شغّالة، خلّصها أول");
            return;
        }
        if (Pomo.mode(c) != Pomo.FOCUS) Pomo.setMode(c, Pomo.FOCUS);
        Pomo.setSubject(c, b.subjectId);
        Pomo.setTotal(c, Math.max(1, Math.min(180, b.end - b.start)) * 60000L);
        host.toTimer();
    }
}
