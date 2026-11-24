package com.todo.app;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;

import java.security.MessageDigest;

/** Refuses to run when the APK was re-signed by someone else (the expected hash is baked in at build time). */
final class SigGuard {
    private SigGuard() {
    }

    static boolean ok(Context c) {
        try {
            String expected = BuildConfig.SIG_SHA256;
            if (BuildConfig.DEBUG || expected == null || expected.isEmpty()) return true;
            SigningInfo si = c.getPackageManager().getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES).signingInfo;
            if (si == null) return false;
            Signature[] sigs = si.hasMultipleSigners() ? si.getApkContentsSigners() : si.getSigningCertificateHistory();
            if (sigs == null) return false;
            for (Signature s : sigs) {
                byte[] d = MessageDigest.getInstance("SHA-256").digest(s.toByteArray());
                StringBuilder b = new StringBuilder();
                for (byte x : d) b.append(String.format("%02x", x));
                if (b.toString().equalsIgnoreCase(expected)) return true;
            }
            return false;
        } catch (Throwable t) {
            return true;
        }
    }
}
