package com.todo.app;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Add / edit a lecture or a study block (sheet). */
public class BlockEditActivity extends SheetActivity {
    private Block b;
    private LinearLayout rows;
    private EditText note;
    private boolean isNew;
    private int daysMask;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        int id = getIntent().getIntExtra("id", 0);
        Block ex = id == 0 ? null : Block.get(this, id);
        b = ex != null ? ex : new Block();
        if (ex == null) {
            b.type = getIntent().getIntExtra("type", Block.STUDY);
            b.subjectId = Pomo.subject(this);
            int len = Math.max(15, Store.i(this, "p_len", 60));
            if (b.type == Block.LECTURE) {
                b.start = 9 * 60;
                b.end = 10 * 60 + 30;
            } else {
                b.end = Math.min(24 * 60 - 1, b.start + len);
            }
            int d = getIntent().getIntExtra("day", 0);
            int st = getIntent().getIntExtra("start", -1);
            if (d >= Calendar.SUNDAY && d <= Calendar.SATURDAY) b.day = d;
            if (st >= 0) {
                b.start = st;
                b.end = Math.min(24 * 60 - 1, st + (b.type == Block.LECTURE ? 90 : len));
            }
        }
        isNew = ex == null;
        daysMask = 1 << (b.day - 1);
        build(ex == null ? "إضافة للبرنامج" : "تعديل", "إلغاء", v -> finish(), "حفظ", v -> save());

        LinearLayout g0 = addGroup();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        box.addView(Ui.segmented(this, Block.TYPES, b.type, i -> b.type = i), new LinearLayout.LayoutParams(-1, -2));
        g0.addView(box);

        rows = addGroup();
        buildRows();

        LinearLayout g2 = addGroup();
        note = Forms.field(this, "ملاحظة (اختياري، مثلاً القاعة)", b.note, false);
        g2.addView(note);

        if (ex != null) {
            body.addView(Forms.button(this, "حذف", true, v ->
                    Pick.confirm(this, "حذف من البرنامج", "متأكد؟", "حذف", () -> {
                        Block.delete(this, b.id);
                        finish();
                    })));
            final Subject sub = Subject.get(this, b.subjectId);
            if (sub != null) {
                body.addView(Forms.button(this, "حذف مادة «" + sub.name + "» بكل جلساتها", true, v ->
                        SubjectsActivity.confirmDelete(this, sub, this::finish)));
            }
        }
    }

    private void buildRows() {
        rows.removeAllViews();
        Subject sub = Subject.get(this, b.subjectId);
        Ui.addRow(rows, Ui.row(this, R.drawable.ic_tag, R.color.indigo, "المادة", sub == null ? "بدون" : sub.name, true, v -> pickSubject()), true);
        Ui.addRow(rows, Ui.row(this, R.drawable.ic_calendar, R.color.warn, isNew ? "الأيام" : "اليوم", daysText(), true, v -> pickDay()), true);
        Ui.addRow(rows, Ui.row(this, R.drawable.ic_sun, R.color.ok, "من", Fmt.minOfDay(this, b.start), true, v -> pickTime(true)), true);
        Ui.addRow(rows, Ui.row(this, R.drawable.ic_moon, R.color.info, "إلى", Fmt.minOfDay(this, b.end), true, v -> pickTime(false)), true);
    }

    private void pickSubject() {
        final List<Subject> subs = Subject.all(this);
        final String[] labels = new String[subs.size() + 2];
        int cur = subs.size();
        for (int i = 0; i < subs.size(); i++) {
            labels[i] = subs.get(i).name;
            if (subs.get(i).id == b.subjectId) cur = i;
        }
        labels[subs.size()] = "بدون مادة";
        labels[subs.size() + 1] = "＋ مادة جديدة";
        Pick.choose(this, "المادة", labels, cur, w -> {
            if (w < subs.size()) {
                b.subjectId = subs.get(w).id;
                buildRows();
            } else if (w == subs.size()) {
                b.subjectId = 0;
                buildRows();
            } else {
                SubjectsActivity.edit(this, null, id -> {
                    if (id > 0) b.subjectId = id;
                    buildRows();
                });
            }
        });
    }

    private String daysText() {
        if (!isNew) return Fmt.DAYS[b.day];
        StringBuilder sb = new StringBuilder();
        for (int d : Fmt.orderAll(this)) {
            if ((daysMask & (1 << (d - 1))) == 0) continue;
            if (sb.length() > 0) sb.append("، ");
            sb.append(Fmt.DAYS_SHORT[d]);
        }
        return sb.toString();
    }

    private void pickDay() {
        if (isNew) {
            final int[] ord = Fmt.orderAll(this);
            final String[] names = new String[7];
            final boolean[] on = new boolean[7];
            for (int i = 0; i < 7; i++) {
                names[i] = Fmt.DAYS[ord[i]];
                on[i] = (daysMask & (1 << (ord[i] - 1))) != 0;
            }
            new Dlg(this).setTitle("الأيام").setMultiChoiceItems(names, on, (d, i, checked) -> on[i] = checked)
                    .setPositiveButton("تم", (d, w) -> {
                        int m = 0;
                        for (int i = 0; i < 7; i++) if (on[i]) m |= 1 << (ord[i] - 1);
                        if (m == 0) m = 1 << (b.day - 1);
                        daysMask = m;
                        for (int dd : ord) {
                            if ((m & (1 << (dd - 1))) != 0) {
                                b.day = dd;
                                break;
                            }
                        }
                        buildRows();
                    }).setNegativeButton(R.string.cancel, null).show();
            return;
        }
        final int[] ord2 = Fmt.orderAll(this);
        String[] names = new String[7];
        int cur = 0;
        for (int i = 0; i < 7; i++) {
            names[i] = Fmt.DAYS[ord2[i]];
            if (ord2[i] == b.day) cur = i;
        }
        Pick.choose(this, "اليوم", names, cur, w -> {
            b.day = ord2[w];
            daysMask = 1 << (b.day - 1);
            buildRows();
        });
    }

    private void pickTime(boolean start) {
        int cur = start ? b.start : b.end;
        new TimePickerDialog(this, (view, h, m) -> {
            int v = h * 60 + m;
            if (start) {
                int len = Math.max(30, b.end - b.start);
                b.start = v;
                if (b.end <= b.start) b.end = Math.min(24 * 60 - 1, b.start + len);
            } else {
                b.end = v;
            }
            buildRows();
        }, cur / 60, cur % 60, Fmt.is24(this)).show();
    }

    private void save() {
        if (b.end <= b.start) {
            Ui.toast(this, "وقت النهاية لازم يكون بعد البداية");
            return;
        }
        b.note = note.getText().toString().trim();
        List<Block> clash = Block.clashes(this, b, daysMask);
        if (!clash.isEmpty()) {
            Dlg.clash(this, clashMessage(clash), () -> commit(false), () -> commit(true));
            return;
        }
        commit(false);
    }

    private String clashMessage(List<Block> clash) {
        StringBuilder sb = new StringBuilder("هالوقت بيتداخل مع «");
        boolean multi = isNew && Integer.bitCount(daysMask) > 1;
        for (int i = 0; i < clash.size() && i < 2; i++) {
            Block o = clash.get(i);
            if (i > 0) sb.append("» و«");
            sb.append(o.title(this));
            if (multi) sb.append(" - ").append(Fmt.DAYS_SHORT[o.day]);
        }
        sb.append("»");
        if (clash.size() > 2) sb.append(Fmt.n(this, " و" + (clash.size() - 2) + " غيرها"));
        sb.append(".");
        return sb.toString();
    }

    /** Saves the block on every chosen day. With {@code move}, a block that clashes goes to the nearest free slot of its day. */
    private void commit(boolean move) {
        List<Integer> days = new ArrayList<>();
        if (isNew) {
            for (int d : Fmt.orderAll(this)) if ((daysMask & (1 << (d - 1))) != 0) days.add(d);
        }
        if (days.isEmpty()) days.add(b.day);
        List<Block> pool = Block.all(this);
        int len = b.end - b.start;
        int margin = Math.max(0, Store.i(this, "p_break", 0));
        int stuck = 0;
        List<Block> out = new ArrayList<>();
        for (int d : days) {
            Block x = days.size() == 1 ? b : b.copy();
            x.day = d;
            x.start = b.start;
            x.end = b.end;
            if (move) {
                boolean hit = false;
                for (Block o : pool) {
                    if (o.id == x.id && x.id != 0) continue;
                    if (Block.overlaps(o, x)) {
                        hit = true;
                        break;
                    }
                }
                if (hit) {
                    int at = Block.findNearest(this, pool, x.id, d, len, b.start, margin);
                    if (at >= 0) {
                        x.start = at;
                        x.end = at + len;
                    } else {
                        stuck++;
                    }
                }
            }
            out.add(x);
            pool.add(x);
        }
        for (Block x : out) Block.save(this, x);
        if (stuck > 0) Ui.toast(this, Fmt.n(this, "ما لقيت وقت فاضي بـ " + stuck + " أيام، انحفظت بوقتها"));
        finish();
    }
}
