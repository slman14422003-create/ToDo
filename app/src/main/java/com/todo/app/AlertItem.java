package com.todo.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** A reminder: either at a fixed time (once or on chosen weekdays) or repeating every N minutes inside a window. */
final class AlertItem {
    static final int AT_TIME = 0, INTERVAL = 1;
    static final int SOUND_NOTIF = 0, SOUND_ALARM = 1, SOUND_RING = 2, SOUND_VIBRATE = 3, SOUND_SILENT = 4;
    static final String[] SOUNDS = {"نغمة الإشعار", "نغمة المنبّه", "نغمة الاتصال", "اهتزاز فقط", "صامت"};

    int id;
    String title = "";
    int type = AT_TIME;
    int hour = 8, minute = 0;
    int days;              // bit (dow - 1) per Calendar day-of-week; 0 = once / every day for interval alerts
    boolean enabled = true;
    int interval = 45;     // minutes (INTERVAL)
    int from = 8 * 60, to = 22 * 60;  // window in minutes of day (INTERVAL)
    int sound = SOUND_NOTIF;

    static List<AlertItem> all(Context c) {
        List<AlertItem> out = new ArrayList<>();
        JSONArray a = Store.array(c, Store.ALERTS);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            AlertItem x = new AlertItem();
            x.id = o.optInt("id");
            x.title = o.optString("t");
            x.type = o.optInt("ty");
            x.hour = o.optInt("h", 8);
            x.minute = o.optInt("m");
            x.days = o.optInt("d");
            x.enabled = o.optBoolean("on", true);
            x.interval = Math.max(5, o.optInt("iv", 45));
            x.from = o.optInt("f", 8 * 60);
            x.to = o.optInt("to", 22 * 60);
            x.sound = Math.max(0, Math.min(SOUNDS.length - 1, o.optInt("so", SOUND_NOTIF)));
            out.add(x);
        }
        return out;
    }

    static AlertItem get(Context c, int id) {
        for (AlertItem a : all(c)) if (a.id == id) return a;
        return null;
    }

    static void save(Context c, AlertItem x) {
        if (x.id == 0) x.id = Store.nextId(c);
        List<AlertItem> list = all(c);
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == x.id) {
                list.set(i, x);
                found = true;
            }
        }
        if (!found) list.add(x);
        write(c, list);
        schedule(c, x);
    }

    static void delete(Context c, int id) {
        List<AlertItem> list = all(c);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id == id) list.remove(i);
        write(c, list);
        Sched.cancel(c, Sched.K_ALERT, id);
        Notif.cancelAlert(c, id);
    }

    private static void write(Context c, List<AlertItem> list) {
        JSONArray a = new JSONArray();
        try {
            for (AlertItem x : list) {
                JSONObject o = new JSONObject();
                o.put("id", x.id);
                o.put("t", x.title);
                o.put("ty", x.type);
                o.put("h", x.hour);
                o.put("m", x.minute);
                o.put("d", x.days);
                o.put("on", x.enabled);
                o.put("iv", x.interval);
                o.put("f", x.from);
                o.put("to", x.to);
                o.put("so", x.sound);
                a.put(o);
            }
        } catch (JSONException ignored) {
        }
        Store.putArray(c, Store.ALERTS, a);
        Bus.changed();
    }

    private boolean dayOk(Calendar cal) {
        return days == 0 || (days & (1 << (cal.get(Calendar.DAY_OF_WEEK) - 1))) != 0;
    }

    /** First trigger strictly after {@code after}, or 0 when none (a one-time alert whose time has passed is rolled to tomorrow). */
    long next(long after) {
        Calendar cal = Calendar.getInstance();
        for (int off = 0; off < 9; off++) {
            cal.setTimeInMillis(after);
            cal.add(Calendar.DAY_OF_MONTH, off);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            if (!dayOk(cal)) continue;
            if (type == AT_TIME) {
                cal.set(Calendar.HOUR_OF_DAY, hour);
                cal.set(Calendar.MINUTE, minute);
                if (cal.getTimeInMillis() > after) return cal.getTimeInMillis();
            } else {
                for (int m = from; m <= to; m += interval) {
                    cal.set(Calendar.HOUR_OF_DAY, m / 60);
                    cal.set(Calendar.MINUTE, m % 60);
                    if (cal.getTimeInMillis() > after) return cal.getTimeInMillis();
                }
            }
        }
        return 0;
    }

    static void schedule(Context c, AlertItem x) {
        Sched.cancel(c, Sched.K_ALERT, x.id);
        if (!x.enabled) return;
        long at = x.next(System.currentTimeMillis());
        if (at > 0) Sched.exact(c, at, Sched.K_ALERT, x.id);
    }

    static void scheduleAll(Context c) {
        for (AlertItem x : all(c)) schedule(c, x);
    }

    /** The sound new alerts of this type start with: the one used last time, otherwise a quiet one for repeating alerts. */
    static int defaultSound(Context c, int type) {
        return Math.max(0, Math.min(SOUNDS.length - 1, Store.i(c, "al_snd_" + type, type == INTERVAL ? SOUND_VIBRATE : SOUND_NOTIF)));
    }

    /** Called after the alert fired: book the next one, or switch a one-time alert off. */
    static void afterFire(Context c, AlertItem x) {
        boolean once = x.type == AT_TIME && x.days == 0;
        if (once) {
            x.enabled = false;
            save(c, x);
        } else {
            schedule(c, x);
        }
    }

    String when(Context c) {
        if (type == AT_TIME) {
            String t = Fmt.minOfDay(c, hour * 60 + minute);
            return t + " · " + daysText();
        }
        return Fmt.n(c, "كل " + Fmt.dur(interval) + " من " + Fmt.minOfDay(c, from) + " إلى " + Fmt.minOfDay(c, to));
    }

    String daysText() {
        if (days == 0) return type == AT_TIME ? "مرة وحدة" : "كل يوم";
        if (days == 127) return "كل يوم";
        StringBuilder b = new StringBuilder();
        for (int d : Fmt.ORDER) {
            if ((days & (1 << (d - 1))) != 0) {
                if (b.length() > 0) b.append("، ");
                b.append(Fmt.DAYS_SHORT[d]);
            }
        }
        return b.toString();
    }
}
