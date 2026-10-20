package com.todo.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** An exam date for a subject; the planner studies harder as it gets closer. */
final class Exam {
    int id;
    int subjectId;
    long date;   // start of the exam day

    static List<Exam> all(Context c) {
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
        for (Exam e : all(c)) if (Fmt.daysFromToday(e.date) >= 0) out.add(e);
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
        Bus.changed();
    }
}
