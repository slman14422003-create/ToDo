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
            out.add(t);
        }
        return out;
    }

    /** Open tasks first (soonest due date, then priority), finished ones last (newest first). */
    static List<Task> sorted(Context c) {
        List<Task> list = all(c);
        Collections.sort(list, new Comparator<Task>() {
            @Override
            public int compare(Task a, Task b) {
                if (a.done != b.done) return a.done ? 1 : -1;
                if (a.done) return Long.compare(b.doneAt, a.doneAt);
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
        t.done = done;
        t.doneAt = done ? System.currentTimeMillis() : 0;
        save(c, t);
        if (done) Notif.cancelTask(c, id);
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
