package com.todo.app;

import android.content.Context;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the weekly study plan from the student's preferences: study days, time window, session length, daily goal,
 * preferred time of day, subject difficulty and exam proximity. Lectures and hand-made blocks are never touched.
 */
final class Planner {
    private Planner() {
    }

    static final int DEFAULT_DAYS = 95; // every day except Friday

    /** @return number of generated blocks, -1 when there are no subjects, 0 when nothing fits. */
    static int generate(Context c) {
        List<Subject> subs = Subject.all(c);
        if (subs.isEmpty()) return -1;
        int mask = Store.i(c, "p_days", DEFAULT_DAYS);
        int start = Store.i(c, "p_start", 16 * 60);
        int end = Store.i(c, "p_end", 22 * 60);
        int len = Store.i(c, "p_len", 50);
        int brk = Store.i(c, "p_brk", 10);
        int goal = Store.i(c, "p_goal", 180);
        int pref = Math.max(0, Math.min(3, Store.i(c, "p_pref", 2)));

        List<Block> out = new ArrayList<>();
        for (Block b : Block.all(c)) if (!b.gen) out.add(b);
        List<Block> fixed = new ArrayList<>(out);

        List<Integer> days = new ArrayList<>();
        for (int d : Fmt.ORDER) if ((mask & (1 << (d - 1))) != 0) days.add(d);
        if (days.isEmpty() || end - start < len) {
            Block.replaceAll(c, out);
            return 0;
        }

        int perDay = Math.max(1, goal / len);
        int total = perDay * days.size();
        double[] score = new double[subs.size()];
        double sum = 0;
        for (int i = 0; i < subs.size(); i++) {
            Subject s = subs.get(i);
            double urgency = 1.0;
            Exam e = Exam.nextFor(c, s.id);
            if (e != null) {
                int d = Fmt.daysFromToday(e.date);
                if (d <= 21) urgency += 2.0 * (21 - d) / 21.0;
            }
            score[i] = s.weight * urgency;
            sum += score[i];
        }
        int[] cnt = distribute(total, score, sum);

        Map<Integer, List<int[]>> free = new HashMap<>();
        for (int d : days) {
            List<int[]> l = new ArrayList<>();
            l.add(new int[]{start, end});
            for (Block b : fixed) if (b.day == d) subtract(l, b.start, b.end);
            free.put(d, l);
        }

        int made = 0;
        for (int d : days) {
            int last = -1;
            for (int k = 0; k < perDay; k++) {
                int idx = pickSubject(cnt, last);
                if (idx < 0) break;
                int st = pickSlot(free.get(d), len, pref);
                if (st < 0) break;
                out.add(make(d, st, len, subs.get(idx).id, Block.STUDY));
                subtract(free.get(d), st, st + len + brk);
                cnt[idx]--;
                last = idx;
                made++;
            }
        }
        for (int d : days) {
            while (true) {
                int idx = pickSubject(cnt, -1);
                if (idx < 0) break;
                int st = pickSlot(free.get(d), len, pref);
                if (st < 0) break;
                out.add(make(d, st, len, subs.get(idx).id, Block.STUDY));
                subtract(free.get(d), st, st + len + brk);
                cnt[idx]--;
                made++;
            }
        }

        for (Exam e : Exam.upcoming(c)) {
            int dd = Fmt.daysFromToday(e.date);
            if (dd > 10) continue;
            int dow = Fmt.dow(e.date - 12 * 3600000L);
            int target = -1;
            for (int back = 0; back < 7; back++) {
                int cand = ((dow - 1 - back) % 7 + 7) % 7 + 1;
                if (days.contains(cand)) {
                    target = cand;
                    break;
                }
            }
            if (target < 0) continue;
            int st = pickSlot(free.get(target), len, pref);
            if (st < 0) continue;
            out.add(make(target, st, len, e.subjectId, Block.REVIEW));
            subtract(free.get(target), st, st + len + brk);
            made++;
        }
        Block.replaceAll(c, out);
        return made;
    }

    static void clearGenerated(Context c) {
        List<Block> keep = new ArrayList<>();
        for (Block b : Block.all(c)) if (!b.gen) keep.add(b);
        Block.replaceAll(c, keep);
    }

    private static Block make(int day, int start, int len, int subjectId, int type) {
        Block b = new Block();
        b.day = day;
        b.start = start;
        b.end = start + len;
        b.subjectId = subjectId;
        b.type = type;
        b.gen = true;
        return b;
    }

    private static int[] distribute(int total, double[] score, double sum) {
        int n = score.length;
        int[] cnt = new int[n];
        double[] frac = new double[n];
        int used = 0;
        for (int i = 0; i < n; i++) {
            double exact = total * score[i] / sum;
            cnt[i] = (int) Math.floor(exact);
            frac[i] = exact - cnt[i];
            used += cnt[i];
        }
        while (used < total) {
            int best = 0;
            for (int i = 1; i < n; i++) if (frac[i] > frac[best]) best = i;
            cnt[best]++;
            frac[best] = -1;
            used++;
        }
        return cnt;
    }

    private static int pickSubject(int[] cnt, int last) {
        int best = -1;
        for (int i = 0; i < cnt.length; i++) {
            if (cnt[i] <= 0 || i == last) continue;
            if (best < 0 || cnt[i] > cnt[best]) best = i;
        }
        if (best < 0 && last >= 0 && last < cnt.length && cnt[last] > 0) best = last;
        return best;
    }

    private static int pickSlot(List<int[]> free, int len, int pref) {
        if (free == null) return -1;
        int t = new int[]{0, 12 * 60, 17 * 60, 20 * 60}[pref];
        for (int[] iv : free) {
            int s = Math.max(iv[0], t);
            if (s + len <= iv[1]) return s;
        }
        for (int[] iv : free) if (iv[1] - iv[0] >= len) return iv[0];
        return -1;
    }

    private static void subtract(List<int[]> list, int s, int e) {
        List<int[]> out = new ArrayList<>();
        for (int[] iv : list) {
            if (e <= iv[0] || s >= iv[1]) {
                out.add(iv);
                continue;
            }
            if (s > iv[0]) out.add(new int[]{iv[0], s});
            if (e < iv[1]) out.add(new int[]{e, iv[1]});
        }
        list.clear();
        list.addAll(out);
    }
}
