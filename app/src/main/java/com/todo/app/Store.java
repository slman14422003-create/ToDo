package com.todo.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

/** All persistent state lives in one SharedPreferences file; lists are stored as JSON arrays. */
final class Store {
    private Store() {
    }

    static final String SUBJECTS = "subjects", TASKS = "tasks", ALERTS = "alerts", BLOCKS = "blocks",
            EXAMS = "exams", LOG = "log", IDEAS = "ideas";

    private static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences("todo", Context.MODE_PRIVATE);
    }

    static String themeMode(Context c) {
        return p(c).getString("theme", Appearance.AUTO);
    }

    static void setThemeMode(Context c, String v) {
        p(c).edit().putString("theme", v).apply();
    }

    static boolean haptics(Context c) {
        return p(c).getBoolean("haptics", true);
    }

    static void setHaptics(Context c, boolean v) {
        p(c).edit().putBoolean("haptics", v).apply();
    }

    static int i(Context c, String k, int d) {
        return p(c).getInt(k, d);
    }

    static void putI(Context c, String k, int v) {
        p(c).edit().putInt(k, v).apply();
    }

    static long l(Context c, String k, long d) {
        return p(c).getLong(k, d);
    }

    static void putL(Context c, String k, long v) {
        p(c).edit().putLong(k, v).apply();
    }

    static boolean b(Context c, String k, boolean d) {
        return p(c).getBoolean(k, d);
    }

    static void putB(Context c, String k, boolean v) {
        p(c).edit().putBoolean(k, v).apply();
    }

    static String s(Context c, String k, String d) {
        return p(c).getString(k, d);
    }

    static void putS(Context c, String k, String v) {
        p(c).edit().putString(k, v).apply();
    }

    static JSONArray array(Context c, String key) {
        try {
            return new JSONArray(p(c).getString(key, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static void putArray(Context c, String key, JSONArray a) {
        p(c).edit().putString(key, a.toString()).apply();
    }

    static synchronized int nextId(Context c) {
        SharedPreferences sp = p(c);
        int id = sp.getInt("next_id", 1);
        sp.edit().putInt("next_id", id + 1).apply();
        return id;
    }
}
