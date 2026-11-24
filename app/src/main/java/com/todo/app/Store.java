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

    /** Bumped on every list write; caches and screens compare it to know whether data changed. */
    static volatile int version;
    private static volatile int epoch;
    private static final java.util.concurrent.ConcurrentHashMap<String, Integer> VERS = new java.util.concurrent.ConcurrentHashMap<>();

    /** Version of one list key (changes whenever that list is written or the whole state is replaced). */
    static long version(String key) {
        Integer v = VERS.get(key);
        return ((long) epoch << 32) | (v == null ? 0 : v);
    }

    static synchronized void bump(String key) {
        Integer v = VERS.get(key);
        VERS.put(key, v == null ? 1 : v + 1);
        version++;
    }

    /** A scalar setting changed: screens that only compare the global version rebuild conservatively. */
    private static synchronized void touch() {
        version++;
    }

    /** The whole state was replaced (backup restore): every cache is stale. */
    static synchronized void bumpAll() {
        epoch++;
        version++;
    }

    private static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences("todo", Context.MODE_PRIVATE);
    }

    static String themeMode(Context c) {
        return p(c).getString("theme", Appearance.AUTO);
    }

    static void setThemeMode(Context c, String v) {
        p(c).edit().putString("theme", v).apply();
        touch();
    }

    static boolean haptics(Context c) {
        return p(c).getBoolean("haptics", true);
    }

    static void setHaptics(Context c, boolean v) {
        p(c).edit().putBoolean("haptics", v).apply();
        touch();
    }

    static int i(Context c, String k, int d) {
        return p(c).getInt(k, d);
    }

    static void putI(Context c, String k, int v) {
        p(c).edit().putInt(k, v).apply();
        touch();
    }

    static long l(Context c, String k, long d) {
        return p(c).getLong(k, d);
    }

    static void putL(Context c, String k, long v) {
        p(c).edit().putLong(k, v).apply();
        touch();
    }

    static boolean b(Context c, String k, boolean d) {
        return p(c).getBoolean(k, d);
    }

    static void putB(Context c, String k, boolean v) {
        p(c).edit().putBoolean(k, v).apply();
        touch();
    }

    static String s(Context c, String k, String d) {
        return p(c).getString(k, d);
    }

    static void putS(Context c, String k, String v) {
        p(c).edit().putString(k, v).apply();
        touch();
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
        bump(key);
    }

    static synchronized int nextId(Context c) {
        SharedPreferences sp = p(c);
        int id = sp.getInt("next_id", 1);
        sp.edit().putInt("next_id", id + 1).apply();
        return id;
    }
}
