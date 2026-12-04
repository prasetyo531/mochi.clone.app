package id.pras.kembar.ui;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;

import id.pras.kembar.R;

/**
 * Izin penyimpanan untuk aplikasi yang di-clone.
 *
 * Semua clone memakai izin milik Kembar. Tanpa izin ini, clone tidak bisa
 * menulis file (misalnya data game), dan game biasanya menampilkan
 * "Download Failed / storage tidak cukup".
 *
 * - Android 6–10 : izin runtime READ/WRITE_EXTERNAL_STORAGE
 * - Android 11+  : ditambah "Akses semua file" (MANAGE_EXTERNAL_STORAGE)
 */
final class StoragePermission {

    static final int REQUEST_CODE = 4201;

    private StoragePermission() {}

    static boolean hasRuntimePermission(Activity a) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true;
        return a.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                && a.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean hasAllFilesAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return true;
        return Environment.isExternalStorageManager();
    }

    static boolean isGranted(Activity a) {
        return hasRuntimePermission(a) && hasAllFilesAccess();
    }

    /** Minta izin yang belum ada, satu per satu. Aman dipanggil berulang. */
    static void request(Activity a) {
        if (!hasRuntimePermission(a)) {
            a.requestPermissions(new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            }, REQUEST_CODE);
            return;
        }
        if (!hasAllFilesAccess()) {
            new AlertDialog.Builder(a)
                    .setTitle(R.string.storage_title)
                    .setMessage(R.string.storage_message)
                    .setNegativeButton(R.string.later, null)
                    .setPositiveButton(R.string.open_settings, (d, w) -> openAllFilesSettings(a))
                    .show();
        }
    }

    private static void openAllFilesSettings(Activity a) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
            i.setData(Uri.parse("package:" + a.getPackageName()));
            a.startActivity(i);
        } catch (ActivityNotFoundException e) {
            a.startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
        }
    }
}
