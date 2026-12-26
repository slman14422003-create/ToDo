package com.todo.app;

import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;

/** Fast add / edit sheet for a study session, review or lecture: subject, type, days, start, duration, save. */
public class BlockEditActivity extends SheetActivity {
    private static final int[] TYPE_OF = {Block.STUDY, Block.REVIEW, Block.LECTURE, 4, 5};
    private static final String[] TYPE_LABELS = {"دراسة", "مراجعة", "محاضرة", "عملي", "مناقشة"};
    /** One letter per Calendar day-of-week (1 = Sunday ... 7 = Saturday). */
    private static final String[] DAY_LETTER = {"", "ح", "ن", "ث", "ر", "خ", "ج", "س"};
    private static final int[] LENS = {30, 45, 60, 90, 120};
    private static final String[] LEN_LABELS = {"30 د", "45 د", "1 س", "1.5 س", "2 س"};

    private Block b;
    private boolean isNew;
    private int type, subjectId, day, start, len, daysMask;
    private int[] ord;
    private final boolean[] conflict = new boolean[8];
    private boolean conflictTime;

    private LinearLayout chipsRow, daysRow, noteHolder;
    private final TextView[] dayBtns = new TextView[8];
    private TextView[] lenChips;
    private TextView endText;
    private TimeWheels wheels;
    private Forms.Stepper stepper;
    private EditText noteField, roomField, teacherField;

    @Override
    protected boolean showSoundBar() {
        return false;   // it would sit on top of the save button
    }

    @Override
    protected boolean staggerBody() {
        return false;   // this sheet staggers its own first three blocks with Ui.enter
    }

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        int id = getIntent().getIntExtra("id", 0);
        Block ex = id == 0 ? null : Block.get(this, id);
        isNew = ex == null;
        b = isNew ? new Block() : ex;

        if (isNew) {
            int t = getIntent().getIntExtra("type", Block.STUDY);
            type = indexOfType(t) >= 0 ? t : Block.STUDY;
            subjectId = lastSubject();
            len = Math.max(15, Store.i(this, "p_len", 60));
            int d = getIntent().getIntExtra("day", 0);
            day = d >= Calendar.SUNDAY && d <= Calendar.SATURDAY ? d : Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
            int st = getIntent().getIntExtra("start", -1);
            start = st >= 0 ? Math.min(st, 24 * 60 - 16) : 16 * 60;
        } else {
            type = b.type;
            subjectId = b.subjectId;
            len = Math.max(5, b.end - b.start);
            day = b.day;
            start = b.start;
        }
        daysMask = 1 << (day - 1);
        ord = Fmt.order(this);
        boolean has = false;
        for (int d : ord) if (d == day) has = true;
        if (!has) ord = Fmt.orderAll(this);   // the day lives on a hidden weekend column

        build(isNew ? "إضافة للبرنامج" : "تعديل", "إلغاء", v -> finish(), null, null);
        final int pad = Ui.dp(this, Ui.T.S4);

        // 1. subject chips
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        hs.setPadding(pad, Ui.dp(this, Ui.T.S2), pad, Ui.dp(this, Ui.T.S3));
        chipsRow = new LinearLayout(this);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        chipsRow.setGravity(Gravity.CENTER_VERTICAL);
        hs.addView(chipsRow);
        body.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        buildChips();

        // 2. type
        LinearLayout seg = Ui.segmented(this, TYPE_LABELS, indexOfType(type), i -> type = TYPE_OF[i]);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.setMargins(pad, 0, pad, Ui.dp(this, Ui.T.S3));
        body.addView(seg, sl);

        TextView absent = Ui.text(this, "+ تسجيل غياب (ضغطة مطوّلة للإنقاص)", Ui.T.BODY, R.color.accent);
        absent.setPadding(pad, 0, pad, Ui.dp(this, Ui.T.S3));
        absent.setOnClickListener(v -> absence(1));
        absent.setOnLongClickListener(v -> { absence(-1); return true; });
        body.addView(absent);

        // 3-5. days, start wheels, duration
        LinearLayout g = addGroup();
        daysRow = new LinearLayout(this);
        daysRow.setOrientation(LinearLayout.HORIZONTAL);
        daysRow.setPadding(Ui.dp(this, Ui.T.S2), Ui.dp(this, Ui.T.S3), Ui.dp(this, Ui.T.S2), Ui.dp(this, Ui.T.S1));
        buildDays();
        g.addView(daysRow, new LinearLayout.LayoutParams(-1, -2));

        wheels = new TimeWheels(this, start / 60, start % 60);
        wheels.setOnChange(() -> {
            start = wheels.hour() * 60 + wheels.minute();
            clearConflict();
            refreshEnd();
        });
        g.addView(wheels.view, new LinearLayout.LayoutParams(-1, -2));

        endText = Ui.text(this, "", Ui.T.BODY, R.color.text_secondary);
        endText.setTypeface(Ui.medium());
        endText.setPaddingRelative(pad, Ui.dp(this, Ui.T.S2), pad, Ui.dp(this, Ui.T.S2));
        g.addView(endText, new LinearLayout.LayoutParams(-1, -2));

        HorizontalScrollView ls = new HorizontalScrollView(this);
        ls.setHorizontalScrollBarEnabled(false);
        ls.setClipToPadding(false);
        ls.setPadding(pad, 0, pad, Ui.dp(this, Ui.T.S1));
        LinearLayout lens = new LinearLayout(this);
        lens.setOrientation(LinearLayout.HORIZONTAL);
        lenChips = new TextView[LENS.length];
        for (int i = 0; i < LENS.length; i++) {
            final int v = LENS[i];
            TextView t = Ui.chipView(this, Fmt.n(this, LEN_LABELS[i]), null);
            t.setMinHeight(Ui.dp(this, 40));
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(x -> {
                Ui.tick(x);
                setLen(v, false);
            });
            lenChips[i] = t;
            lens.addView(t);
        }
        ls.addView(lens);
        g.addView(ls, new LinearLayout.LayoutParams(-1, -2));

        stepper = new Forms.Stepper(this, "مدة مخصصة", len, 5, 480, 5, "د", v -> setLen(v, true));
        g.addView(stepper.view, new LinearLayout.LayoutParams(-1, -2));
        styleLens();
        refreshEnd();

        // room and lecturer, for university classes
        roomField = Forms.field(this, "القاعة (اختياري)", isNew ? "" : b.room, false);
        teacherField = Forms.field(this, "اسم الدكتور (اختياري)", isNew ? "" : b.teacher, false);
        for (EditText f : new EditText[]{roomField, teacherField}) {
            f.setBackground(Ui.rect(Ui.color(this, R.color.surface), Ui.dpf(this, 12)));
            LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-1, -2);
            fl.setMargins(pad, 0, pad, Ui.dp(this, Ui.T.S3));
            body.addView(f, fl);
        }

        // 6. optional note
        noteHolder = new LinearLayout(this);
        noteHolder.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, -2);
        nl.setMargins(pad, Ui.dp(this, Ui.T.S1), pad, 0);
        body.addView(noteHolder, nl);
        if (!isNew && !b.note.isEmpty()) showNote(b.note, false);
        else showNoteToggle();

        // delete (edit only)
        if (!isNew) {
            TextView del = Ui.text(this, "حذف", Ui.T.BODY, R.color.bad);
            del.setTypeface(Ui.medium());
            del.setGravity(Gravity.CENTER);
            del.setMinHeight(Ui.dp(this, Ui.T.MIN_TOUCH));
            del.setOnClickListener(v -> Pick.confirm(this, "حذف من البرنامج", "متأكد؟", "حذف", () -> {
                Block.delete(this, b.id);
                finish();
            }));
            Ui.press(this, del);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, -2);
            dl.topMargin = Ui.dp(this, Ui.T.S2);
            body.addView(del, dl);
        }

        // 7. save, pinned under the scrolling body
        TextView save = Forms.primary(this, "حفظ", v -> save());
        ((LinearLayout.LayoutParams) save.getLayoutParams()).bottomMargin = Ui.dp(this, Ui.T.S4);
        footerBar.addView(save);

        if (Anim.level(this) != Anim.OFF) {
            Ui.enter(hs, 0);
            Ui.enter(seg, 1);
            Ui.enter(g, 2);
        }
    }

    // ------------------------------------------------------------------ subject chips

    private int lastSubject() {
        int last = Store.i(this, "last_subject", 0);
        return Subject.get(this, last) != null ? last : 0;
    }

    private void buildChips() {
        chipsRow.removeAllViews();
        for (Subject sub : Subject.all(this)) {
            final Subject sj = sub;
            TextView t = Ui.chipView(this, sj.name, null);
            t.setMinHeight(Ui.dp(this, 40));
            t.setGravity(Gravity.CENTER);
            boolean on = sj.id == subjectId;
            t.setBackground(Ui.rect(on ? sj.color : Ui.alpha(sj.color, 0x33), Ui.dpf(this, 100)));
            t.setTextColor(on ? 0xFFFFFFFF : Ui.color(this, R.color.text_primary));
            t.setOnClickListener(v -> {
                Ui.tick(v);
                subjectId = subjectId == sj.id ? 0 : sj.id;   // tapping the chosen one again clears it
                buildChips();
            });
            t.setOnLongClickListener(v -> {
                SubjectsActivity.edit(this, sj, r -> {
                    if (r == -1 && subjectId == sj.id) subjectId = 0;
                    buildChips();
                });
                return true;
            });
            chipsRow.addView(t);
        }
        TextView add = Ui.chipView(this, "+ مادة", null);
        add.setMinHeight(Ui.dp(this, 40));
        add.setGravity(Gravity.CENTER);
        add.setTextColor(Ui.color(this, R.color.accent));
        add.setOnClickListener(v -> SubjectsActivity.edit(this, null, id -> {
            if (id > 0) subjectId = id;
            buildChips();
        }));
        chipsRow.addView(add);
    }

    // ------------------------------------------------------------------ days

    private void buildDays() {
        daysRow.removeAllViews();
        for (int d : ord) {
            final int dow = d;
            FrameLayout cell = new FrameLayout(this);
            TextView t = new TextView(this);
            t.setText(DAY_LETTER[d]);
            t.setTextSize(Ui.T.BODY);
            t.setTypeface(Ui.medium());
            t.setGravity(Gravity.CENTER);
            t.setContentDescription(Fmt.DAYS[d]);
            t.setOnClickListener(v -> {
                Ui.tick(v);
                int bit = 1 << (dow - 1);
                if (isNew) {
                    int m = daysMask ^ bit;
                    if (m == 0) return;   // at least one day stays on
                    daysMask = m;
                } else {
                    daysMask = bit;       // editing one block: single day
                }
                clearConflict();
                styleDays();
            });
            Ui.press(this, t);
            dayBtns[d] = t;
            int size = Ui.dp(this, 40);
            cell.addView(t, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
            daysRow.addView(cell, new LinearLayout.LayoutParams(0, Ui.dp(this, Ui.T.MIN_TOUCH), 1f));
        }
        styleDays();
    }

    private void styleDays() {
        for (int d : ord) {
            TextView t = dayBtns[d];
            boolean on = (daysMask & (1 << (d - 1))) != 0;
            int fill = on ? Ui.color(this, conflict[d] ? R.color.bad : R.color.accent) : Ui.color(this, R.color.neutral_soft);
            t.setBackground(Ui.oval(fill));
            t.setTextColor(on ? Ui.color(this, R.color.on_accent) : Ui.color(this, R.color.text_primary));
        }
    }

    // ------------------------------------------------------------------ duration and end time

    private void setLen(int v, boolean fromStepper) {
        len = v;
        if (!fromStepper) stepper.set(v);
        clearConflict();
        styleLens();
        refreshEnd();
    }

    private void styleLens() {
        for (int i = 0; i < lenChips.length; i++) {
            boolean on = LENS[i] == len;
            lenChips[i].setBackground(Ui.rect(Ui.color(this, on ? R.color.accent : R.color.neutral_soft), Ui.dpf(this, 100)));
            lenChips[i].setTextColor(Ui.color(this, on ? R.color.on_accent : R.color.text_primary));
        }
    }

    private int end() {
        return Math.min(24 * 60 - 1, start + len);
    }

    private void refreshEnd() {
        endText.setText("ينتهي " + Fmt.minOfDay(this, end()));
        endText.setTextColor(Ui.color(this, conflictTime ? R.color.bad : R.color.text_secondary));
    }

    private void clearConflict() {
        boolean any = conflictTime;
        for (int d = 1; d <= 7; d++) {
            if (conflict[d]) any = true;
            conflict[d] = false;
        }
        if (!any) return;
        conflictTime = false;
        styleDays();
        refreshEnd();
    }

    // ------------------------------------------------------------------ note

    private void showNoteToggle() {
        noteHolder.removeAllViews();
        noteField = null;
        TextView t = Ui.text(this, "+ ملاحظة", Ui.T.BODY, R.color.accent);
        t.setTypeface(Ui.medium());
        t.setMinHeight(Ui.dp(this, Ui.T.MIN_TOUCH));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setOnClickListener(v -> showNote("", true));
        Ui.press(this, t);
        noteHolder.addView(t, new LinearLayout.LayoutParams(-2, -2));
    }

    private void absence(int d) {
        if (subjectId <= 0) {
            android.widget.Toast.makeText(this, "اختر المادة أولاً", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        int n = Math.max(0, Store.i(this, "abs_" + subjectId, 0) + d);
        Store.putI(this, "abs_" + subjectId, n);
        android.widget.Toast.makeText(this, "غيابك بهالمادة: " + n, android.widget.Toast.LENGTH_SHORT).show();
    }

    private void showNote(String text, boolean focus) {
        noteHolder.removeAllViews();
        noteField = Forms.field(this, "ملاحظة (اختياري)", text, false);
        noteField.setBackground(Ui.rect(Ui.color(this, R.color.surface), Ui.dpf(this, 12)));
        noteHolder.addView(noteField, new LinearLayout.LayoutParams(-1, -2));
        if (focus) {
            noteField.requestFocus();
            InputMethodManager im = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (im != null) im.showSoftInput(noteField, InputMethodManager.SHOW_IMPLICIT);
            scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    // ------------------------------------------------------------------ save

    private static int indexOfType(int t) {
        for (int i = 0; i < TYPE_OF.length; i++) if (TYPE_OF[i] == t) return i;
        return -1;
    }

    private Block make(int id, int d, int end, String note) {
        Block x = new Block();
        x.id = id;
        x.day = d;
        x.start = start;
        x.end = end;
        x.subjectId = subjectId;
        x.type = type;
        x.note = note;
        x.room = roomField.getText().toString().trim();
        x.teacher = teacherField.getText().toString().trim();
        return x;
    }

    private void save() {
        int end = end();
        if (end <= start) {
            Ui.toast(this, "وقت النهاية لازم يكون بعد البداية");
            Anim.shake(wheels.view);
            return;
        }
        int id = isNew ? 0 : b.id;
        List<Block> clash = Block.clashes(this, make(id, day, end, ""), daysMask);
        if (!clash.isEmpty()) {
            for (Block o : clash) conflict[o.day] = true;
            conflictTime = true;
            styleDays();
            refreshEnd();
            Anim.shake(daysRow);
            Ui.toast(this, clashMessage(clash));
            return;
        }
        String note = noteField == null ? "" : noteField.getText().toString().trim();
        for (int d : Fmt.orderAll(this)) {
            if ((daysMask & (1 << (d - 1))) == 0) continue;
            Block.save(this, make(id, d, end, note));
        }
        if (subjectId > 0) Store.putI(this, "last_subject", subjectId);
        finish();
    }

    private String clashMessage(List<Block> clash) {
        StringBuilder sb = new StringBuilder("هالوقت بيتداخل مع «");
        boolean multi = Integer.bitCount(daysMask) > 1;
        for (int i = 0; i < clash.size() && i < 2; i++) {
            Block o = clash.get(i);
            if (i > 0) sb.append("» و«");
            sb.append(o.title(this));
            if (multi) sb.append(" - ").append(Fmt.DAYS_SHORT[o.day]);
        }
        sb.append("»");
        if (clash.size() > 2) sb.append(" و").append(clash.size() - 2).append(" غيرها");
        sb.append(".");
        return Fmt.n(this, sb.toString());
    }
}
