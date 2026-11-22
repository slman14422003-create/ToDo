package com.todo.app;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.content.pm.PackageInfo;
import android.app.PendingIntent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/** Checks the GitHub releases of the app, downloads the signed APK and hands it to the system installer. */
final class Updater {
    private Updater() {
    }

    static final String REPO = "slman14422003-create/ToDo";
    static final String API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    static final String PAGE = "https://github.com/" + REPO + "/releases";
    static final String K_LAST = "upd_last", K_NEW = "upd_new", K_MSG = "upd_msg";
    private static final long EVERY_MS = 12L * 3600_000L;

    static final class Release {
        String tag = "", name = "", notes = "", apkUrl = "", apkName = "", shaUrl = "", sha = "";
        long size;
        boolean newer;
    }

    interface Done {
        void on(Release r, String error);
    }

    interface Progress {
        void on(long done, long total);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static HttpURLConnection open(String url, String accept) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(30000);
        h.setInstanceFollowRedirects(true);
        h.setRequestProperty("User-Agent", "ToDo-Studio-Updater");
        h.setRequestProperty("Accept", accept);
        return h;
    }

    /** The tag without any leading "v", so it can be shown as one clean "v1.2". */
    static String label(String tag) {
        if (tag == null) return "";
        String t = tag.trim().replaceFirst("^[vV]+", "");
        return t.isEmpty() ? "" : "v" + t;
    }

    /** Version compare on the numeric parts only ("v1.2.3" -> 1,2,3). */
    static boolean isNewer(String remote, String local) {
        int[] a = parts(remote), b = parts(local);
        int n = Math.max(a.length, b.length);
        for (int i = 0; i < n; i++) {
            int x = i < a.length ? a[i] : 0, y = i < b.length ? b[i] : 0;
            if (x != y) return x > y;
        }
        return false;
    }

    private static int[] parts(String v) {
        if (v == null) return new int[0];
        String[] s = v.replaceAll("[^0-9.]", "").split("\\.");
        int[] out = new int[s.length];
        int n = 0;
        for (String p : s) {
            if (p.isEmpty()) continue;
            try {
                out[n++] = Integer.parseInt(p);
            } catch (NumberFormatException e) {
                out[n++] = 0;
            }
        }
        int[] r = new int[n];
        System.arraycopy(out, 0, r, 0, n);
        return r;
    }

    private static String hex64(String s) {
        if (s == null) return "";
        s = s.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("sha256:")) s = s.substring(7);
        int sp = s.indexOf(' ');
        if (sp > 0) s = s.substring(0, sp);
        return s.matches("[0-9a-f]{64}") ? s : "";
    }

    static Release fetch(Context c) throws Exception {
        HttpURLConnection h = open(API, "application/vnd.github+json");
        int code = h.getResponseCode();
        if (code == 404) throw new IOException("ما في إصدار منشور لحد هلق");
        if (code == 403 || code == 429) throw new IOException("كثرت الطلبات، جرّب بعد شوي");
        if (code != 200) throw new IOException("تعذّر الاتصال (" + code + ")");
        JSONObject o;
        try (InputStream in = h.getInputStream()) {
            o = new JSONObject(Backup.readAll(in));
        } finally {
            h.disconnect();
        }
        Release r = new Release();
        r.tag = o.optString("tag_name");
        r.name = o.optString("name");
        r.notes = o.optString("body");
        JSONArray assets = o.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.optJSONObject(i);
                if (a == null) continue;
                String n = a.optString("name");
                if (r.apkUrl.isEmpty() && n.toLowerCase(Locale.ROOT).endsWith(".apk")) {
                    r.apkName = n;
                    r.apkUrl = a.optString("browser_download_url");
                    r.size = a.optLong("size");
                    r.sha = hex64(a.optString("digest"));
                }
            }
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.optJSONObject(i);
                if (a != null && !r.apkName.isEmpty() && a.optString("name").equals(r.apkName + ".sha256")) {
                    r.shaUrl = a.optString("browser_download_url");
                }
            }
        }
        if (r.apkUrl.isEmpty()) throw new IOException("الإصدار ما فيه ملف APK");
        if (!r.shaUrl.isEmpty()) {
            try {
                HttpURLConnection s = open(r.shaUrl, "*/*");
                if (s.getResponseCode() == 200) {
                    try (InputStream in = s.getInputStream()) {
                        String h2 = hex64(Backup.readAll(in));
                        if (!h2.isEmpty()) r.sha = h2;
                    }
                }
                s.disconnect();
            } catch (Throwable ignored) {
            }
        }
        r.newer = isNewer(r.tag, BuildConfig.VERSION_NAME);
        Store.putL(c, K_LAST, System.currentTimeMillis());
        Store.putS(c, K_NEW, r.newer ? r.tag : "");
        return r;
    }

    /** Runs the check on a worker thread and answers on the main thread. */
    static void check(final Context c, final Done cb) {
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            Release r = null;
            String err = null;
            try {
                r = fetch(app);
            } catch (Throwable t) {
                err = t.getMessage() == null || t.getMessage().isEmpty() ? "ما في اتصال بالإنترنت" : t.getMessage();
                if (t instanceof java.net.UnknownHostException || t instanceof java.net.SocketTimeoutException
                        || t instanceof java.net.ConnectException) err = "ما في اتصال بالإنترنت";
            }
            final Release fr = r;
            final String fe = err;
            MAIN.post(() -> cb.on(fr, fe));
        }, "upd-check").start();
    }

    /** Quiet check at most twice a day; only leaves a flag for the "new update" badge. */
    static void background(Context c) {
        final Context app = c.getApplicationContext();
        if (System.currentTimeMillis() - Store.l(app, K_LAST, 0) < EVERY_MS) return;
        Store.putL(app, K_LAST, System.currentTimeMillis());
        new Thread(() -> {
            try {
                fetch(app);
                Bus.changed();
            } catch (Throwable ignored) {
            }
        }, "upd-bg").start();
    }

    static boolean hasNew(Context c) {
        String t = Store.s(c, K_NEW, "");
        return t != null && !t.isEmpty() && isNewer(t, BuildConfig.VERSION_NAME);
    }

    static File download(Context c, Release r, Progress p, AtomicBoolean cancel) throws Exception {
        File dir = new File(c.getCacheDir(), "updates");
        dir.mkdirs();
        File[] old = dir.listFiles();
        if (old != null) for (File f : old) f.delete();
        File f = new File(dir, "update.apk");
        HttpURLConnection h = open(r.apkUrl, "*/*");
        try {
            if (h.getResponseCode() != 200) throw new IOException("تعذّر تنزيل الملف (" + h.getResponseCode() + ")");
            long total = h.getContentLengthLong();
            if (total <= 0) total = r.size;
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            long got = 0, lastTick = 0;
            try (InputStream in = h.getInputStream(); FileOutputStream out = new FileOutputStream(f)) {
                byte[] buf = new byte[32 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (cancel.get()) {
                        out.close();
                        f.delete();
                        throw new IOException("canceled");
                    }
                    out.write(buf, 0, n);
                    md.update(buf, 0, n);
                    got += n;
                    long now = System.currentTimeMillis();
                    if (now - lastTick > 120) {
                        lastTick = now;
                        final long g = got, t = total;
                        MAIN.post(() -> p.on(g, t));
                    }
                }
                out.getFD().sync();
            }
            final long g = got, t = total;
            MAIN.post(() -> p.on(g, t));
            if (!r.sha.isEmpty()) {
                StringBuilder b = new StringBuilder();
                for (byte x : md.digest()) b.append(String.format(Locale.ROOT, "%02x", x));
                if (!b.toString().equals(r.sha)) {
                    f.delete();
                    throw new IOException("الملف تالف، فشل التحقق من البصمة");
                }
            }
        } finally {
            h.disconnect();
        }
        PackageInfo pi = c.getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
        if (pi == null || !c.getPackageName().equals(pi.packageName)) {
            f.delete();
            throw new IOException("الملف مو تحديث لهالتطبيق");
        }
        try {
            PackageInfo mine = c.getPackageManager().getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
            if (pi.getLongVersionCode() < mine.getLongVersionCode()) {
                f.delete();
                throw new IOException("رقم نسخة التحديث أقدم من المثبّتة");
            }
            Set<String> theirs = certs(pi.signingInfo);
            Set<String> ours = certs(mine.signingInfo);
            if (!theirs.isEmpty() && !ours.isEmpty() && !intersects(theirs, ours)) {
                f.delete();
                throw new IOException("التحديث موقّع بمفتاح مختلف عن نسختك المثبّتة. خذ نسخة احتياطية من المزيد، احذف التطبيق، ثم ثبّت الإصدار الجديد");
            }
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        return f;
    }

    /** SHA-256 of every certificate that signs the package, including older keys of a rotated signing lineage. */
    private static Set<String> certs(SigningInfo si) {
        Set<String> out = new HashSet<>();
        if (si == null) return out;
        Signature[] all = si.hasMultipleSigners() ? si.getApkContentsSigners() : si.getSigningCertificateHistory();
        if (all == null) return out;
        for (Signature sg : all) {
            try {
                byte[] d = MessageDigest.getInstance("SHA-256").digest(sg.toByteArray());
                StringBuilder b = new StringBuilder();
                for (byte x : d) b.append(String.format(Locale.ROOT, "%02x", x));
                out.add(b.toString());
            } catch (Exception ignored) {
            }
        }
        return out;
    }

    private static boolean intersects(Set<String> a, Set<String> b) {
        for (String x : a) {
            if (b.contains(x)) return true;
        }
        return false;
    }

    /** Streams the APK into a PackageInstaller session; the result comes back to {@link InstallReceiver}. */
    static void install(Context c, File apk) throws Exception {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        sp.setAppPackageName(c.getPackageName());
        if (Build.VERSION.SDK_INT >= 31) sp.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        int id = pi.createSession(sp);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(apk); OutputStream out = s.openWrite("todo.apk", 0, apk.length())) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                s.fsync(out);
            }
            Intent i = new Intent(c, InstallReceiver.class).setAction(InstallReceiver.ACTION);
            PendingIntent pend = PendingIntent.getBroadcast(c, id, i, PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            s.commit(pend.getIntentSender());
        }
    }
}
