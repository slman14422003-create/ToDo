package com.todo.app;

import android.app.DatePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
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

import androidx.appcompat.app.AlertDialog;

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
    private final LinearLayout split;
    private final LinearLayout detail;
    private int selBlock;
    private WeekGridView grid;
    private boolean autoScroll = true;
    private boolean summaryOpen;

    PlanTab(Context c, Host h) {
        super(c, h);
        header = new Header(c, "البرنامج").tab(2);
        header.addButton(R.drawable.ic_sliders, R.string.cd_prefs, false, v -> Ui.go(c, new Intent(c, PlanPrefsActivity.class)));
        header.addButton(R.drawable.ic_more, R.string.cd_more, false, v -> overflow());
        addView(header, new LayoutParams(-1, -2));
        sv = new ScrollView(c);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setClipToPadding(false);
        content = new LinearLayout(c);
        content.setOrientation(VERTICAL);
        content.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 96));
        sv.addView(content, new ViewGroup.LayoutParams(-1, -2));
        split = new LinearLayout(c);
        split.setOrientation(HORIZONTAL);
        split.addView(sv, new LinearLayout.LayoutParams(0, -1, 3f));
        ScrollView dsv = new ScrollView(c);
        dsv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        detail = new LinearLayout(c);
        detail.setOrientation(VERTICAL);
        detail.setPadding(Ui.dp(c, Ui.T.S2), Ui.dp(c, Ui.T.S2), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S5));
        dsv.addView(detail, new ViewGroup.LayoutParams(-1, -2));
        split.addView(dsv, new LinearLayout.LayoutParams(0, -1, 2f));
        addView(split, new LayoutParams(-1, 0, 1f));
        header.bindScroll(sv);
        applyPanes();
    }

    /** The chosen layout; until the student picks one, phones (under 600dp) get the day view and bigger screens the week grid. */
    static int styleOf(Context c) {
        int v = Store.i(c, "p_style", -1);
        if (v < 0) return c.getResources().getConfiguration().screenWidthDp < 600 ? 1 : 0;
        return Math.max(0, Math.min(3, v));
    }

    private boolean twoPane() {
        Context c = getContext();
        return Screen.isTabletUp(c) || (Screen.isLandscape(c) && c.getResources().getConfiguration().screenWidthDp >= 840);
    }

    private void applyPanes() {
        ((View) detail.getParent()).setVisibility(twoPane() ? VISIBLE : GONE);
    }

    @Override
    void onScreenChanged() {
        applyPanes();
        rebuild();
    }

    /** Taps on a block: tablets show it in the side pane, phones open the editor. */
    private void openBlock(Block b) {
        if (!twoPane()) {
            editBlock(b.id, b.type);
            return;
        }
        selBlock = b.id;
        showDetail(b);
    }

    private void showDetail(final Block b) {
        final Context c = getContext();
        detail.removeAllViews();
        if (b == null) {
            detail.addView(Ui.emptyState(c, "اختر جلسة", "اضغط على أي جلسة لعرض تفاصيلها هنا", 1),
                    new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        detail.addView(blockCard(c, b));
        int col = b.color(c);
        TextView day = Ui.text(c, Fmt.n(c, Fmt.DAYS[b.day] + " · " + b.range(c)), Ui.T.BODY, R.color.text_secondary);
        day.setPadding(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S2), Ui.dp(c, Ui.T.S4), 0);
        detail.addView(day);
        Exam ex = b.subjectId > 0 ? Exam.nextFor(c, b.subjectId) : null;
        if (ex != null) {
            TextView t = Ui.text(c, "الامتحان " + Fmt.dayWord(c, Fmt.daysFromToday(ex.date)), Ui.T.NOTE, R.color.warn);
            t.setPadding(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S2), Ui.dp(c, Ui.T.S4), 0);
            detail.addView(t);
        }
        detail.addView(Forms.primary(c, "تعديل", v -> editBlock(b.id, b.type)));
        if (b.type == Block.STUDY || b.type == Block.REVIEW) {
            detail.addView(Forms.button(c, "ابدأ الجلسة الآن", false, v -> startBlock(b)));
        }
        detail.setBackgroundColor(0);
        detail.setTag(col);
    }

    @Override
    void scrollToTop() {
        sv.smoothScrollTo(0, 0);
    }

    /** Once a second: moves the now-line of the week grid. */
    @Override
    void tick() {
        if (grid != null) grid.tickNow();
    }

    @Override
    void playEnter() {
        super.playEnter();
        autoScroll = true;
        if (grid != null) scrollToNow();
    }

    /** Scrolls the week grid so that one hour before now is at the top (waits for the first layout when needed). */
    private void scrollToNow() {
        final WeekGridView g = grid;
        if (g == null) return;
        if (!g.isLaidOut() || g.getHeight() == 0) {
            g.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                    if (b - t <= 0) return;
                    v.removeOnLayoutChangeListener(this);
                    v.post(() -> applyScrollToNow(g));
                }
            });
            return;
        }
        applyScrollToNow(g);
    }

    private void applyScrollToNow(WeekGridView g) {
        if (grid != g) return;
        autoScroll = false;
        View anchor = g.getParent() == content ? g : (View) g.getParent();
        int y = anchor.getTop() + Math.round(g.yOfMinute(g.nowMinutes() - 60f));
        sv.scrollTo(0, Math.max(0, y));
    }

    @Override
    ViewGroup enterTarget() {
        return content;
    }

    // ------------------------------------------------------------------ menu

    @Override
    void fabAction() {
        menu();
    }

    /** The "+" button: only the things you can add. */
    private void menu() {
        final Context c = getContext();
        Pick.choose(c, "إضافة", new String[]{"جلسة دراسة", "محاضرة", "امتحان"}, -1, w -> {
            if (w == 0) editBlock(0, Block.STUDY);
            else if (w == 1) editBlock(0, Block.LECTURE);
            else addExam(c);
        });
    }

    /** The "..." button: everything that works on the plan as a whole; the destructive item is last, apart and red. */
    private void overflow() {
        final Context c = getContext();
        final boolean bySubject = Store.b(c, "p_color_subject", true);
        final String[] labels = {"نسخ يوم", "نسخ الأسبوع", "اقتراح أوقات", "خطة مراجعة", "تلوين حسب المادة", "موادي"};
        final Runnable[] acts = {
                this::duplicateDay, this::copyWeek, this::suggestTimes, this::reviewPlan,
                () -> {
                    Store.putB(c, "p_color_subject", !bySubject);
                    Bus.changed();
                },
                () -> Ui.go(c, new Intent(c, SubjectsActivity.class))};
        final AlertDialog[] dlg = new AlertDialog[1];
        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout list = new LinearLayout(c);
        list.setOrientation(VERTICAL);
        list.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 10));
        sv.addView(list, new ViewGroup.LayoutParams(-1, -2));
        for (int i = 0; i < labels.length; i++) {
            final int which = i;
            TextView row = menuRow(c, labels[i], false, i == 4 && bySubject);
            row.setOnClickListener(v -> {
                dlg[0].dismiss();
                acts[which].run();
            });
            list.addView(row, new LinearLayout.LayoutParams(-1, -2));
            list.addView(Ui.hairline(c, 22));
        }
        View gap = new View(c);
        gap.setBackgroundColor(Ui.color(c, R.color.field));
        list.addView(gap, new LinearLayout.LayoutParams(-1, Ui.dp(c, Ui.T.S2)));
        TextView clear = menuRow(c, "مسح كل البرنامج", true, false);
        clear.setOnClickListener(v -> {
            dlg[0].dismiss();
            clearAll(c);
        });
        list.addView(clear, new LinearLayout.LayoutParams(-1, -2));
        dlg[0] = new Dlg(c).setTitle("المزيد").setView(sv).setNegativeButton(R.string.cancel, null).create();
        dlg[0].show();
    }

    private TextView menuRow(Context c, String label, boolean red, boolean checked) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextSize(17);
        t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(Ui.dp(c, 54));
        t.setPaddingRelative(Ui.dp(c, 22), Ui.dp(c, 8), Ui.dp(c, 22), Ui.dp(c, 8));
        t.setTextColor(Ui.color(c, red ? R.color.bad : R.color.text_primary));
        if (checked) {
            t.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_check, 0);
            t.setCompoundDrawableTintList(ColorStateList.valueOf(Ui.color(c, R.color.accent)));
        }
        Ui.ripple(c, t);
        return t;
    }

    // ------------------------------------------------------------------ bulk operations

    /** Step 1 of "duplicate day": which day to copy from. */
    private void duplicateDay() {
        final Context c = getContext();
        final List<Block> all = Block.all(c);
        if (all.isEmpty()) {
            Ui.toast(c, "لا يوجد برنامج للنسخ منه");
            return;
        }
        final int[] ord = Fmt.orderAll(c);
        String[] names = new String[ord.length];
        for (int i = 0; i < ord.length; i++) {
            int cnt = 0;
            for (Block b : all) if (b.day == ord[i]) cnt++;
            names[i] = Fmt.n(c, Fmt.DAYS[ord[i]] + " (" + cnt + ")");
        }
        Pick.choose(c, "انسخ من أي يوم؟", names, -1, w -> {
            List<Block> src = new ArrayList<>();
            for (Block b : all) if (b.day == ord[w]) src.add(b);
            if (src.isEmpty()) {
                Ui.toast(c, "لا توجد جلسات في هذا اليوم");
                return;
            }
            pickTargets(ord[w], src);
        });
    }

    /** Step 2: the days that receive the copy (several at once). */
    private void pickTargets(final int srcDay, final List<Block> src) {
        final Context c = getContext();
        final List<Integer> ids = new ArrayList<>();
        for (int d : Fmt.orderAll(c)) if (d != srcDay) ids.add(d);
        String[] names = new String[ids.size()];
        for (int i = 0; i < names.length; i++) names[i] = Fmt.DAYS[ids.get(i)];
        final boolean[] on = new boolean[names.length];
        new Dlg(c).setTitle("انسخ " + Fmt.DAYS[srcDay] + " على أي أيام؟")
                .setMultiChoiceItems(names, on, (d, i, checked) -> on[i] = checked)
                .setPositiveButton("نسخ", (d, w) -> {
                    List<Block> copies = new ArrayList<>();
                    for (int i = 0; i < on.length; i++) {
                        if (!on[i]) continue;
                        for (Block b : src) {
                            Block x = b.copy();
                            x.day = ids.get(i);
                            copies.add(x);
                        }
                    }
                    if (copies.isEmpty()) return;
                    addBatch(copies, "انتسخ اليوم");
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    /** Adds a batch of new blocks with one clash dialog for the whole batch and one undo step. */
    private void addBatch(final List<Block> copies, final String undoText) {
        final Context c = getContext();
        final List<Block> old = Block.all(c);
        int hits = 0;
        for (Block x : copies) {
            for (Block o : old) {
                if (Block.overlaps(o, x)) {
                    hits++;
                    break;
                }
            }
        }
        if (hits == 0) {
            finishBatch(old, copies, false, undoText);
            return;
        }
        Dlg.clash(c, Fmt.n(c, hits + (hits <= 2 ? " جلسة" : " جلسات") + " تتعارض مع جلسات موجودة."),
                () -> finishBatch(old, copies, false, undoText), () -> finishBatch(old, copies, true, undoText));
    }

    private void finishBatch(final List<Block> old, List<Block> copies, boolean move, String undoText) {
        final Context c = getContext();
        int margin = Math.max(0, Store.i(c, "p_break", 0));
        List<Block> pool = new ArrayList<>(old);
        int stuck = 0;
        for (Block x : copies) {
            if (move) {
                boolean hit = false;
                for (Block o : pool) {
                    if (Block.overlaps(o, x)) {
                        hit = true;
                        break;
                    }
                }
                if (hit) {
                    int len = x.end - x.start;
                    int at = Block.findNearest(c, pool, 0, x.day, len, x.start, margin);
                    if (at >= 0) {
                        x.start = at;
                        x.end = at + len;
                    } else {
                        stuck++;
                    }
                }
            }
            pool.add(x);
        }
        Block.replaceAll(c, pool);
        host.undo(undoText, () -> Block.replaceAll(c, old));
        if (stuck > 0) Ui.toast(c, Fmt.n(c, "لم أجد وقتًا فارغًا لـ " + stuck + " جلسات، وحُفظت في وقتها"));
    }

    /** The plan is a weekly template, so "copy week" puts the whole week on the clipboard as text. */
    private void copyWeek() {
        final Context c = getContext();
        if (Block.all(c).isEmpty()) {
            Ui.toast(c, "لا يوجد برنامج لنسخه");
            return;
        }
        final String text = Block.weekText(c);
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("plan", text));
        new Dlg(c).setTitle("تم نسخ البرنامج").setMessage("وُضع الأسبوع كاملًا في الحافظة. هل تريد مشاركته؟")
                .setPositiveButton("مشاركة", (d, w) -> {
                    Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
                    c.startActivity(Intent.createChooser(send, "مشاركة البرنامج").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                })
                .setNegativeButton("تم", null).show();
    }

    /** Best focus slots from the study log, without the ones that are already taken. */
    private void suggestTimes() {
        final Context c = getContext();
        List<int[]> slots = StudyLog.bestSlots(c);
        if (slots.isEmpty()) {
            Ui.toast(c, "سجّل بعض جلسات التركيز لأقترح عليك أفضل أوقاتك");
            return;
        }
        int len = Math.max(15, Store.i(c, "p_len", 60));
        List<Block> all = Block.all(c);
        final List<int[]> free = new ArrayList<>();
        for (int[] s : slots) {
            Block probe = new Block();
            probe.day = s[0];
            probe.start = s[1] * 60;
            probe.end = Math.min(24 * 60 - 1, probe.start + len);
            boolean hit = false;
            for (Block o : all) if (Block.overlaps(o, probe)) hit = true;
            if (!hit) free.add(s);
        }
        if (free.isEmpty()) {
            Ui.toast(c, "كل أوقاتك الأفضل محجوزة بالبرنامج");
            return;
        }
        String[] labels = new String[free.size()];
        for (int i = 0; i < labels.length; i++) {
            int[] s = free.get(i);
            labels[i] = Fmt.n(c, Fmt.DAYS[s[0]] + " · " + Fmt.hourLabel(c, s[1]) + " · ركّزت " + Fmt.dur(s[2]));
        }
        Pick.choose(c, "أفضل أوقاتك (الفارغة)", labels, -1, w -> editBlockAt(free.get(w)[0], free.get(w)[1] * 60, Block.STUDY));
    }

    /** Review blocks for the nearest exam, shown for confirmation before anything is saved. */
    private void reviewPlan() {
        final Context c = getContext();
        List<Exam> up = Exam.upcoming(c);
        if (up.isEmpty()) {
            Ui.toast(c, "أضف امتحان أول");
            return;
        }
        final Exam e = up.get(0);
        final List<Block> sug = Exam.suggestReview(c, e);
        if (sug.isEmpty()) {
            Ui.toast(c, "لا توجد أوقات فارغة، أو لديك مراجعات جاهزة لهذه المادة");
            return;
        }
        StringBuilder sb = new StringBuilder("الامتحان " + Exam.countdown(c, e) + "\n");
        for (Block b : sug) sb.append("\n").append(Fmt.DAYS[b.day]).append(" ").append(b.range(c));
        Pick.confirm(c, "مراجعة " + Subject.name(c, e.subjectId), Fmt.n(c, sb.toString()), "إضافة", () -> {
            final List<Block> old = Block.all(c);
            List<Block> merged = new ArrayList<>(old);
            merged.addAll(sug);
            Block.replaceAll(c, merged);
            host.undo("أُضيفت خطة المراجعة", () -> Block.replaceAll(c, old));
        });
    }

    private void clearAll(final Context c) {
        Pick.confirm(c, "مسح كل البرنامج", "ستُحذف كل الجلسات والمحاضرات. تبقى المواد والامتحانات.", "مسح", () -> {
            final List<Block> old = Block.all(c);
            Block.replaceAll(c, new ArrayList<Block>());
            host.undo("حُذف البرنامج", () -> Block.replaceAll(c, old));
        });
    }

    private void editBlock(int id, int type) {
        Context c = getContext();
        Ui.go(c, new Intent(c, BlockEditActivity.class).putExtra("id", id).putExtra("type", type));
    }

    private void editBlockAt(int day, int start, int type) {
        Context c = getContext();
        Ui.go(c, new Intent(c, BlockEditActivity.class).putExtra("id", 0).putExtra("type", type)
                .putExtra("day", day).putExtra("start", start));
    }

    static void addExam(final Context c) {
        final List<Subject> subs = Subject.all(c);
        if (subs.isEmpty()) {
            Ui.toast(c, "أضف موادك أول");
            Ui.go(c, new Intent(c, SubjectsActivity.class));
            return;
        }
        String[] names = new String[subs.size()];
        for (int i = 0; i < names.length; i++) names[i] = subs.get(i).name;
        Pick.choose(c, "امتحان أي مادة؟", names, -1, w -> pickExamDate(c, subs.get(w), 0, null));
    }

    /** Date picker for one subject's exam; {@code examId} replaces that exam, 0 adds a new one. */
    static void pickExamDate(final Context c, final Subject s, final int examId, final Runnable after) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, 7);
        DatePickerDialog d = new DatePickerDialog(c, (view, y, m, day) -> {
            Calendar x = Calendar.getInstance();
            x.set(y, m, day, 0, 0, 0);
            x.set(Calendar.MILLISECOND, 0);
            Exam e = new Exam();
            e.id = examId;
            e.subjectId = s.id;
            e.date = x.getTimeInMillis();
            Exam.save(c, e);
            if (after != null) after.run();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        d.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        d.show();
    }

    // ------------------------------------------------------------------ rendering

    private long builtVer = -1;
    private int builtSig;

    /** Everything besides stored data that changes what is drawn. */
    private int signature() {
        Context c = getContext();
        android.content.res.Configuration cf = c.getResources().getConfiguration();
        int h = selDay;
        h = h * 31 + selBlock;
        h = h * 31 + cf.screenWidthDp;
        h = h * 31 + cf.uiMode;
        h = h * 31 + cf.orientation;
        h = h * 31 + Float.floatToIntBits(cf.fontScale);
        h = h * 31 + cf.getLocales().toLanguageTags().hashCode();
        java.util.Calendar cal = java.util.Calendar.getInstance();
        h = h * 31 + cal.get(java.util.Calendar.YEAR) * 400 + cal.get(java.util.Calendar.DAY_OF_YEAR);
        // the day view shows a countdown to the next session, so it re-draws every minute
        if (styleOf(c) == 1) h = h * 31 + cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE);
        return h;
    }

    /** Called by the host when data may have changed: rebuilds only when the data or the view state did change. */
    @Override
    void refresh() {
        if (builtVer == Store.version && builtSig == signature()) return;
        rebuild();
    }

    private void rebuild() {
        builtVer = Store.version;
        builtSig = signature();
        final Context c = getContext();
        grid = null;
        content.removeAllViews();
        List<Block> blocks = Block.sorted(c);
        if (twoPane()) {
            Block sel = null;
            for (Block b : blocks) if (b.id == selBlock) sel = b;
            if (sel == null) selBlock = 0;
            showDetail(sel);
        }
        int style = styleOf(c);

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
            row.setPadding(Ui.dp(c, Ui.T.S4), Ui.dp(c, 2), Ui.dp(c, Ui.T.S2), Ui.dp(c, Ui.T.S2));
            for (Exam e : exams) {
                final Exam ex = e;
                int d = Fmt.daysFromToday(e.date);
                TextView chip = Ui.chipView(c, "" + Subject.name(c, e.subjectId) + " · " + (d > 0 && d <= 3 ? Exam.countdown(c, e) : Fmt.dayWord(c, d)),
                        v -> Pick.confirm(c, "الامتحان", "هل تريد حذف هذا الامتحان؟", "حذف", () -> Exam.delete(c, ex.id)));
                if (d <= 3) chip.setTextColor(Ui.color(c, R.color.bad));
                row.addView(chip);
            }
            hs.addView(row);
            content.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        }

        if (blocks.isEmpty()) {
            renderEmpty(c);
            return;
        }

        LinearLayout seg = Ui.segmented(c, new CharSequence[]{"أسبوعي", "يومي", "زمني", "بالمواد"}, style, i -> {
            Store.putI(c, "p_style", i);
            rebuild();
        });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.setMargins(Ui.dp(c, Ui.T.S4), Ui.dp(c, 2), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S3));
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
        final WeekGridView g = new WeekGridView(c);
        grid = g;
        boolean scrolling = Screen.sizeClass(c) == Screen.COMPACT && !Screen.isLandscape(c);
        g.setVisibleDays(scrolling ? 4 : 7);
        g.setBlocks(blocks, new WeekGridView.Cb() {
            @Override
            public void onBlock(Block b) {
                openBlock(b);
            }

            @Override
            public void onEmpty(int day, int startMinute) {
                editBlockAt(day, startMinute, Block.STUDY);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(Ui.dp(c, Ui.T.S2), 0, Ui.dp(c, Ui.T.S2), 0);
        if (scrolling) {
            HorizontalScrollView hs = new HorizontalScrollView(c);
            hs.setHorizontalScrollBarEnabled(false);
            hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
            hs.addView(g, new ViewGroup.LayoutParams(-2, -2));
            WeekGridView.attachSnap(hs, g);
            content.addView(hs, lp);
        } else {
            content.addView(g, lp);
        }
        if (autoScroll) scrollToNow();
        content.addView(weekSummary(c, blocks));
        content.addView(Ui.footnote(c, "اضغط على مربع لتعديله، اضغط مطولًا لتحريكه، واسحب حافته السفلية لتغيير مدته. اضغط على خانة فاضية لإضافة جلسة."));
    }

    /** Collapsed row under the week grid: planned study time against the weekly target, per subject when opened. */
    private View weekSummary(final Context c, List<Block> blocks) {
        Map<Integer, Integer> by = new LinkedHashMap<>();
        int total = 0;
        for (Block b : blocks) {
            if (b.type != Block.STUDY && b.type != Block.REVIEW) continue;
            int m = Math.max(0, b.end - b.start);
            Integer old = by.get(b.subjectId);
            by.put(b.subjectId, (old == null ? 0 : old) + m);
            total += m;
        }
        final int target = Math.max(1, Store.i(c, "goal_min", 120)) * 7;
        List<int[]> rows = new ArrayList<>();
        for (Map.Entry<Integer, Integer> en : by.entrySet()) rows.add(new int[]{en.getKey(), en.getValue()});
        java.util.Collections.sort(rows, (x, y) -> y[1] - x[1]);

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(VERTICAL);
        card.setBackground(Ui.rect(Ui.color(c, R.color.surface), Ui.dpf(c, Ui.T.R_BTN)));
        card.setPadding(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S3));

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(c, "ملخص الأسبوع", Ui.T.BODY, R.color.text_primary);
        title.setTypeface(Ui.medium());
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(Ui.text(c, Fmt.n(c, Fmt.dur(total) + " / " + Fmt.dur(target)), Ui.T.NOTE, R.color.text_secondary));
        final TextView arrow = Ui.text(c, summaryOpen ? "\u25B4" : "\u25BE", Ui.T.BODY, R.color.text_secondary);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-2, -2);
        ap.setMarginStart(Ui.dp(c, Ui.T.S2));
        head.addView(arrow, ap);
        card.addView(head, new LinearLayout.LayoutParams(-1, -2));

        card.addView(summaryBar(c, rows, target, total), summaryBarParams(c, Ui.T.S2));

        final LinearLayout detailsBox = new LinearLayout(c);
        detailsBox.setOrientation(VERTICAL);
        detailsBox.setVisibility(summaryOpen ? VISIBLE : GONE);
        for (int[] r : rows) {
            int col = r[0] > 0 ? Subject.color(c, r[0]) : Ui.color(c, R.color.text_hint);
            LinearLayout line = new LinearLayout(c);
            line.setOrientation(HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            View dot = new View(c);
            dot.setBackground(Ui.oval(col));
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(Ui.dp(c, 8), Ui.dp(c, 8));
            dp.setMarginEnd(Ui.dp(c, Ui.T.S2));
            line.addView(dot, dp);
            TextView name = Ui.text(c, r[0] > 0 ? Subject.name(c, r[0]) : "بدون مادة", Ui.T.NOTE, R.color.text_primary);
            name.setSingleLine(true);
            line.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            line.addView(Ui.text(c, Fmt.n(c, Fmt.dur(r[1])), Ui.T.NOTE, R.color.text_secondary));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = Ui.dp(c, Ui.T.S3);
            detailsBox.addView(line, lp);
            List<int[]> single = new ArrayList<>();
            single.add(r);
            detailsBox.addView(summaryBar(c, single, target, r[1]), summaryBarParams(c, Ui.T.S1));
        }
        card.addView(detailsBox, new LinearLayout.LayoutParams(-1, -2));
        head.setOnClickListener(v -> {
            summaryOpen = !summaryOpen;
            detailsBox.setVisibility(summaryOpen ? VISIBLE : GONE);
            arrow.setText(summaryOpen ? "\u25B4" : "\u25BE");
        });
        Ui.ripple(c, head);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S1));
        card.setLayoutParams(lp);
        return card;
    }

    private LinearLayout.LayoutParams summaryBarParams(Context c, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Ui.dp(c, 6));
        p.topMargin = Ui.dp(c, topDp);
        return p;
    }

    /** A thin bar: one coloured segment per row, all measured against the weekly target. */
    private View summaryBar(Context c, List<int[]> rows, int target, int sum) {
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(HORIZONTAL);
        bar.setWeightSum(Math.max(target, sum));
        bar.setBackground(Ui.rect(Ui.color(c, R.color.neutral_soft), Ui.dpf(c, 3)));
        bar.setClipToOutline(true);
        for (int[] r : rows) {
            if (r[1] <= 0) continue;
            View seg = new View(c);
            seg.setBackgroundColor(r[0] > 0 ? Subject.color(c, r[0]) : Ui.color(c, R.color.text_hint));
            bar.addView(seg, new LinearLayout.LayoutParams(0, -1, r[1]));
        }
        return bar;
    }

    /** Set by a tap on a day chip: which side the new day's list slides in from (+1 / -1 in screen x). */
    private int slideDir;

    private static int indexOf(int[] a, int v) {
        for (int i = 0; i < a.length; i++) if (a[i] == v) return i;
        return 0;
    }

    private void renderDay(final Context c, List<Block> blocks) {
        final int[] ord = Fmt.orderAll(c);
        final int today = Fmt.dow(System.currentTimeMillis());

        // 7 day chips, a dot under the days that have sessions
        final LinearLayout strip = new LinearLayout(c);
        strip.setOrientation(HORIZONTAL);
        strip.setPadding(Ui.dp(c, Ui.T.S3), 0, Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S2));
        for (final int d : ord) {
            int cnt = 0;
            for (Block b : blocks) if (b.day == d) cnt++;
            boolean sel = d == selDay;
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView chip = new TextView(c);
            chip.setText(Fmt.DAYS_SHORT[d]);
            chip.setTextSize(12);
            chip.setSingleLine(true);
            chip.setGravity(Gravity.CENTER);
            chip.setTypeface(Ui.medium());
            chip.setContentDescription(Fmt.DAYS[d]);
            chip.setBackground(sel ? Ui.rect(Ui.color(c, R.color.accent), Ui.dpf(c, 100)) : null);
            chip.setTextColor(Ui.color(c, sel ? R.color.on_accent : d == today ? R.color.accent : R.color.text_primary));
            chip.setOnClickListener(v -> {
                if (d == selDay) return;
                Ui.tick(v);
                boolean rtl = strip.getLayoutDirection() == LAYOUT_DIRECTION_RTL;
                slideDir = (indexOf(ord, d) > indexOf(ord, selDay) ? 1 : -1) * (rtl ? -1 : 1);
                selDay = d;
                rebuild();
            });
            Ui.press(c, chip);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, Ui.dp(c, 36));
            cp.setMargins(Ui.dp(c, 2), 0, Ui.dp(c, 2), 0);
            cell.addView(chip, cp);
            View dot = new View(c);
            dot.setBackground(Ui.oval(Ui.color(c, R.color.accent)));
            dot.setVisibility(cnt > 0 ? VISIBLE : INVISIBLE);
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(Ui.dp(c, 5), Ui.dp(c, 5));
            dp.topMargin = Ui.dp(c, 3);
            cell.addView(dot, dp);
            strip.addView(cell, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        content.addView(strip, new LinearLayout.LayoutParams(-1, -2));

        // next session today + today's progress toward the goal
        LinearLayout cards = new LinearLayout(c);
        cards.setOrientation(HORIZONTAL);
        cards.setBaselineAligned(false);
        cards.setPadding(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S1), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S2));
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, -1, 1f);
        l1.setMarginEnd(Ui.dp(c, Ui.T.S2));
        cards.addView(nextCard(c, blocks, today), l1);
        cards.addView(progressCard(c), new LinearLayout.LayoutParams(0, -1, 1f));
        content.addView(cards, new LinearLayout.LayoutParams(-1, -2));

        // the day's sessions
        LinearLayout list = new LinearLayout(c);
        list.setOrientation(VERTICAL);
        int sessions = 0;
        for (Block b : blocks) {
            if (b.day != selDay) continue;
            sessions++;
            list.addView(bigCard(c, b));
        }
        if (sessions == 0) list.addView(Ui.footnote(c, "لا يوجد شيء في هذا اليوم. يوم راحة، أو أضف جلسة."));
        final int dayNow = selDay;
        list.addView(Forms.button(c, "＋ أضف جلسة لهذا اليوم", false, v -> editBlockAt(dayNow, 16 * 60, Block.STUDY)));
        content.addView(list, new LinearLayout.LayoutParams(-1, -2));

        if (slideDir != 0) {
            int dir = slideDir;
            slideDir = 0;
            if (Anim.level(c) != Anim.OFF) {
                list.setAlpha(0f);
                list.setTranslationX(dir * Ui.dp(c, 48));
                list.animate().alpha(1f).translationX(0f).setDuration(Anim.D_SHORT).setInterpolator(Anim.OUT).start();
            }
        }
    }

    private LinearLayout miniCard(Context c, CharSequence label) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(VERTICAL);
        card.setBackground(Ui.rect(Ui.color(c, R.color.surface), Ui.dpf(c, Ui.T.R_BTN)));
        card.setPadding(Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S3));
        card.addView(Ui.text(c, label, Ui.T.NOTE, R.color.text_secondary));
        return card;
    }

    private View nextCard(Context c, List<Block> blocks, int today) {
        Calendar now = Calendar.getInstance();
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        Block next = null;
        for (Block b : blocks) {
            if (b.day != today || b.end <= nowMin) continue;
            if (next == null || b.start < next.start) next = b;
        }
        LinearLayout card = miniCard(c, "الجلسة القادمة");
        TextView value = Ui.text(c, next == null ? "لا جلسات متبقية اليوم" : next.title(c), Ui.T.BODY, R.color.text_primary);
        value.setTypeface(Ui.medium());
        value.setMaxLines(2);
        card.addView(value, new LinearLayout.LayoutParams(-2, -2));
        if (next != null) {
            String sub = next.start <= nowMin
                    ? "جارية الآن · تنتهي بعد " + Fmt.dur(next.end - nowMin)
                    : "بعد " + Fmt.dur(next.start - nowMin) + " · " + Fmt.minOfDay(c, next.start);
            card.addView(Ui.text(c, Fmt.n(c, sub), Ui.T.NOTE, R.color.text_secondary), new LinearLayout.LayoutParams(-2, -2));
            final Block nb = next;
            card.setOnClickListener(v -> openBlock(nb));
            Ui.ripple(c, card);
        }
        return card;
    }

    private View progressCard(Context c) {
        int goal = Math.max(1, Store.i(c, "goal_min", 120));
        int done = StudyLog.todayMinutes(c);
        LinearLayout card = miniCard(c, "ساعات الدراسة اليوم");
        TextView value = Ui.text(c, Fmt.n(c, Fmt.dur(done) + " / " + Fmt.dur(goal)), Ui.T.BODY, R.color.text_primary);
        value.setTypeface(Ui.medium());
        value.setSingleLine(true);
        card.addView(value, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(HORIZONTAL);
        bar.setWeightSum(1f);
        bar.setBackground(Ui.rect(Ui.color(c, R.color.neutral_soft), Ui.dpf(c, 3)));
        float pct = Math.min(1f, done / (float) goal);
        View fill = new View(c);
        fill.setBackground(Ui.rect(Ui.color(c, done >= goal ? R.color.ok : R.color.accent), Ui.dpf(c, 3)));
        bar.addView(fill, new LinearLayout.LayoutParams(0, -1, pct));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, Ui.dp(c, 6));
        bl.topMargin = Ui.dp(c, Ui.T.S2);
        card.addView(bar, bl);
        return card;
    }

    /** Big card of the day view: subject colour edge, time range, subject and a type badge. */
    private View bigCard(final Context c, final Block b) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setMinimumHeight(Ui.dp(c, 76));
        card.setBackground(Ui.rect(Ui.color(c, R.color.surface), Ui.dpf(c, Ui.T.R_CARD)));
        int col = b.subjectId > 0 ? Subject.color(c, b.subjectId) : Ui.color(c, R.color.text_hint);
        View bar = new View(c);
        bar.setBackground(Ui.rect(col, Ui.dpf(c, 3)));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(Ui.dp(c, 6), -1);
        bp.setMargins(Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S3));
        card.addView(bar, bp);

        LinearLayout col2 = new LinearLayout(c);
        col2.setOrientation(VERTICAL);
        col2.setPadding(0, Ui.dp(c, Ui.T.S3), 0, Ui.dp(c, Ui.T.S3));
        LinearLayout top = new LinearLayout(c);
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView time = Ui.tabular(Ui.text(c, Fmt.n(c, b.range(c)), 18, R.color.text_primary));
        time.setTypeface(Ui.medium());
        top.addView(time, new LinearLayout.LayoutParams(0, -2, 1f));
        int tc = b.type == Block.LECTURE ? Ui.color(c, R.color.info)
                : b.type == Block.REVIEW ? Ui.color(c, R.color.violet) : Ui.color(c, R.color.accent);
        TextView badge = new TextView(c);
        badge.setText(Block.TYPES[b.type]);
        badge.setTextSize(12);
        badge.setTypeface(Ui.medium());
        badge.setTextColor(tc);
        badge.setBackground(Ui.rect(Ui.alpha(tc, 0x26), Ui.dpf(c, 100)));
        badge.setPadding(Ui.dp(c, Ui.T.S2), Ui.dp(c, 2), Ui.dp(c, Ui.T.S2), Ui.dp(c, 2));
        LinearLayout.LayoutParams bgp = new LinearLayout.LayoutParams(-2, -2);
        bgp.setMarginStart(Ui.dp(c, Ui.T.S2));
        top.addView(badge, bgp);
        col2.addView(top, new LinearLayout.LayoutParams(-1, -2));
        TextView subj = Ui.text(c, b.title(c), Ui.T.BODY, R.color.text_secondary);
        subj.setSingleLine(true);
        col2.addView(subj, new LinearLayout.LayoutParams(-2, -2));
        card.addView(col2, new LinearLayout.LayoutParams(0, -2, 1f));

        if (b.type == Block.STUDY || b.type == Block.REVIEW) {
            ImageButton play = Ui.iconButton(c, R.drawable.ic_play_fill, R.string.cd_play, true, v -> startBlock(b));
            card.addView(play, new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.MIN_TOUCH), Ui.dp(c, Ui.T.MIN_TOUCH)));
        } else {
            card.setPaddingRelative(0, 0, Ui.dp(c, Ui.T.S3), 0);
        }
        card.setOnClickListener(v -> openBlock(b));
        Ui.ripple(c, card);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S1), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S1));
        card.setLayoutParams(lp);
        return card;
    }

    private static final String[] EXAMPLE_SUBJECTS = {"رياضيات", "فيزياء", "لغة إنجليزية"};

    /** Nothing planned yet: one sentence, the wizard, a manual add and (while subjects are missing) quick example subjects. */
    private void renderEmpty(final Context c) {
        LinearLayout e = Ui.emptyState(c, "ما عندك جلسات بعد. ابدأ بالمعالج أو أضف أول جلسة بنفسك.", "", 1);
        e.getChildAt(2).setVisibility(GONE);   // the sentence above is the whole message
        e.setPadding(Ui.dp(c, 40), Ui.dp(c, 32), Ui.dp(c, 40), Ui.dp(c, Ui.T.S3));
        content.addView(e, new LinearLayout.LayoutParams(-1, -2));

        // example chips: only while the student has no subjects, or only picked examples so far
        List<Subject> subs = Subject.all(c);
        boolean onlyExamples = true;
        List<String> have = new ArrayList<>();
        for (Subject s : subs) {
            have.add(s.name);
            boolean ex = false;
            for (String n : EXAMPLE_SUBJECTS) if (n.equals(s.name)) ex = true;
            if (!ex) onlyExamples = false;
        }
        if (onlyExamples) {
            HorizontalScrollView hs = new HorizontalScrollView(c);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            row.setPadding(Ui.dp(c, Ui.T.S4), 0, Ui.dp(c, Ui.T.S2), 0);
            for (final String n : EXAMPLE_SUBJECTS) {
                if (have.contains(n)) continue;
                row.addView(Ui.chipView(c, "＋ " + n, v -> {
                    Ui.tick(v);
                    Subject s = new Subject();
                    s.name = n;
                    s.color = Subject.PALETTE[Subject.all(c).size() % Subject.PALETTE.length];
                    Subject.save(c, s);
                    rebuild();
                }));
            }
            if (row.getChildCount() > 0) {
                hs.addView(row);
                content.addView(Ui.footnote(c, "أضف موادك بلمسة:"));
                content.addView(hs, new LinearLayout.LayoutParams(-1, -2));
            }
        }
        content.addView(Forms.primary(c, "ابدأ المعالج", v -> Ui.go(c, new Intent(c, WizardActivity.class))));
        content.addView(Forms.button(c, "أضف جلسة", false, v -> editBlock(0, Block.STUDY)));
    }

    private void renderTimeline(Context c, List<Block> blocks) {
        int today = Fmt.dow(System.currentTimeMillis());
        for (int d : Fmt.orderAll(c)) {
            List<Block> day = new ArrayList<>();
            for (Block b : blocks) if (b.day == d) day.add(b);
            if (day.isEmpty()) continue;
            content.addView(Ui.sectionTitle(c, Fmt.DAYS[d] + (d == today ? "  ·  اليوم" : "")));
            for (int i = 0; i < day.size(); i++) {
                Block b = day.get(i);
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(HORIZONTAL);
                row.setPaddingRelative(Ui.dp(c, Ui.T.S4), 0, Ui.dp(c, Ui.T.S4), 0);
                FrameLayout rail = new FrameLayout(c);
                View lineV = new View(c);
                lineV.setBackgroundColor(Ui.color(c, R.color.stroke));
                FrameLayout.LayoutParams ll = new FrameLayout.LayoutParams(Ui.dp(c, 2), -1, Gravity.CENTER_HORIZONTAL);
                if (i == 0) ll.topMargin = Ui.dp(c, Ui.T.S5);
                if (i == day.size() - 1) ll.bottomMargin = Ui.dp(c, 40);
                rail.addView(lineV, ll);
                View dot = new View(c);
                int col = b.color(c);
                dot.setBackground(Ui.oval(col));
                rail.addView(dot, new FrameLayout.LayoutParams(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S4), Gravity.CENTER_HORIZONTAL | Gravity.TOP));
                ((FrameLayout.LayoutParams) dot.getLayoutParams()).topMargin = Ui.dp(c, Ui.T.S4);
                row.addView(rail, new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.S5), -1));
                View card = blockCard(c, b);
                LinearLayout.LayoutParams cl = (LinearLayout.LayoutParams) card.getLayoutParams();
                cl.setMargins(Ui.dp(c, Ui.T.S2), Ui.dp(c, Ui.T.S1), 0, Ui.dp(c, Ui.T.S1));
                row.addView(card, new LinearLayout.LayoutParams(0, -2, 1f));
                ((LinearLayout.LayoutParams) card.getLayoutParams()).setMargins(Ui.dp(c, Ui.T.S2), Ui.dp(c, Ui.T.S1), 0, Ui.dp(c, Ui.T.S1));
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
            card.setBackground(Ui.rect(Ui.color(c, R.color.surface), Ui.dpf(c, Ui.T.R_BTN)));
            card.setPadding(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S3));
            LinearLayout head = new LinearLayout(c);
            head.setOrientation(HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            View dot = new View(c);
            dot.setBackground(Ui.oval(col));
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S4));
            dp.setMarginEnd(Ui.dp(c, Ui.T.S3));
            head.addView(dot, dp);
            TextView name = Ui.text(c, sid > 0 ? Subject.name(c, sid) : "بدون مادة", Ui.T.BODY, R.color.text_primary);
            name.setTypeface(Ui.medium());
            head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            head.addView(Ui.text(c, Fmt.n(c, Fmt.dur(study)), Ui.T.NOTE, R.color.text_secondary));
            card.addView(head);
            Exam ex = sid > 0 ? Exam.nextFor(c, sid) : null;
            if (ex != null) {
                TextView t = Ui.text(c, "الامتحان " + Fmt.dayWord(c, Fmt.daysFromToday(ex.date)), Ui.T.NOTE, R.color.warn);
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
            hl.topMargin = Ui.dp(c, Ui.T.S3);
            card.addView(hs, hl);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
            cl.setMargins(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S1), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S2));
            content.addView(card, cl);
        }
    }

    private View blockCard(final Context c, final Block b) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.rect(Ui.color(c, R.color.surface), Ui.dpf(c, Ui.T.R_BTN)));
        row.setPaddingRelative(0, 0, Ui.dp(c, Ui.T.S2), 0);
        int col = b.color(c);
        View bar = new View(c);
        bar.setBackground(Ui.rect(col, Ui.dpf(c, 3)));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.S1), Ui.dp(c, 44));
        bp.setMargins(Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S3));
        row.addView(bar, bp);
        LinearLayout col2 = new LinearLayout(c);
        col2.setOrientation(VERTICAL);
        col2.addView(Ui.text(c, b.title(c), Ui.T.BODY, R.color.text_primary));
        TextView sub = Ui.text(c, Fmt.n(c, b.range(c)) + " · " + Block.TYPES[b.type], Ui.T.NOTE, R.color.text_secondary);
        col2.addView(sub, new LinearLayout.LayoutParams(-2, -2));
        row.addView(col2, new LinearLayout.LayoutParams(0, -2, 1f));
        if (b.type == Block.STUDY || b.type == Block.REVIEW) {
            ImageButton play = Ui.iconButton(c, R.drawable.ic_play_fill, R.string.cd_play, true, v -> startBlock(b));
            row.addView(play, new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.MIN_TOUCH), Ui.dp(c, Ui.T.MIN_TOUCH)));
        }
        ImageButton del = Ui.iconButton(c, R.drawable.ic_delete, R.string.cd_delete, false, v -> deleteBlock(b));
        del.setImageTintList(ColorStateList.valueOf(Ui.color(c, R.color.bad)));
        row.addView(del, new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.MIN_TOUCH), Ui.dp(c, Ui.T.MIN_TOUCH)));
        row.setOnClickListener(v -> openBlock(b));
        Ui.ripple(c, row);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S1), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S1));
        row.setLayoutParams(lp);
        return row;
    }

    /** Deletes a block at once and offers to bring it back. */
    private void deleteBlock(final Block b) {
        final Context c = getContext();
        Block.delete(c, b.id);
        host.undo("حُذف من البرنامج", () -> Block.save(c, b));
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
