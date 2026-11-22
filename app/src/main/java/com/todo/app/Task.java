package com.todo.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** A to-do item: title, notes, subject, due date (optionally with time), priority, estimate and reminder. */
final class Task {
    int id;
    String title = "";
    String notes = "";
    int subjectId;
    long due;            // 0 = no due date, otherwise start of day (or exact time when hasTime)
    boolean hasTime;
    int priority = 1;    // 0 low, 1 normal, 2 high
    boolean done;
    long doneAt;
    int estimate;        // planned focus sessions
    int spent;           // finished focus sessions
    int remindMin = -1;  // -1 none, otherwise minutes before the due time
    final List<Sub> subs = new ArrayList<>();
    int repeat;          // REPEAT_NONE, REPEAT_DAILY, REPEAT_WEEKLY or REPEAT_DAYS
    int repeatMask;      // REPEAT_DAYS: bit (Calendar.DAY_OF_WEEK - 1) per weekday
    long order;          // manual position, used when manual ordering is on

    static final int REPEAT_NONE = 0, REPEAT_DAILY = 1, REPEAT_WEEKLY = 2, REPEAT_DAYS = 3;
    static final String[] REPEAT = {"بدون تكرار", "كل يوم", "كل أسبوع", "أيام محددة"};

    /** A checklist item inside a task. */
    static final class Sub {
        String t = "";
        boolean x;

        Sub() {
        }

        Sub(String t, boolean x) {
            this.t = t;
            this.x = x;
        }
    }

    static final String[] PRIORITY = {"منخفضة", "عادية", "عالية"};
    static final int[] REMIND_MIN = {-1, 0, 15, 60, 1440};
    static final String[] REMIND = {"بدون تذكير", "عند الموعد", "قبل ١٥ دقيقة", "قبل ساعة", "قبل يوم"};

    static List<Task> all(Context c) {
        List<Task> out = new ArrayList<>();
        JSONArray a = Store.array(c, Store.TASKS);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Task t = new Task();
            t.id = o.optInt("id");
            t.title = o.optString("t");
            t.notes = o.optString("n");
            t.subjectId = o.optInt("s");
            t.due = o.optLong("d");
            t.hasTime = o.optBoolean("ht");
            t.priority = o.optInt("p", 1);
            t.done = o.optBoolean("x");
            t.doneAt = o.optLong("xa");
            t.estimate = o.optInt("e");
            t.spent = o.optInt("sp");
            t.remindMin = o.optInt("r", -1);
            t.repeat = o.optInt("rp", 0);
            t.repeatMask = o.optInt("rm", 0);
            t.order = o.optLong("o", 0);
            JSONArray sb = o.optJSONArray("sb");
            if (sb != null) {
                for (int k = 0; k < sb.length(); k++) {
                    JSONObject so = sb.optJSONObject(k);
                    if (so != null) t.subs.add(new Sub(so.optString("t"), so.optBoolean("x")));
                }
            }
            out.add(t);
        }
        return out;
    }

    /** Open tasks first (soonest due date, then priority), finished ones last (newest first). */
    static List<Task> sorted(Context c) {
        List<Task> list = all(c);
        final boolean manual = Store.b(c, "t_manual", false);
        Collections.sort(list, new Comparator<Task>() {
            @Override
            public int compare(Task a, Task b) {
                if (a.done != b.done) return a.done ? 1 : -1;
                if (a.done) return Long.compare(b.doneAt, a.doneAt);
                if (manual && a.order != b.order) return Long.compare(a.order, b.order);
                long da = a.due == 0 ? Long.MAX_VALUE : a.due;
                long db = b.due == 0 ? Long.MAX_VALUE : b.due;
                if (da != db) return Long.compare(da, db);
                if (a.priority != b.priority) return b.priority - a.priority;
                return a.id - b.id;
            }
        });
        return list;
    }

    static Task get(Context c, int id) {
        for (Task t : all(c)) if (t.id == id) return t;
        return null;
    }

    static void save(Context c, Task t) {
        if (t.id == 0) t.id = Store.nextId(c);
        List<Task> list = all(c);
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == t.id) {
                list.set(i, t);
                found = true;
            }
        }
        if (!found) list.add(t);
        write(c, list);
        schedule(c, t);
    }

    static void delete(Context c, int id) {
        List<Task> list = all(c);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id == id) list.remove(i);
        write(c, list);
        Sched.cancel(c, Sched.K_TASK, id);
        Notif.cancelTask(c, id);
    }

    static void setDone(Context c, int id, boolean done) {
        Task t = get(c, id);
        if (t == null) return;
        Task next = null;
        if (done && !t.done && t.repeat != REPEAT_NONE) {
            next = t.nextOccurrence();
            t.repeat = REPEAT_NONE;
            t.repeatMask = 0;
        }
        t.done = done;
        t.doneAt = done ? System.currentTimeMillis() : 0;
        if (done) for (Sub sub : t.subs) sub.x = true;
        save(c, t);
        if (done) Notif.cancelTask(c, id);
        if (next != null) save(c, next);
    }

    /** The copy that replaces a finished repeating task: same content, next due day, checklist cleared. */
    Task nextOccurrence() {
        Task n = new Task();
        n.title = title;
        n.notes = notes;
        n.subjectId = subjectId;
        n.priority = priority;
        n.estimate = estimate;
        n.remindMin = remindMin;
        n.repeat = repeat;
        n.repeatMask = repeatMask;
        n.order = order;
        for (Sub sub : subs) n.subs.add(new Sub(sub.t, false));
        n.hasTime = hasTime;
        n.due = nextDue();
        return n;
    }

    /** Next due moment of a repeating task, counted from its due day (or today when it has none). */
    long nextDue() {
        Calendar base = Calendar.getInstance();
        if (due > 0) base.setTimeInMillis(due);
        Calendar today = Calendar.getInstance();
        int step = 1;
        if (repeat == REPEAT_WEEKLY) step = 7;
        Calendar x = (Calendar) base.clone();
        if (repeat == REPEAT_DAYS && repeatMask != 0) {
            for (int i = 1; i <= 7; i++) {
                x.add(Calendar.DAY_OF_MONTH, 1);
                if ((repeatMask & (1 << (x.get(Calendar.DAY_OF_WEEK) - 1))) != 0) break;
            }
        } else {
            x.add(Calendar.DAY_OF_MONTH, step);
        }
        // never schedule the next one in the past (a task finished days late)
        while (x.before(today) && Fmt.daysFromToday(x.getTimeInMillis()) < 0) {
            if (repeat == REPEAT_DAYS && repeatMask != 0) {
                for (int i = 1; i <= 7; i++) {
                    x.add(Calendar.DAY_OF_MONTH, 1);
                    if ((repeatMask & (1 << (x.get(Calendar.DAY_OF_WEEK) - 1))) != 0) break;
                }
            } else {
                x.add(Calendar.DAY_OF_MONTH, step);
            }
        }
        if (!hasTime) {
            x.set(Calendar.HOUR_OF_DAY, 0);
            x.set(Calendar.MINUTE, 0);
        }
        x.set(Calendar.SECOND, 0);
        x.set(Calendar.MILLISECOND, 0);
        return x.getTimeInMillis();
    }

    /** Moves the due day: days = 1 tomorrow, 7 next week. The time of day is kept. */
    static void snooze(Context c, int id, int days) {
        Task t = get(c, id);
        if (t == null) return;
        Calendar x = Calendar.getInstance();
        if (t.due > 0 && t.hasTime) {
            Calendar old = Calendar.getInstance();
            old.setTimeInMillis(t.due);
            x.set(Calendar.HOUR_OF_DAY, old.get(Calendar.HOUR_OF_DAY));
            x.set(Calendar.MINUTE, old.get(Calendar.MINUTE));
        } else {
            x.set(Calendar.HOUR_OF_DAY, 0);
            x.set(Calendar.MINUTE, 0);
        }
        x.set(Calendar.SECOND, 0);
        x.set(Calendar.MILLISECOND, 0);
        x.add(Calendar.DAY_OF_MONTH, days);
        t.due = x.getTimeInMillis();
        if (t.remindMin < 0) t.remindMin = 0;
        save(c, t);
    }

    /** Writes the manual order of the given list (first = top) and switches manual ordering on. */
    static void saveOrder(Context c, List<Task> ordered) {
        List<Task> list = all(c);
        for (int i = 0; i < ordered.size(); i++) {
            for (Task t : list) if (t.id == ordered.get(i).id) t.order = i + 1;
        }
        Store.putB(c, "t_manual", true);
        write(c, list);
    }

    int subsDone() {
        int n = 0;
        for (Sub sub : subs) if (sub.x) n++;
        return n;
    }

    static void setSub(Context c, int id, int index, boolean x) {
        Task t = get(c, id);
        if (t == null || index < 0 || index >= t.subs.size()) return;
        t.subs.get(index).x = x;
        save(c, t);
    }

    String repeatLabel() {
        if (repeat == REPEAT_NONE) return "";
        if (repeat != REPEAT_DAYS) return REPEAT[repeat];
        StringBuilder b = new StringBuilder();
        for (int d : Fmt.ORDER) {
            if ((repeatMask & (1 << (d - 1))) != 0) {
                if (b.length() > 0) b.append("، ");
                b.append(Fmt.DAYS_SHORT[d]);
            }
        }
        return b.toString();
    }

    static void addSpent(Context c, int id) {
        Task t = get(c, id);
        if (t == null) return;
        t.spent++;
        save(c, t);
    }

    private static void write(Context c, List<Task> list) {
        JSONArray a = new JSONArray();
        try {
            for (Task t : list) {
                JSONObject o = new JSONObject();
                o.put("id", t.id);
                o.put("t", t.title);
                o.put("n", t.notes);
                o.put("s", t.subjectId);
                o.put("d", t.due);
                o.put("ht", t.hasTime);
                o.put("p", t.priority);
                o.put("x", t.done);
                o.put("xa", t.doneAt);
                o.put("e", t.estimate);
                o.put("sp", t.spent);
                o.put("r", t.remindMin);
                if (t.repeat != 0) o.put("rp", t.repeat);
                if (t.repeatMask != 0) o.put("rm", t.repeatMask);
                if (t.order != 0) o.put("o", t.order);
                if (!t.subs.isEmpty()) {
                    JSONArray sb = new JSONArray();
                    for (Sub sub : t.subs) sb.put(new JSONObject().put("t", sub.t).put("x", sub.x));
                    o.put("sb", sb);
                }
                a.put(o);
            }
        } catch (JSONException ignored) {
        }
        Store.putArray(c, Store.TASKS, a);
        Bus.changed();
    }

    /** When the reminder should fire, or 0 if there is none. */
    long remindAt() {
        if (done || due <= 0 || remindMin < 0) return 0;
        long base = due;
        if (!hasTime) {
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(due);
            cal.set(Calendar.HOUR_OF_DAY, 9);
            cal.set(Calendar.MINUTE, 0);
            base = cal.getTimeInMillis();
        }
        return base - remindMin * 60000L;
    }

    static void schedule(Context c, Task t) {
        Sched.cancel(c, Sched.K_TASK, t.id);
        long at = t.remindAt();
        if (at > System.currentTimeMillis()) Sched.exact(c, at, Sched.K_TASK, t.id);
    }

    static void scheduleAll(Context c) {
        for (Task t : all(c)) schedule(c, t);
    }

    /** Reminders that came due while the phone was off or the clock was moved (at most 6 hours old), shown once. */
    static void catchUp(Context c) {
        long now = System.currentTimeMillis();
        for (Task t : all(c)) {
            long at = t.remindAt();
            if (at <= 0 || at > now || now - at > 6 * 3600000L) continue;
            if (Store.l(c, "tn_" + t.id, 0) == at) continue;
            Store.putL(c, "tn_" + t.id, at);
            Notif.task(c, t);
        }
    }

    boolean overdue() {
        if (done || due <= 0) return false;
        if (hasTime) return due < System.currentTimeMillis();
        return Fmt.daysFromToday(due) < 0;
    }

    boolean isToday() {
        return due > 0 && Fmt.daysFromToday(due) == 0;
    }

    String dueLabel(Context c) {
        if (due <= 0) return "";
        String day = Fmt.dayWord(c, Fmt.daysFromToday(due));
        if (hasTime) {
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(due);
            day += " · " + Fmt.minOfDay(c, cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE));
        }
        return day;
    }
}
