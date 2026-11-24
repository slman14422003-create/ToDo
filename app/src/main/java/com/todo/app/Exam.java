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

/** An exam date for a subject; the planner studies harder as it gets closer. */
final class Exam {
    int id;
    int subjectId;
    long date;   // start of the exam day

    private static List<Exam> cache;
    private static long cacheVer = -1;

    private Exam copy() {
        Exam e = new Exam();
        e.id = id;
        e.subjectId = subjectId;
        e.date = date;
        return e;
    }

    private static synchronized List<Exam> snapshot(Context c) {
        long v = Store.version(Store.EXAMS);
        if (cache == null || cacheVer != v) {
            cache = parse(c);
            cacheVer = v;
        }
        return cache;
    }

    static List<Exam> all(Context c) {
        List<Exam> sn = snapshot(c);
        List<Exam> out = new ArrayList<>(sn.size());
        for (Exam e : sn) out.add(e.copy());
        return out;
    }

    private static List<Exam> parse(Context c) {
        List<Exam> out = new ArrayList<>();
        JSONArray a = Store.array(c, Store.EXAMS);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Exam e = new Exam();
            e.id = o.optInt("id");
            e.subjectId = o.optInt("s");
            e.date = o.optLong("d");
            out.add(e);
        }
        Collections.sort(out, new Comparator<Exam>() {
            @Override
            public int compare(Exam a, Exam b) {
                return Long.compare(a.date, b.date);
            }
        });
        return out;
    }

    /** Exams that are today or later. */
    static List<Exam> upcoming(Context c) {
        List<Exam> out = new ArrayList<>();
        for (Exam e : snapshot(c)) if (Fmt.daysFromToday(e.date) >= 0) out.add(e.copy());
        return out;
    }

    /** The nearest upcoming exam of the subject, or null. */
    static Exam nextFor(Context c, int subjectId) {
        for (Exam e : upcoming(c)) if (e.subjectId == subjectId) return e;
        return null;
    }

    static void save(Context c, Exam e) {
        if (e.id == 0) e.id = Store.nextId(c);
        List<Exam> list = all(c);
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == e.id) {
                list.set(i, e);
                found = true;
            }
        }
        if (!found) list.add(e);
        write(c, list);
    }

    static void delete(Context c, int id) {
        List<Exam> list = all(c);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id == id) list.remove(i);
        write(c, list);
    }

    private static void write(Context c, List<Exam> list) {
        JSONArray a = new JSONArray();
        try {
            for (Exam e : list) {
                JSONObject o = new JSONObject();
                o.put("id", e.id);
                o.put("s", e.subjectId);
                o.put("d", e.date);
                a.put(o);
            }
        } catch (JSONException ignored) {
        }
        Store.putArray(c, Store.EXAMS, a);
        Bus.changed(Bus.EXAMS);
    }

    /** "3 أيام و5 ساعات" style countdown to the start of the exam day; "اليوم" on the day itself. */
    static String countdown(Context c, Exam e) {
        int d = Fmt.daysFromToday(e.date);
        if (d <= 0) return Fmt.dayWord(c, d);
        long hours = Math.max(0L, (e.date - System.currentTimeMillis()) / 3600000L);
        int days = (int) (hours / 24L);
        int rest = (int) (hours % 24L);
        StringBuilder sb = new StringBuilder();
        if (days > 0) sb.append(unit(days, "يوم", "يومين", "أيام", "يوم"));
        if (rest > 0) {
            if (sb.length() > 0) sb.append(" و");
            sb.append(unit(rest, "ساعة", "ساعتين", "ساعات", "ساعة"));
        }
        if (sb.length() == 0) sb.append("أقل من ساعة");
        return Fmt.n(c, sb.toString());
    }

    private static String unit(int n, String one, String two, String few, String many) {
        if (n == 1) return one;
        if (n == 2) return two;
        return n + " " + (n <= 10 ? few : many);
    }

    /**
     * Proposed REVIEW blocks for the exam, not saved. They are spread evenly over the next week of the days left
     * (3 a week when the exam is 14 or more days away, 4 when 7 or more, otherwise one per remaining day), each on the
     * best free slot of its weekday, and weekdays that already hold a review of the subject are skipped.
     */
    static List<Block> suggestReview(Context c, Exam e) {
        List<Block> out = new ArrayList<>();
        int left = Fmt.daysFromToday(e.date);
        if (left <= 0) return out;
        int span = Math.min(7, left);
        int n = left >= 14 ? 3 : left >= 7 ? 4 : span;
        int len = Math.max(15, Store.i(c, "p_len", 60));
        int gap = Math.max(0, Store.i(c, "p_break", 0));
        List<Block> all = Block.all(c);
        List<int[]> best = StudyLog.bestSlots(c);
        Calendar now = Calendar.getInstance();
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int lastOffset = -1;
        for (int i = 0; i < n; i++) {
            int off = (i * span) / n;
            if (off == lastOffset) continue;
            lastOffset = off;
            Calendar day = Calendar.getInstance();
            day.add(Calendar.DAY_OF_MONTH, off);
            int dow = day.get(Calendar.DAY_OF_WEEK);
            boolean has = false;
            for (Block o : all) if (o.day == dow && o.type == Block.REVIEW && o.subjectId == e.subjectId) has = true;
            if (has) continue;
            int hour = -1;
            for (int[] slot : best) if (slot[0] == dow) {
                hour = slot[1];
                break;
            }
            if (hour < 0 && !best.isEmpty()) hour = best.get(0)[1];
            if (hour < 0) hour = 17;
            int from = hour * 60;
            if (off == 0) from = Math.max(from, ((nowMin + 30 + 4) / 5) * 5);
            int at = Block.findFree(c, all, 0, dow, len, from, gap);
            if (at < 0 && off != 0) at = Block.findNearest(c, all, 0, dow, len, from, gap);
            if (at < 0) continue;
            Block b = new Block();
            b.day = dow;
            b.start = at;
            b.end = at + len;
            b.subjectId = e.subjectId;
            b.type = Block.REVIEW;
            out.add(b);
            all.add(b);
        }
        return out;
    }
}
