package com.todo.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Snapshot of every saved setting and list as one JSON document, used by the crash guard and by manual export / import. */
final class Backup {
    private Backup() {
    }

    static final String CRASH = "crash_backup.json", GOOD = "last_good_backup.json", FLAG = "crash.flag";
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private static final int MAX_KEY = 128;

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("todo", Context.MODE_PRIVATE);
    }

    static String toJson(Context c) throws Exception {
        JSONObject root = new JSONObject();
        root.put("app", "todo");
        root.put("version", 1);
        root.put("time", System.currentTimeMillis());
        JSONArray items = new JSONArray();
        for (Map.Entry<String, ?> e : prefs(c).getAll().entrySet()) {
            Object v = e.getValue();
            String t;
            Object val = v;
            if (v instanceof Integer) t = "i";
            else if (v instanceof Long) t = "l";
            else if (v instanceof Boolean) t = "b";
            else if (v instanceof Float) t = "f";
            else if (v instanceof String) t = "s";
            else if (v instanceof Set) {
                t = "set";
                val = new JSONArray((Set<?>) v);
            } else continue;
            JSONObject o = new JSONObject();
            o.put("k", e.getKey());
            o.put("t", t);
            o.put("v", val);
            items.put(o);
        }
        root.put("items", items);
        return root.toString();
    }

    /** Replaces the saved state with the snapshot. Returns false (and changes nothing) when the document is not valid. */
    static boolean restore(Context c, String json) {
        try {
            if (json == null || json.length() > MAX_BYTES) return false;
            JSONObject root = new JSONObject(json);
            if (!"todo".equals(root.optString("app"))) return false;
            JSONArray items = root.getJSONArray("items");
            SharedPreferences.Editor ed = prefs(c).edit();
            ed.clear();
            for (int i = 0; i < items.length(); i++) {
                JSONObject o = items.getJSONObject(i);
                String k = o.getString("k");
                if (k.isEmpty() || k.length() > MAX_KEY) continue;
                switch (o.getString("t")) {
                    case "i":
                        ed.putInt(k, o.getInt("v"));
                        break;
                    case "l":
                        ed.putLong(k, o.getLong("v"));
                        break;
                    case "b":
                        ed.putBoolean(k, o.getBoolean("v"));
                        break;
                    case "f":
                        ed.putFloat(k, (float) o.getDouble("v"));
                        break;
                    case "s":
                        ed.putString(k, o.getString("v"));
                        break;
                    case "set": {
                        JSONArray a = o.getJSONArray("v");
                        Set<String> s = new HashSet<>();
                        for (int j = 0; j < a.length(); j++) s.add(a.getString(j));
                        ed.putStringSet(k, s);
                        break;
                    }
                    default:
                        break;
                }
            }
            if (!ed.commit()) return false;
            try {
                Sched.rescheduleAll(c);
            } catch (Throwable ignored) {
            }
            Bus.changed();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean writeFile(Context c, String name) {
        try {
            byte[] data = toJson(c).getBytes(StandardCharsets.UTF_8);
            File dir = c.getFilesDir();
            File tmp = new File(dir, name + ".tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) {
                o.write(data);
                o.getFD().sync();
            }
            File dst = new File(dir, name);
            if (!tmp.renameTo(dst)) {
                dst.delete();
                return tmp.renameTo(dst);
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static String readFile(Context c, String name) {
        File f = new File(c.getFilesDir(), name);
        if (!f.isFile() || f.length() > MAX_BYTES) return null;
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            return readAll(in);
        } catch (Throwable t) {
            return null;
        }
    }

    static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > MAX_BYTES) throw new java.io.IOException("too large");
        }
        return out.toString("UTF-8");
    }

    static boolean has(Context c, String name) {
        return new File(c.getFilesDir(), name).isFile();
    }
}
