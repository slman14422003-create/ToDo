package com.todo.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** The task list: tick to finish, tap to edit, swipe to delete (with undo), play to study it with the timer. */
final class TasksTab extends TabView {
    private final Header header;
    private final RecyclerView rv;
    private final LinearLayout empty;
    private final Adapter adapter = new Adapter();
    private final List<Task> items = new ArrayList<>();
    private int filter;
    private int prioFilter = -1, subjectFilter, dateFilter;
    private String query = "";
    private String stamp = "";
    private boolean wasEmpty = true;
    private final LinearLayout filtersPanel;
    private final LinearLayout detail;
    private final View detailHost;
    private final EditText addField;
    private final ImageButton filterBtn;
    private int selTask;

    TasksTab(Context c, Host h) {
        super(c, h);
        header = new Header(c, "المهام").tab(1);
        addView(header, new LayoutParams(-1, -2));

        // search + filter toggle
        LinearLayout searchRow = new LinearLayout(c);
        searchRow.setOrientation(HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setBackground(Ui.rect(Ui.color(c, R.color.neutral_soft), Ui.dpf(c, Ui.T.R_BTN)));
        searchRow.setPaddingRelative(Ui.dp(c, Ui.T.S3), 0, Ui.dp(c, Ui.T.S1), 0);
        android.widget.ImageView sIcon = new android.widget.ImageView(c);
        sIcon.setImageResource(R.drawable.ic_search);
        sIcon.setImageTintList(ColorStateList.valueOf(Ui.color(c, R.color.text_hint)));
        searchRow.addView(sIcon, new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S4)));
        final EditText search = Forms.field(c, "ابحث بالمهام", "", false);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setContentDescription(c.getString(R.string.cd_search));
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence a, int x, int y, int z) {
            }

            @Override
            public void onTextChanged(CharSequence a, int x, int y, int z) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                query = e.toString().trim();
                refresh();
            }
        });
        searchRow.addView(search, new LinearLayout.LayoutParams(0, Ui.dp(c, 44), 1f));
        filterBtn = Ui.iconButton(c, R.drawable.ic_sliders, R.string.cd_filter, false, v -> toggleFilters());
        searchRow.addView(filterBtn, new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.MIN_TOUCH), Ui.dp(c, Ui.T.MIN_TOUCH)));
        LayoutParams srp = new LayoutParams(-1, -2);
        srp.setMargins(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S1), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S2));
        addView(searchRow, srp);

        filtersPanel = new LinearLayout(c);
        filtersPanel.setOrientation(VERTICAL);
        filtersPanel.setVisibility(GONE);
        LayoutParams fpl = new LayoutParams(-1, -2);
        fpl.setMargins(0, 0, 0, Ui.dp(c, Ui.T.S1));
        addView(filtersPanel, fpl);

        LinearLayout seg = Ui.segmented(c, new CharSequence[]{"الكل", "اليوم", "القادمة", "منجزة"}, 0, i -> {
            filter = i;
            refresh();
        });
        LayoutParams slp = new LayoutParams(-1, -2);
        slp.setMargins(Ui.dp(c, Ui.T.S4), Ui.dp(c, 2), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S2));
        addView(seg, slp);

        // list (and, on wide screens, the detail pane beside it)
        LinearLayout split = new LinearLayout(c);
        split.setOrientation(HORIZONTAL);
        addView(split, new LayoutParams(-1, 0, 1f));
        FrameLayout holder = new FrameLayout(c);
        split.addView(holder, new LinearLayout.LayoutParams(0, -1, 3f));
        rv = new RecyclerView(c);
        rv.setLayoutManager(new LinearLayoutManager(c));
        rv.setAdapter(adapter);
        rv.setClipToPadding(false);
        rv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rv.setPadding(0, Ui.dp(c, Ui.T.S1), 0, Ui.dp(c, Ui.T.S4));
        holder.addView(rv, new FrameLayout.LayoutParams(-1, -1));
        empty = Ui.emptyState(c, "لا توجد مهام هنا", "اكتب مهمتك التالية في الأسفل", 0);
        holder.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        header.bindScroll(rv);

        ScrollView dsv = new ScrollView(c);
        dsv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        detail = new LinearLayout(c);
        detail.setOrientation(VERTICAL);
        detail.setPadding(Ui.dp(c, Ui.T.S2), Ui.dp(c, Ui.T.S1), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S4));
        dsv.addView(detail, new ViewGroup.LayoutParams(-1, -2));
        split.addView(dsv, new LinearLayout.LayoutParams(0, -1, 2f));
        detailHost = dsv;
        applyPanes();

        // persistent add bar: Enter adds, the mic dictates
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(Ui.rect(Ui.color(c, R.color.surface), Ui.dpf(c, Ui.T.R_BTN)));
        bar.setPaddingRelative(Ui.dp(c, Ui.T.S1), 0, Ui.dp(c, Ui.T.S1), 0);
        addField = Forms.field(c, "＋ أضف مهمة جديدة", "", false);
        addField.setImeOptions(EditorInfo.IME_ACTION_DONE);
        addField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        addField.setOnEditorActionListener((tv, action, ev) -> {
            boolean enter = action == EditorInfo.IME_ACTION_DONE || (ev != null && ev.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER);
            if (enter) quickAdd(addField.getText().toString());
            return enter;
        });
        bar.addView(addField, new LinearLayout.LayoutParams(0, Ui.dp(c, 52), 1f));
        ImageButton mic = Ui.iconButton(c, R.drawable.ic_mic, R.string.cd_mic, false, v -> host.voice(text -> {
            if (text != null && !text.trim().isEmpty()) quickAdd(text);
        }));
        bar.addView(mic, new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.MIN_TOUCH), Ui.dp(c, Ui.T.MIN_TOUCH)));
        ImageButton plus = Ui.iconButton(c, R.drawable.ic_add, R.string.cd_add, true, v -> quickAdd(addField.getText().toString()));
        bar.addView(plus, new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.MIN_TOUCH), Ui.dp(c, Ui.T.MIN_TOUCH)));
        LayoutParams bp = new LayoutParams(-1, -2);
        bp.setMargins(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S1), Ui.dp(c, Ui.T.S4), Ui.dp(c, 96));
        addView(bar, bp);

        buildFilters();

        new ItemTouchHelper(new SwipeDelete(c, pos -> {
            if (pos < 0 || pos >= items.size()) return;
            final Task t = items.get(pos);
            items.remove(pos);
            adapter.notifyItemRemoved(pos);
            Task.delete(c, t.id);
            host.undo("حُذفت المهمة", () -> Task.save(c, t));
        }).filter(pos -> pos >= 0 && pos < items.size() && !items.get(pos).done)
                .mover((from, to) -> {
                    if (from < 0 || to < 0 || from >= items.size() || to >= items.size() || items.get(to).done) return false;
                    Task moved = items.remove(from);
                    items.add(to, moved);
                    adapter.notifyItemMoved(from, to);
                    return true;
                }).onDropped(() -> {
                    List<Task> open = new ArrayList<>();
                    for (Task t : items) if (!t.done) open.add(t);
                    Task.saveOrder(c, open);
                })).attachToRecyclerView(rv);
    }

    private boolean twoPane() {
        Context c = getContext();
        return Screen.isTabletUp(c) || (Screen.isLandscape(c) && c.getResources().getConfiguration().screenWidthDp >= 840);
    }

    private void applyPanes() {
        detailHost.setVisibility(twoPane() ? VISIBLE : GONE);
    }

    @Override
    void onScreenChanged() {
        applyPanes();
        refresh();
    }

    private void quickAdd(String raw) {
        Context c = getContext();
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty()) {
            Anim.shake(addField);
            return;
        }
        Task t = new Task();
        t.title = name;
        t.subjectId = subjectFilter > 0 ? subjectFilter : Pomo.subject(c);
        if (filter == 1) t.due = Fmt.startOfDay(System.currentTimeMillis());
        if (t.due > 0) t.remindMin = 0;
        if (prioFilter >= 0) t.priority = prioFilter;
        Task.save(c, t);
        addField.setText("");
        Ui.tick(addField);
    }

    private void toggleFilters() {
        boolean show = filtersPanel.getVisibility() != VISIBLE;
        filtersPanel.setVisibility(show ? VISIBLE : GONE);
        if (show) {
            buildFilters();
            if (Anim.level(getContext()) != Anim.OFF) Anim.riseIn(filtersPanel, 16f, 0L);
        }
        filterBtn.setImageTintList(ColorStateList.valueOf(Ui.color(getContext(),
                show || activeFilters() > 0 ? R.color.accent : R.color.text_primary)));
    }

    private int activeFilters() {
        return (prioFilter >= 0 ? 1 : 0) + (subjectFilter > 0 ? 1 : 0) + (dateFilter > 0 ? 1 : 0);
    }

    private HorizontalScrollView chipRow(CharSequence[] labels, int selected, final Ui.IntCb cb) {
        Context c = getContext();
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(HORIZONTAL);
        row.setPaddingRelative(Ui.dp(c, Ui.T.S4), Ui.dp(c, 2), Ui.dp(c, Ui.T.S2), Ui.dp(c, Ui.T.S1));
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView chip = Ui.chipView(c, labels[i], v -> {
                cb.on(idx);
                buildFilters();
                refresh();
            });
            if (i == selected) {
                chip.setBackground(Ui.rect(Ui.color(c, R.color.accent), Ui.dpf(c, 100)));
                chip.setTextColor(Ui.color(c, R.color.on_accent));
            }
            row.addView(chip);
        }
        hs.addView(row);
        return hs;
    }

    private void buildFilters() {
        final Context c = getContext();
        filtersPanel.removeAllViews();
        filtersPanel.addView(chipRow(new CharSequence[]{"كل الأولويات", "منخفضة", "عادية", "عالية"}, prioFilter + 1,
                i -> prioFilter = i - 1));
        final List<Subject> subs = Subject.all(c);
        CharSequence[] sl = new CharSequence[subs.size() + 1];
        sl[0] = "كل المواد";
        int sel = 0;
        for (int i = 0; i < subs.size(); i++) {
            sl[i + 1] = subs.get(i).name;
            if (subs.get(i).id == subjectFilter) sel = i + 1;
        }
        if (subs.size() > 0) {
            filtersPanel.addView(chipRow(sl, sel, i -> subjectFilter = i == 0 ? 0 : subs.get(i - 1).id));
        }
        filtersPanel.addView(chipRow(new CharSequence[]{"أي وقت", "اليوم", "هذا الأسبوع", "متأخرة"}, dateFilter, i -> dateFilter = i));
        if (Store.b(c, "t_manual", false)) {
            filtersPanel.addView(chipRow(new CharSequence[]{"ترتيبي اليدوي مفعّل — اضغط للرجوع للترتيب التلقائي"}, 0, i -> {
                Store.putB(c, "t_manual", false);
            }));
        }
    }

    private boolean matches(Task t, Context c) {
        boolean keep;
        switch (filter) {
            case 1:
                keep = !t.done && (t.isToday() || t.overdue());
                break;
            case 2:
                keep = !t.done && (t.due == 0 || Fmt.daysFromToday(t.due) > 0);
                break;
            case 3:
                keep = t.done;
                break;
            default:
                keep = true;
                break;
        }
        if (!keep) return false;
        if (prioFilter >= 0 && t.priority != prioFilter) return false;
        if (subjectFilter > 0 && t.subjectId != subjectFilter) return false;
        if (dateFilter == 1 && !(t.isToday() || t.overdue())) return false;
        if (dateFilter == 2) {
            int d = t.due > 0 ? Fmt.daysFromToday(t.due) : 99;
            if (t.done || d < 0 || d > 6) return false;
        }
        if (dateFilter == 3 && !t.overdue()) return false;
        if (!query.isEmpty()) {
            String q = query.toLowerCase();
            boolean hit = t.title.toLowerCase().contains(q) || t.notes.toLowerCase().contains(q);
            Subject sj = Subject.get(c, t.subjectId);
            if (!hit && sj != null && sj.name.toLowerCase().contains(q)) hit = true;
            for (Task.Sub sub : t.subs) if (!hit && sub.t.toLowerCase().contains(q)) hit = true;
            if (!hit) return false;
        }
        return true;
    }

    private void snoozeMenu(final Task t) {
        final Context c = getContext();
        Pick.choose(c, "تأجيل المهمة", new String[]{"غداً", "الأسبوع القادم"}, -1, w -> {
            Task.snooze(c, t.id, w == 0 ? 1 : 7);
            Ui.toast(c, w == 0 ? "انأجلت لبكرة" : "انأجلت للأسبوع الجاي");
        });
    }

    private void showDetail() {
        final Context c = getContext();
        detail.removeAllViews();
        Task t = selTask == 0 ? null : Task.get(c, selTask);
        if (t == null) {
            selTask = 0;
            detail.addView(Ui.emptyState(c, "اختر مهمة", "اضغط على أي مهمة لعرض تفاصيلها هنا", 0),
                    new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        final Task task = t;
        TextView title = Ui.text(c, t.title, Ui.T.TITLE, R.color.text_primary);
        title.setTypeface(Ui.medium());
        title.setPadding(Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S2), Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S1));
        detail.addView(title);
        StringBuilder meta = new StringBuilder();
        Subject sj = Subject.get(c, t.subjectId);
        if (sj != null) meta.append(sj.name);
        String due = t.dueLabel(c);
        if (!due.isEmpty()) meta.append(meta.length() > 0 ? "  ·  " : "").append(due);
        meta.append(meta.length() > 0 ? "  ·  " : "").append(Task.PRIORITY[Math.max(0, Math.min(2, t.priority))]);
        if (t.repeat != Task.REPEAT_NONE) meta.append("  ·  ").append(t.repeatLabel());
        TextView m = Ui.text(c, Fmt.n(c, meta.toString()), 14, t.overdue() ? R.color.bad : R.color.text_secondary);
        m.setPadding(Ui.dp(c, Ui.T.S3), 0, Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S2));
        detail.addView(m);
        if (!t.notes.isEmpty()) {
            TextView n = Ui.text(c, t.notes, Ui.T.BODY, R.color.text_primary);
            n.setPadding(Ui.dp(c, Ui.T.S3), 0, Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S2));
            detail.addView(n);
        }
        for (int i = 0; i < t.subs.size(); i++) {
            final int idx = i;
            final Task.Sub sub = t.subs.get(i);
            android.widget.CheckBox cb = new android.widget.CheckBox(c);
            cb.setText(sub.t);
            cb.setTextSize(Ui.T.BODY);
            cb.setMinHeight(Ui.dp(c, Ui.T.MIN_TOUCH));
            cb.setChecked(sub.x);
            cb.setOnCheckedChangeListener((b, on) -> Task.setSub(c, task.id, idx, on));
            detail.addView(cb);
        }
        detail.addView(Forms.primary(c, "تعديل", v -> host.editTask(task.id)));
        if (!t.done) {
            detail.addView(Forms.button(c, "ابدأ جلسة لهذه المهمة", false, v -> startStudy(task)));
            detail.addView(Forms.button(c, "تأجيل", false, v -> snoozeMenu(task)));
        }
    }

    private void applyDetailSelection() {
        if (!twoPane()) return;
        showDetail();
    }

    @Override
    ViewGroup enterTarget() {
        return rv;
    }

    /** Item animations follow the motion level: none, short, or the normal length. */
    private void applyMotion() {
        int lv = Anim.level(getContext());
        if (lv == Anim.OFF) {
            if (rv.getItemAnimator() != null) rv.setItemAnimator(null);
            return;
        }
        if (rv.getItemAnimator() == null) rv.setItemAnimator(new DefaultItemAnimator());
        RecyclerView.ItemAnimator a = rv.getItemAnimator();
        if (a instanceof SimpleItemAnimator) ((SimpleItemAnimator) a).setSupportsChangeAnimations(false);
        long d = lv == Anim.FULL ? 260L : 150L;
        a.setAddDuration(d);
        a.setRemoveDuration(d);
        a.setMoveDuration(d);
        a.setChangeDuration(d);
    }

    /** Anything that changes how every row reads without changing the task itself (day, digits, subject names and colours). */
    private String displayStamp(Context c) {
        int h = 7;
        for (Subject s : Subject.all(c)) h = 31 * h + s.name.hashCode() + s.color;
        Calendar cal = Calendar.getInstance();
        return cal.get(Calendar.YEAR) + ":" + cal.get(Calendar.DAY_OF_YEAR) + ":" + Store.b(c, "hindi", false) + ":" + h;
    }

    private static boolean sameContent(Task a, Task b) {
        return a.done == b.done && a.priority == b.priority && a.subjectId == b.subjectId && a.due == b.due
                && a.hasTime == b.hasTime && a.estimate == b.estimate && a.spent == b.spent && a.title.equals(b.title)
                && a.repeat == b.repeat && a.repeatMask == b.repeatMask && a.subs.size() == b.subs.size()
                && a.subsDone() == b.subsDone() && a.order == b.order;
    }

    @Override
    void fabAction() {
        host.editTask(0);
    }

    @Override
    void refresh() {
        Context c = getContext();
        applyMotion();
        final List<Task> before = new ArrayList<>(items);
        List<Task> all = Task.sorted(c);
        items.clear();
        int open = 0;
        for (Task t : all) {
            if (!t.done) open++;
            if (matches(t, c)) items.add(t);
        }
        applyDetailSelection();
        header.setSubtitle(open == 0 ? "كل مهامك منجزة" : Fmt.n(c, open + " مهمة متبقية"));
        filterBtn.setImageTintList(ColorStateList.valueOf(Ui.color(c,
                filtersPanel.getVisibility() == VISIBLE || activeFilters() > 0 ? R.color.accent : R.color.text_primary)));
        boolean nowEmpty = items.isEmpty();
        empty.setVisibility(nowEmpty ? VISIBLE : GONE);
        rv.setVisibility(nowEmpty ? INVISIBLE : VISIBLE);
        if (nowEmpty && !wasEmpty) Anim.popIn(empty);
        wasEmpty = nowEmpty;

        String now = displayStamp(c);
        if (!now.equals(stamp) || before.isEmpty()) {
            stamp = now;
            adapter.notifyDataSetChanged();
            return;
        }
        // only what really changed is animated: ticked tasks glide to the end, new ones fade in, deleted ones close up
        DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return before.size();
            }

            @Override
            public int getNewListSize() {
                return items.size();
            }

            @Override
            public boolean areItemsTheSame(int o, int n) {
                return before.get(o).id == items.get(n).id;
            }

            @Override
            public boolean areContentsTheSame(int o, int n) {
                return sameContent(before.get(o), items.get(n));
            }
        }, true).dispatchUpdatesTo(adapter);
    }

    @Override
    void scrollToTop() {
        rv.smoothScrollToPosition(0);
    }

    private void startStudy(Task t) {
        Context c = getContext();
        if (Pomo.state(c) != Pomo.IDLE) {
            Ui.toast(c, "في جلسة شغّالة، خلّصها أول");
            return;
        }
        if (Pomo.mode(c) != Pomo.FOCUS) Pomo.setMode(c, Pomo.FOCUS);
        Pomo.setTask(c, t.id, t.subjectId);
        Ui.toast(c, "جاهز: " + t.title);
        host.toTimer();
    }

    private final class VH extends RecyclerView.ViewHolder {
        final ImageView check;
        final TextView title;
        final TextView sub;
        final ImageButton play;
        final ImageButton snooze;
        final View edge;

        VH(View v, ImageView check, TextView title, TextView sub, ImageButton play, ImageButton snooze, View edge) {
            super(v);
            this.check = check;
            this.title = title;
            this.sub = sub;
            this.play = play;
            this.snooze = snooze;
            this.edge = edge;
        }
    }

    private final class Adapter extends RecyclerView.Adapter<VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            Context c = parent.getContext();
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(Ui.rect(Ui.color(c, R.color.surface), Ui.dpf(c, Ui.T.R_BTN)));
            row.setPaddingRelative(0, Ui.dp(c, Ui.T.S2), Ui.dp(c, Ui.T.S1), Ui.dp(c, Ui.T.S2));
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(-1, -2);
            lp.setMargins(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S1), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S1));
            row.setLayoutParams(lp);

            View edge = new View(c);
            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.S1), Ui.dp(c, 36));
            ep.setMarginEnd(Ui.dp(c, Ui.T.S3));
            ep.setMarginStart(Ui.dp(c, 2));
            row.addView(edge, ep);

            ImageView check = new ImageView(c);
            check.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            int cp = Ui.dp(c, Ui.T.S1);
            check.setPadding(cp, cp, cp, cp);
            FrameLayout ckHolder = new FrameLayout(c);
            ckHolder.addView(check, new FrameLayout.LayoutParams(Ui.dp(c, 30), Ui.dp(c, 30), Gravity.CENTER));
            check.setContentDescription("إنجاز");
            LinearLayout.LayoutParams ckp = new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.MIN_TOUCH), Ui.dp(c, Ui.T.MIN_TOUCH));
            ckp.setMarginEnd(Ui.dp(c, Ui.T.S1));
            row.addView(ckHolder, ckp);
            ckHolder.setOnClickListener(v -> check.performClick());

            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            TextView title = Ui.text(c, "", Ui.T.BODY, R.color.text_primary);
            TextView sub = Ui.text(c, "", Ui.T.NOTE, R.color.text_secondary);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, -2);
            sp.topMargin = Ui.dp(c, 3);
            col.addView(title);
            col.addView(sub, sp);
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));

            ImageButton snooze = Ui.iconButton(c, R.drawable.ic_clock, R.string.cd_snooze, false, null);
            row.addView(snooze, new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.MIN_TOUCH), Ui.dp(c, Ui.T.MIN_TOUCH)));
            ImageButton play = Ui.iconButton(c, R.drawable.ic_play_fill, R.string.cd_play, true, null);
            row.addView(play, new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.MIN_TOUCH), Ui.dp(c, Ui.T.MIN_TOUCH)));
            Ui.ripple(c, row);
            return new VH(row, check, title, sub, play, snooze, edge);
        }

        @Override
        public void onBindViewHolder(@NonNull VH vh, int position) {
            final Context c = vh.itemView.getContext();
            final Task t = items.get(position);

            vh.title.setText(t.title);
            if (t.done) {
                vh.title.setPaintFlags(vh.title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                vh.title.setTextColor(Ui.color(c, R.color.text_hint));
            } else {
                vh.title.setPaintFlags(vh.title.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
                vh.title.setTextColor(Ui.color(c, R.color.text_primary));
            }

            SpannableStringBuilder b = new SpannableStringBuilder();
            Subject s = Subject.get(c, t.subjectId);
            if (s != null) {
                b.append("\u25CF ");
                b.setSpan(new ForegroundColorSpan(s.color), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                b.append(s.name);
            }
            String due = t.dueLabel(c);
            if (!due.isEmpty()) {
                if (b.length() > 0) b.append("  \u00B7  ");
                int from = b.length();
                b.append(due);
                if (t.overdue()) {
                    b.setSpan(new ForegroundColorSpan(Ui.color(c, R.color.bad)), from, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            if (t.estimate > 0) {
                if (b.length() > 0) b.append("  \u00B7  ");
                b.append(Fmt.n(c, t.spent + "/" + t.estimate + " جلسات"));
            }
            if (!t.subs.isEmpty()) {
                if (b.length() > 0) b.append("  \u00B7  ");
                b.append(Fmt.n(c, t.subsDone() + "/" + t.subs.size() + " فرعية"));
            }
            if (t.repeat != Task.REPEAT_NONE) {
                if (b.length() > 0) b.append("  \u00B7  ");
                b.append("\u21BB ").append(t.repeatLabel());
            }
            if (t.priority == 2 && !t.done) {
                if (b.length() > 0) b.append("  \u00B7  ");
                int from = b.length();
                b.append("مهمة مهمة!");
                b.setSpan(new ForegroundColorSpan(Ui.color(c, R.color.warn)), from, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            int edgeColor = t.done ? Ui.color(c, R.color.stroke)
                    : t.priority == 2 ? Ui.color(c, R.color.bad)
                    : t.priority == 0 ? Ui.color(c, R.color.text_hint) : Ui.color(c, R.color.accent);
            vh.edge.setBackground(Ui.rect(edgeColor, Ui.dpf(c, 2)));
            vh.sub.setText(b);
            vh.sub.setVisibility(b.length() == 0 ? GONE : VISIBLE);

            GradientDrawable ring = new GradientDrawable();
            ring.setShape(GradientDrawable.OVAL);
            if (t.done) {
                ring.setColor(Ui.color(c, R.color.accent));
                vh.check.setImageResource(R.drawable.ic_check);
                vh.check.setImageTintList(ColorStateList.valueOf(Color.WHITE));
            } else {
                ring.setColor(0);
                ring.setStroke(Ui.dp(c, 2), Ui.color(c, t.priority == 2 ? R.color.bad : R.color.text_hint));
                vh.check.setImageDrawable(null);
            }
            vh.check.setBackground(ring);
            vh.check.setOnClickListener(v -> {
                Ui.tick(v);
                if (!t.done) Anim.checkPop(v);
                Task.setDone(c, t.id, !t.done);
            });
            vh.play.setVisibility(t.done ? GONE : VISIBLE);
            vh.play.setOnClickListener(v -> startStudy(t));
            vh.snooze.setVisibility(t.done ? GONE : VISIBLE);
            vh.snooze.setOnClickListener(v -> snoozeMenu(t));
            vh.itemView.setOnClickListener(v -> {
                if (twoPane()) {
                    selTask = t.id;
                    showDetail();
                } else {
                    host.editTask(t.id);
                }
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }
    }
}
