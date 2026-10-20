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
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** The task list: tick to finish, tap to edit, swipe to delete (with undo), play to study it with the timer. */
final class TasksTab extends TabView {
    private final Header header;
    private final RecyclerView rv;
    private final LinearLayout empty;
    private final Adapter adapter = new Adapter();
    private final List<Task> items = new ArrayList<>();
    private int filter;

    TasksTab(Context c, Host h) {
        super(c, h);
        header = new Header(c, "المهام");
        header.addButton(R.drawable.ic_add, R.string.cd_add, true, v -> host.editTask(0));
        addView(header, new LayoutParams(-1, -2));

        LinearLayout seg = Ui.segmented(c, new CharSequence[]{"الكل", "اليوم", "القادمة", "منجزة"}, 0, i -> {
            filter = i;
            refresh();
        });
        LayoutParams slp = new LayoutParams(-1, -2);
        slp.setMargins(Ui.dp(c, 16), Ui.dp(c, 4), Ui.dp(c, 16), Ui.dp(c, 8));
        addView(seg, slp);

        FrameLayout holder = new FrameLayout(c);
        addView(holder, new LayoutParams(-1, 0, 1f));
        rv = new RecyclerView(c);
        rv.setLayoutManager(new LinearLayoutManager(c));
        rv.setAdapter(adapter);
        rv.setClipToPadding(false);
        rv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rv.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 16));
        holder.addView(rv, new FrameLayout.LayoutParams(-1, -1));
        empty = Ui.empty(c, R.drawable.ic_check_circle, "ما في مهام هون", "اضغط + وسجّل مهمتك الجاية");
        holder.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        header.bindScroll(rv);

        new ItemTouchHelper(new SwipeDelete(c, pos -> {
            if (pos < 0 || pos >= items.size()) return;
            final Task t = items.get(pos);
            items.remove(pos);
            adapter.notifyItemRemoved(pos);
            Task.delete(c, t.id);
            host.undo("انحذفت المهمة", () -> Task.save(c, t));
        })).attachToRecyclerView(rv);
    }

    @Override
    void refresh() {
        Context c = getContext();
        List<Task> all = Task.sorted(c);
        items.clear();
        int open = 0;
        for (Task t : all) {
            if (!t.done) open++;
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
            if (keep) items.add(t);
        }
        header.setSubtitle(open == 0 ? "كل مهامك منجزة" : Fmt.n(c, open + " مهمة متبقية"));
        empty.setVisibility(items.isEmpty() ? VISIBLE : GONE);
        rv.setVisibility(items.isEmpty() ? INVISIBLE : VISIBLE);
        adapter.notifyDataSetChanged();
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

        VH(View v, ImageView check, TextView title, TextView sub, ImageButton play) {
            super(v);
            this.check = check;
            this.title = title;
            this.sub = sub;
            this.play = play;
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
            row.setBackground(Ui.rect(Ui.color(c, R.color.surface), Ui.dpf(c, 12)));
            row.setPaddingRelative(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 8), Ui.dp(c, 12));
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(-1, -2);
            lp.setMargins(Ui.dp(c, 16), Ui.dp(c, 4), Ui.dp(c, 16), Ui.dp(c, 4));
            row.setLayoutParams(lp);

            ImageView check = new ImageView(c);
            check.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            int cp = Ui.dp(c, 5);
            check.setPadding(cp, cp, cp, cp);
            LinearLayout.LayoutParams ckp = new LinearLayout.LayoutParams(Ui.dp(c, 30), Ui.dp(c, 30));
            ckp.setMarginEnd(Ui.dp(c, 12));
            row.addView(check, ckp);

            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            TextView title = Ui.text(c, "", 17, R.color.text_primary);
            TextView sub = Ui.text(c, "", 13, R.color.text_secondary);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, -2);
            sp.topMargin = Ui.dp(c, 3);
            col.addView(title);
            col.addView(sub, sp);
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));

            ImageButton play = Ui.iconButton(c, R.drawable.ic_play_fill, R.string.cd_play, true, null);
            row.addView(play, new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));
            Ui.ripple(c, row);
            return new VH(row, check, title, sub, play);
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
            if (t.priority == 2 && !t.done) {
                if (b.length() > 0) b.append("  \u00B7  ");
                int from = b.length();
                b.append("مهمة مهمة!");
                b.setSpan(new ForegroundColorSpan(Ui.color(c, R.color.warn)), from, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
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
                Task.setDone(c, t.id, !t.done);
            });
            vh.play.setVisibility(t.done ? GONE : VISIBLE);
            vh.play.setOnClickListener(v -> startStudy(t));
            vh.itemView.setOnClickListener(v -> host.editTask(t.id));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }
    }
}
