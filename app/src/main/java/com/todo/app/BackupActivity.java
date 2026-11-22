package com.todo.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Invisible helper: runs the system file picker to save a backup file or to restore from one. */
public class BackupActivity extends Activity {
    static final String EXTRA_MODE = "mode";
    static final int EXPORT = 1, IMPORT = 2, FOLDER = 3, SHARE_PLAN = 4;
    private static final int REQ = 41;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) return;
        int mode = getIntent().getIntExtra(EXTRA_MODE, 0);
        Intent i;
        if (mode == EXPORT) {
            i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE, "ToDo-backup-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".json");
        } else if (mode == IMPORT) {
            i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        } else if (mode == FOLDER) {
            i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        } else if (mode == SHARE_PLAN) {
            try {
                sharePlan();
            } catch (Throwable t) {
                Ui.toast(this, "ما قدرت أجهّز ملف البرنامج");
            }
            finish();
            return;
        } else {
            finish();
            return;
        }
        try {
            startActivityForResult(i, REQ);
        } catch (Throwable t) {
            Ui.toast(this, "ما لقيت مدير ملفات");
            finish();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        try {
            Uri u = data == null ? null : data.getData();
            if (req == REQ && res == RESULT_OK && u != null) {
                int mode = getIntent().getIntExtra(EXTRA_MODE, 0);
                if (mode == EXPORT) export(u);
                else if (mode == FOLDER) folder(u);
                else restore(u);
            }
        } catch (Throwable t) {
            Ui.toast(this, "صار خطأ بالنسخ الاحتياطي");
        }
        finish();
    }

    private void folder(Uri u) {
        getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        Backup.setFolder(this, u);
        Ui.toast(this, Backup.autoRun(this) ? "انحفظت أول نسخة بالمجلد" : "ما قدرت أكتب بالمجلد");
        Bus.changed();
    }

    /** Writes the weekly plan as a text file in the cache and offers it to any app through the share sheet. */
    private void sharePlan() throws Exception {
        java.io.File dir = new java.io.File(getCacheDir(), "share");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new java.io.IOException();
        java.io.File f = new java.io.File(dir, "ToDo-plan.txt");
        try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) {
            o.write(Block.weekText(this).getBytes(StandardCharsets.UTF_8));
        }
        Uri u = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".files", f);
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, u)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Intent chooser = Intent.createChooser(send, "مشاركة البرنامج");
        startActivity(chooser);
    }

    private void export(Uri u) throws Exception {
        try (OutputStream o = getContentResolver().openOutputStream(u, "wt")) {
            if (o == null) throw new java.io.IOException();
            o.write(Backup.toJson(this).getBytes(StandardCharsets.UTF_8));
        }
        Ui.toast(this, "انحفظت النسخة الاحتياطية");
    }

    private void restore(Uri u) throws Exception {
        String json;
        try (InputStream in = getContentResolver().openInputStream(u)) {
            if (in == null) throw new java.io.IOException();
            json = Backup.readAll(in);
        }
        if (Backup.restore(this, json)) {
            Ui.toast(this, "انستعادت البيانات");
            Intent m = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(m);
        } else {
            Ui.toast(this, "الملف مو نسخة صالحة من ToDo");
        }
    }
}
