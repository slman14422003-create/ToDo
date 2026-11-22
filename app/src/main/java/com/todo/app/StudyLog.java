package com.todo.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.Map;

/** Finished focus sessions: the source of every number on the statistics screen. */
final class StudyLog {
    private StudyLog() {
    }

    private static final int MAX = 1500;

    static void add(Context c, int subjectId, int minutes, boolean strict, int distractions) {
        if (minutes <= 0) return;
        JSONArray a = Store.array(c, Store.LOG);
        try {
            JSONObject o = new JSONObject();
            o.put("d", Fmt.dayKey(System.currentTimeMillis()));
            o.put("s", subjectId);
            o.put("m", minutes);
            o.put("k", strict ? 1 : 0);
            o.put("x", distractions);
            Calendar now = Calendar.getInstance();
            o.put("h", now.get(Calendar.HOUR_OF_DAY));
            o.put("w", now.get(Calendar.DAY_OF_WEEK));
            a.put(o);
        } catch (JSONException ignored) {
        }
        if (a.length() > MAX) {
            JSONArray trimmed = new JSONArray();
            for (int i = a.length() - MAX; i < a.length(); i++) trimmed.put(a.opt(i));
            a = trimmed;
        }
        Store.putArray(c, Store.LOG, a);
    }

    static int dayKeyDaysAgo(int daysAgo) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, -daysAgo);
        return Fmt.dayKey(cal.getTimeInMillis());
    }

    /** Minutes per day for the last {@code days} days, oldest first. */
    static int[] lastDays(Context c, int days) {
        int[] out = new int[days];
        JSONArray a = Store.array(c, Store.LOG);
        int[] keys = new int[days];
        for (int i = 0; i < days; i++) keys[i] = dayKeyDaysAgo(days - 1 - i);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            int d = o.optInt("d");
            for (int k = 0; k < days; k++) if (keys[k] == d) out[k] += o.optInt("m");
        }
        return out;
    }

    static int todayMinutes(Context c) {
        return lastDays(c, 1)[0];
    }

    static int todaySessions(Context c) {
        JSONArray a = Store.array(c, Store.LOG);
        int key = Fmt.dayKey(System.currentTimeMillis());
        int n = 0;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optInt("d") == key) n++;
        }
        return n;
    }

    /** Consecutive days with some study, counting back from today (or from yesterday while today is still empty). */
    static int streak(Context c) {
        int[] d = lastDays(c, 60);
        int i = d.length - 1;
        if (d[i] == 0) i--;
        int n = 0;
        while (i >= 0 && d[i] > 0) {
            n++;
            i--;
        }
        return n;
    }

    /** Total minutes per subject id over the last {@code days} days (0 = no subject). */
    static Map<Integer, Integer> bySubject(Context c, int days) {
        Map<Integer, Integer> out = new LinkedHashMap<>();
        JSONArray a = Store.array(c, Store.LOG);
        int oldest = dayKeyDaysAgo(days - 1);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null || o.optInt("d") < oldest) continue;
            int s = o.optInt("s");
            Integer cur = out.get(s);
            out.put(s, (cur == null ? 0 : cur) + o.optInt("m"));
        }
        return out;
    }

    static int totalMinutes(Context c) {
        JSONArray a = Store.array(c, Store.LOG);
        int n = 0;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) n += o.optInt("m");
        }
        return n;
    }

    static int totalSessions(Context c) {
        return Store.array(c, Store.LOG).length();
    }

    static int strictSessions(Context c) {
        JSONArray a = Store.array(c, Store.LOG);
        int n = 0;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optInt("k") == 1) n++;
        }
        return n;
    }

    static int totalDistractions(Context c) {
        JSONArray a = Store.array(c, Store.LOG);
        int n = 0;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) n += o.optInt("x");
        }
        return n;
    }

    /** Minutes per hour of day (0..23) from sessions that recorded their hour. */
    static int[] hourMinutes(Context c) {
        int[] out = new int[24];
        JSONArray a = Store.array(c, Store.LOG);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null || !o.has("h")) continue;
            int h = o.optInt("h");
            if (h >= 0 && h < 24) out[h] += o.optInt("m");
        }
        return out;
    }

    /** Minutes in the last 7 days (index 0) and the 7 days before them (index 1). */
    static int[] weekVsLast(Context c) {
        int[] d = lastDays(c, 14);
        int prev = 0, cur = 0;
        for (int i = 0; i < 7; i++) prev += d[i];
        for (int i = 7; i < 14; i++) cur += d[i];
        return new int[]{cur, prev};
    }

    /** Daily minutes for the heatmap, oldest first. */
    static int[] heatmap(Context c, int weeks) {
        return lastDays(c, weeks * 7);
    }

    /** Top focus slots as {Calendar.DAY_OF_WEEK, hour, minutes}, best first. Needs a few recorded sessions. */
    static java.util.List<int[]> bestSlots(Context c) {
        int[][] grid = new int[8][24];
        JSONArray a = Store.array(c, Store.LOG);
        boolean any = false;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null || !o.has("h") || !o.has("w")) continue;
            int w = o.optInt("w"), h = o.optInt("h");
            if (w < 1 || w > 7 || h < 0 || h > 23) continue;
            grid[w][h] += o.optInt("m");
            any = true;
        }
        java.util.List<int[]> all = new java.util.ArrayList<>();
        if (!any) return all;
        for (int w = 1; w <= 7; w++) for (int h = 0; h < 24; h++) if (grid[w][h] > 0) all.add(new int[]{w, h, grid[w][h]});
        java.util.Collections.sort(all, (x, y) -> y[2] - x[2]);
        return all.size() > 5 ? new java.util.ArrayList<>(all.subList(0, 5)) : all;
    }
}
