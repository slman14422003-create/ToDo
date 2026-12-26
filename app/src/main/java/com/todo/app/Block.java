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
    static final String[] TYPES = {"محاضرة", "دراسة", "مراجعة", "أخرى", "عملي", "مناقشة"};
    /** Lecture, lab and discussion are all fixed university classes. */
    static boolean isClass(int type) { return type == LECTURE || type >= 4; }

    int id;
    int day = Calendar.SATURDAY;   // Calendar day-of-week
    int start = 16 * 60, end = 17 * 60;  // minutes of day
    int subjectId;
    int type = STUDY;
    String note = "", room = "", teacher = "";

    private static List<Block> cache;
    private static long cacheVer = -1;

    private Block snap() {
        Block b = new Block();
        b.id = id;
        b.day = day;
        b.start = start;
        b.end = end;
        b.subjectId = subjectId;
        b.type = type;
        b.note = note;
        b.room = room;
        b.teacher = teacher;
        return b;
    }

    /** Parsed list, rebuilt only when the stored data changed. Never hand its objects to callers. */
    private static synchronized List<Block> snapshot(Context c) {
        long v = Store.version(Store.BLOCKS);
        if (cache == null || cacheVer != v) {
            cache = parse(c);
            cacheVer = v;
        }
        return cache;
    }

    static List<Block> all(Context c) {
        List<Block> s = snapshot(c);
        List<Block> out = new ArrayList<>(s.size());
        for (Block b : s) out.add(b.snap());
        return out;
    }

    private static List<Block> parse(Context c) {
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
            b.room = o.optString("room");
            b.teacher = o.optString("teacher");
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
        for (Block b : snapshot(c)) if (b.id == id) return b.snap();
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
        cancelAlarms(c, id);
    }

    private static void cancelAlarms(Context c, int id) {
        Sched.cancel(c, Sched.K_BLOCK, id);
        Sched.cancel(c, Sched.K_BSTART, id);
        Sched.cancel(c, Sched.K_BEND, id);
    }

    /** Replaces the whole list in one write. */
    static void replaceAll(Context c, List<Block> list) {
        for (Block b : all(c)) cancelAlarms(c, b.id);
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
                o.put("room", b.room);
                o.put("teacher", b.teacher);
                a.put(o);
            }
        } catch (JSONException ignored) {
        }
        Store.putArray(c, Store.BLOCKS, a);
        if (notify) Bus.changed(Bus.BLOCKS);
    }

    /** Next start of this weekly block strictly after {@code after}. */
    long nextStart(long after) {
        return nextAt(after, start);
    }

    /** Next time this weekly block reaches {@code minute} of its day, strictly after {@code after}. */
    long nextAt(long after, int minute) {
        Calendar cal = Calendar.getInstance();
        for (int off = 0; off < 8; off++) {
            cal.setTimeInMillis(after);
            cal.add(Calendar.DAY_OF_MONTH, off);
            if (cal.get(Calendar.DAY_OF_WEEK) != day) continue;
            cal.set(Calendar.HOUR_OF_DAY, minute / 60);
            cal.set(Calendar.MINUTE, minute % 60);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            if (cal.getTimeInMillis() > after) return cal.getTimeInMillis();
        }
        return 0;
    }

    /** Lead times offered for the reminder before a block (minutes). */
    static final int[] LEADS = {1, 2, 3, 5, 10, 15, 30, 60};

    static void schedule(Context c, Block b) {
        cancelAlarms(c, b.id);
        long now = System.currentTimeMillis();
        if (Store.b(c, "p_notify", true) && b.type != OTHER) {
            long lead = Math.max(0, Store.i(c, "p_lead", 10)) * 60000L;
            long at = b.nextStart(now + lead);
            if (at > 0) Sched.exact(c, at - lead, Sched.K_BLOCK, b.id);
        }
        if (Store.b(c, Dnd.K_BLOCK, false) && (b.type == STUDY || b.type == REVIEW)) {
            long st = b.nextAt(now, b.start);
            long en = b.nextAt(now, b.end);
            if (st > 0) Sched.exact(c, st, Sched.K_BSTART, b.id);
            if (en > 0) Sched.exact(c, en, Sched.K_BEND, b.id);
        }
    }

    static void scheduleAll(Context c) {
        for (Block b : all(c)) schedule(c, b);
    }

    String title(Context c) {
        String s = Subject.name(c, subjectId);
        if (s.isEmpty()) s = note.isEmpty() ? TYPES[type] : note;
        if (!room.isEmpty()) s += " · " + room;
        return s;
    }

    String range(Context c) {
        return Fmt.minOfDay(c, start) + " - " + Fmt.minOfDay(c, end);
    }

    /** Minutes from now until this block next starts (0..10079). */
    static int minutesUntil(Block b) {
        Calendar now = Calendar.getInstance();
        int dow = now.get(Calendar.DAY_OF_WEEK);
        int min = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int delta = ((b.day - dow + 7) % 7) * 1440 + b.start - min;
        if (delta < 0) delta += 7 * 1440;
        return delta;
    }

    /** The study / review block that starts next (lectures included when {@code includeLectures}). */
    static Block next(Context c, boolean includeLectures) {
        Block best = null;
        int bestD = Integer.MAX_VALUE;
        for (Block b : all(c)) {
            if (!includeLectures && Block.isClass(b.type)) continue;
            int d = minutesUntil(b);
            if (d < bestD) {
                bestD = d;
                best = b;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ overlap and free-slot helpers

    /** True when both blocks are on the same day and share some minutes. */
    static boolean overlaps(Block a, Block b) {
        return a.day == b.day && a.start < b.end && b.start < a.end;
    }

    /** Existing blocks that overlap {@code b} on any day of {@code daysMask} (bit = Calendar.DAY_OF_WEEK - 1). */
    static List<Block> clashes(Context c, Block b, int daysMask) {
        List<Block> out = new ArrayList<>();
        for (Block o : all(c)) {
            if (o.id == b.id && b.id != 0) continue;
            if ((daysMask & (1 << (o.day - 1))) == 0) continue;
            if (o.start < b.end && b.start < o.end) out.add(o);
        }
        return out;
    }

    private static boolean free(List<Block> all, int skipId, int day, int s, int e, int margin) {
        for (Block o : all) {
            if (o.day != day || (skipId != 0 && o.id == skipId)) continue;
            if (o.start - margin < e && s < o.end + margin) return false;
        }
        return true;
    }

    private static int scan(List<Block> all, int skipId, int day, int len, int from, int margin, int step) {
        int last = 24 * 60 - len;
        for (int s = from; s >= 0 && s <= last; s += step) {
            if (free(all, skipId, day, s, s + len, margin)) return s;
        }
        return -1;
    }

    /** First start minute at or after {@code from} (5-minute steps) where {@code len} minutes fit on {@code day} with {@code margin} minutes around other blocks; -1 when the day has no room. */
    static int findFree(Context c, List<Block> all, int skipId, int day, int len, int from, int margin) {
        int f = Math.max(0, Math.min(24 * 60 - len, ((from + 4) / 5) * 5));
        return scan(all, skipId, day, len, f, margin, 5);
    }

    /** The free slot closest to {@code from}, looking both later and earlier in the day; -1 when none. */
    static int findNearest(Context c, List<Block> all, int skipId, int day, int len, int from, int margin) {
        int f = Math.max(0, Math.min(24 * 60 - len, (from / 5) * 5));
        int fwd = scan(all, skipId, day, len, f, margin, 5);
        int back = scan(all, skipId, day, len, f, margin, -5);
        if (fwd < 0) return back;
        if (back < 0) return fwd;
        return (f - back) <= (fwd - f) ? back : fwd;
    }

    /** Fill colour of the block: its subject colour when "p_color_subject" is on, otherwise by type. */
    int color(Context c) {
        if (Store.b(c, "p_color_subject", true)) {
            return subjectId > 0 ? Subject.color(c, subjectId) : Ui.color(c, R.color.text_hint);
        }
        switch (type) {
            case LECTURE:
                return Ui.color(c, R.color.info);
            case STUDY:
                return Ui.color(c, R.color.accent);
            case REVIEW:
                return Ui.color(c, R.color.violet);
            default:
                return Ui.color(c, R.color.text_hint);
        }
    }

    /** Copy with a new id slot (id 0) and the same content. */
    Block copy() {
        Block x = new Block();
        x.day = day;
        x.start = start;
        x.end = end;
        x.subjectId = subjectId;
        x.type = type;
        x.note = note;
        x.room = room;
        x.teacher = teacher;
        return x;
    }

    /** The whole weekly plan as plain text, one day per paragraph (used by "copy week" and the shared plan file). */
    static String weekText(Context c) {
        List<Block> all = all(c);
        Collections.sort(all, new Comparator<Block>() {
            @Override
            public int compare(Block a, Block b) {
                return a.start - b.start;
            }
        });
        StringBuilder sb = new StringBuilder("البرنامج الأسبوعي\n");
        for (int d : Fmt.orderAll(c)) {
            boolean head = false;
            for (Block b : all) {
                if (b.day != d) continue;
                if (!head) {
                    sb.append("\n").append(Fmt.DAYS[d]).append("\n");
                    head = true;
                }
                sb.append("  ").append(b.range(c)).append("  ").append(TYPES[b.type]).append(" · ").append(b.title(c));
                if (!b.note.isEmpty() && !Subject.name(c, b.subjectId).isEmpty()) sb.append(" (").append(b.note).append(")");
                sb.append("\n");
            }
        }
        List<Exam> exams = Exam.upcoming(c);
        if (!exams.isEmpty()) {
            sb.append("\nالامتحانات\n");
            for (Exam e : exams) sb.append("  ").append(Subject.name(c, e.subjectId)).append(" · ").append(Fmt.date(c, e.date)).append("\n");
        }
        return Fmt.n(c, sb.toString());
    }
}
