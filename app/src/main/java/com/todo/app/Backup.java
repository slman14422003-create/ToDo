package com.todo.app;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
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
            Store.bumpAll();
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

    // ------------------------------------------------------------------ automatic copy to a chosen folder

    static final String K_TREE = "bk_tree", K_AUTO = "bk_auto", K_EVERY = "bk_every", K_LAST = "bk_last";
    static final int[] EVERY_DAYS = {1, 3, 7};
    private static final int KEEP = 5;
    private static final String AUTO_PREFIX = "ToDo-auto-";

    static boolean autoOn(Context c) {
        return Store.b(c, K_AUTO, false) && !Store.s(c, K_TREE, "").isEmpty();
    }

    /** Remembers the folder the user picked (the persistable permission is taken by the caller) and turns the copies on. */
    static void setFolder(Context c, Uri tree) {
        Store.putS(c, K_TREE, tree.toString());
        Store.putB(c, K_AUTO, true);
        Sched.scheduleBackup(c);
    }

    static void autoOff(Context c) {
        Store.putB(c, K_AUTO, false);
        Sched.scheduleBackup(c);
    }

    /** Runs the copy when the chosen interval has passed since the last one (one hour of slack). */
    static void autoIfDue(Context c) {
        if (!autoOn(c)) return;
        long every = Math.max(1, Store.i(c, K_EVERY, 1)) * 86400000L;
        if (System.currentTimeMillis() - Store.l(c, K_LAST, 0L) < every - 3600000L) return;
        autoRun(c);
    }

    /** Writes a fresh backup file into the chosen folder and keeps only the newest few. */
    static boolean autoRun(Context c) {
        try {
            String t = Store.s(c, K_TREE, "");
            if (t.isEmpty()) return false;
            Uri tree = Uri.parse(t);
            ContentResolver r = c.getContentResolver();
            String parentId = DocumentsContract.getTreeDocumentId(tree);
            Uri parent = DocumentsContract.buildDocumentUriUsingTree(tree, parentId);
            String name = AUTO_PREFIX + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".json";
            Uri doc = DocumentsContract.createDocument(r, parent, "application/json", name);
            if (doc == null) return false;
            try (OutputStream o = r.openOutputStream(doc, "wt")) {
                if (o == null) return false;
                o.write(toJson(c).getBytes(StandardCharsets.UTF_8));
            }
            Store.putL(c, K_LAST, System.currentTimeMillis());
            prune(r, tree, parentId);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void prune(ContentResolver r, Uri tree, String parentId) {
        Cursor cur = null;
        try {
            Uri kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId);
            cur = r.query(kids, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null);
            if (cur == null) return;
            List<String[]> mine = new ArrayList<>();
            while (cur.moveToNext()) {
                String id = cur.getString(0), n = cur.getString(1);
                if (id != null && n != null && n.startsWith(AUTO_PREFIX)) mine.add(new String[]{n, id});
            }
            Collections.sort(mine, (a, b) -> a[0].compareTo(b[0]));
            for (int i = 0; i < mine.size() - KEEP; i++) {
                try {
                    DocumentsContract.deleteDocument(r, DocumentsContract.buildDocumentUriUsingTree(tree, mine.get(i)[1]));
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cur != null) cur.close();
        }
    }
}
