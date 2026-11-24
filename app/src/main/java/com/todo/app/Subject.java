package com.todo.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** A study subject (course) with a colour and a difficulty weight (1 easy, 2 medium, 3 hard). */
final class Subject {
    static final int[] PALETTE = {0xFF007AFF, 0xFF34C759, 0xFFFF9500, 0xFFAF52DE, 0xFFFF3B30,
            0xFF5AC8FA, 0xFFFF2D55, 0xFF5856D6, 0xFF30B0C7, 0xFFA2845E};

    int id;
    String name = "";
    int color = PALETTE[0];
    int weight = 2;

    private static List<Subject> cache;
    private static long cacheVer = -1;

    private Subject copy() {
        Subject s = new Subject();
        s.id = id;
        s.name = name;
        s.color = color;
        s.weight = weight;
        return s;
    }

    private static synchronized List<Subject> snapshot(Context c) {
        long v = Store.version(Store.SUBJECTS);
        if (cache == null || cacheVer != v) {
            cache = parse(c);
            cacheVer = v;
        }
        return cache;
    }

    static List<Subject> all(Context c) {
        List<Subject> sn = snapshot(c);
        List<Subject> out = new ArrayList<>(sn.size());
        for (Subject s : sn) out.add(s.copy());
        return out;
    }

    private static List<Subject> parse(Context c) {
        List<Subject> out = new ArrayList<>();
        JSONArray a = Store.array(c, Store.SUBJECTS);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Subject s = new Subject();
            s.id = o.optInt("id");
            s.name = o.optString("n");
            s.color = o.optInt("c", PALETTE[0]);
            s.weight = o.optInt("w", 2);
            out.add(s);
        }
        return out;
    }

    static Subject get(Context c, int id) {
        Subject s = find(c, id);
        return s == null ? null : s.copy();
    }

    /** Read-only lookup without a copy (used by hot paths such as drawing). */
    private static Subject find(Context c, int id) {
        if (id <= 0) return null;
        for (Subject s : snapshot(c)) if (s.id == id) return s;
        return null;
    }

    static String name(Context c, int id) {
        Subject s = find(c, id);
        return s == null ? "" : s.name;
    }

    static int color(Context c, int id) {
        Subject s = find(c, id);
        return s == null ? Ui.color(c, R.color.text_hint) : s.color;
    }

    static void save(Context c, Subject s) {
        if (s.id == 0) s.id = Store.nextId(c);
        List<Subject> list = all(c);
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == s.id) {
                list.set(i, s);
                found = true;
            }
        }
        if (!found) list.add(s);
        write(c, list);
    }

    static void delete(Context c, int id) {
        List<Subject> list = all(c);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id == id) list.remove(i);
        write(c, list);
    }

    /** Removes the subject together with its sessions in the plan and its exams; tasks stay but lose the subject. */
    static void deleteCascade(Context c, int id) {
        for (Block b : Block.all(c)) if (b.subjectId == id) Block.delete(c, b.id);
        for (Exam e : Exam.all(c)) if (e.subjectId == id) Exam.delete(c, e.id);
        for (Task t : Task.all(c)) {
            if (t.subjectId == id) {
                t.subjectId = 0;
                Task.save(c, t);
            }
        }
        if (Pomo.subject(c) == id) Store.putI(c, "t_subject", 0);
        delete(c, id);
    }

    /** How many plan sessions (lectures and study) belong to the subject. */
    static int blockCount(Context c, int id) {
        int n = 0;
        for (Block b : Block.all(c)) if (b.subjectId == id) n++;
        return n;
    }

    private static void write(Context c, List<Subject> list) {
        JSONArray a = new JSONArray();
        try {
            for (Subject s : list) {
                JSONObject o = new JSONObject();
                o.put("id", s.id);
                o.put("n", s.name);
                o.put("c", s.color);
                o.put("w", s.weight);
                a.put(o);
            }
        } catch (JSONException ignored) {
        }
        Store.putArray(c, Store.SUBJECTS, a);
        Bus.changed(Bus.SUBJECTS);
    }
}
