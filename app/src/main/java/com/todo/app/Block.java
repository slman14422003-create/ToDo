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

/** One weekly block of the university study plan: a lecture, a study session, a review or something else. */
final class Block {
    static final int LECTURE = 0, STUDY = 1, REVIEW = 2, OTHER = 3;
    static final String[] TYPES = {"محاضرة", "دراسة", "مراجعة", "أخرى"};

    int id;
    int day = Calendar.SATURDAY;   // Calendar day-of-week
    int start = 16 * 60, end = 17 * 60;  // minutes of day
    int subjectId;
    int type = STUDY;
    String note = "";
    boolean gen;                    // produced by the planner (replaced when the plan is rebuilt)

    static List<Block> all(Context c) {
        List<Block> out = new ArrayList<>();
        JSONArray a = Store.array(c, Store.BLOCKS);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Block b = new Block();
            b.id = o.optInt("id");
            b.day = o.optInt("d", Calendar.SATURDAY);
            b.start = o.optInt("s");
            b.end = o.optInt("e");
            b.subjectId = o.optInt("sb");
            b.type = o.optInt("t", STUDY);
            b.note = o.optString("n");
            b.gen = o.optBoolean("g");
            out.add(b);
        }
        return out;
    }

    static List<Block> sorted(Context c) {
        List<Block> list = all(c);
        Collections.sort(list, new Comparator<Block>() {
            @Override
            public int compare(Block a, Block b) {
                int da = order(a.day), db = order(b.day);
                if (da != db) return da - db;
                return a.start - b.start;
            }
        });
        return list;
    }

    static int order(int dow) {
        for (int i = 0; i < Fmt.ORDER.length; i++) if (Fmt.ORDER[i] == dow) return i;
        return 0;
    }

    static Block get(Context c, int id) {
        for (Block b : all(c)) if (b.id == id) return b;
        return null;
    }

    static void save(Context c, Block b) {
        if (b.id == 0) b.id = Store.nextId(c);
        List<Block> list = all(c);
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == b.id) {
                list.set(i, b);
                found = true;
            }
        }
        if (!found) list.add(b);
        write(c, list, true);
        schedule(c, b);
    }

    static void delete(Context c, int id) {
        List<Block> list = all(c);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id == id) list.remove(i);
        write(c, list, true);
        Sched.cancel(c, Sched.K_BLOCK, id);
    }

    /** Replaces the whole list in one write (used by the planner). */
    static void replaceAll(Context c, List<Block> list) {
        for (Block b : all(c)) Sched.cancel(c, Sched.K_BLOCK, b.id);
        for (Block b : list) if (b.id == 0) b.id = Store.nextId(c);
        write(c, list, true);
        scheduleAll(c);
    }

    private static void write(Context c, List<Block> list, boolean notify) {
        JSONArray a = new JSONArray();
        try {
            for (Block b : list) {
                JSONObject o = new JSONObject();
                o.put("id", b.id);
                o.put("d", b.day);
                o.put("s", b.start);
                o.put("e", b.end);
                o.put("sb", b.subjectId);
                o.put("t", b.type);
                o.put("n", b.note);
                o.put("g", b.gen);
                a.put(o);
            }
        } catch (JSONException ignored) {
        }
        Store.putArray(c, Store.BLOCKS, a);
        if (notify) Bus.changed();
    }

    /** Next start of this weekly block strictly after {@code after}. */
    long nextStart(long after) {
        Calendar cal = Calendar.getInstance();
        for (int off = 0; off < 8; off++) {
            cal.setTimeInMillis(after);
            cal.add(Calendar.DAY_OF_MONTH, off);
            if (cal.get(Calendar.DAY_OF_WEEK) != day) continue;
            cal.set(Calendar.HOUR_OF_DAY, start / 60);
            cal.set(Calendar.MINUTE, start % 60);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            if (cal.getTimeInMillis() > after) return cal.getTimeInMillis();
        }
        return 0;
    }

    static void schedule(Context c, Block b) {
        Sched.cancel(c, Sched.K_BLOCK, b.id);
        if (!Store.b(c, "p_notify", true) || b.type == OTHER) return;
        long lead = Store.i(c, "p_lead", 10) * 60000L;
        long at = b.nextStart(System.currentTimeMillis() + lead);
        if (at > 0) Sched.exact(c, at - lead, Sched.K_BLOCK, b.id);
    }

    static void scheduleAll(Context c) {
        for (Block b : all(c)) schedule(c, b);
    }

    String title(Context c) {
        String s = Subject.name(c, subjectId);
        if (s.isEmpty()) s = note.isEmpty() ? TYPES[type] : note;
        return s;
    }

    String range(Context c) {
        return Fmt.minOfDay(c, start) + " - " + Fmt.minOfDay(c, end);
    }
}
