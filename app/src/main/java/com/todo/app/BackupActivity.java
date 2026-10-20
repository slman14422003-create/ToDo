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
    static final int EXPORT = 1, IMPORT = 2;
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
                if (getIntent().getIntExtra(EXTRA_MODE, 0) == EXPORT) export(u);
                else restore(u);
            }
        } catch (Throwable t) {
            Ui.toast(this, "صار خطأ بالنسخ الاحتياطي");
        }
        finish();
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
