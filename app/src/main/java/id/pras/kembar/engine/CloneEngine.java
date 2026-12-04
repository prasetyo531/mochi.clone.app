package id.pras.kembar.engine;

import android.content.Context;
import android.util.Log;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.configuration.ClientConfiguration;

/**
 * Satu-satunya kelas yang memanggil API engine (NewBlackbox / BlackBox).
 *
 * Kalau API engine berubah di versi baru, cukup sesuaikan kelas ini;
 * UI dan data tidak perlu disentuh.
 *
 * Konsep: setiap clone = aplikasi yang sama, di-install ke "user virtual"
 * yang berbeda (userId 0, 1, 2, ...). Data tiap user terpisah total.
 */
public final class CloneEngine {

    private static final String TAG = "KembarEngine";

    private CloneEngine() {}

    /** Dipanggil dari Application.attachBaseContext, di semua proses. */
    public static void attach(final Context base) {
        try {
            BlackBoxCore.get().doAttachBaseContext(base, new ClientConfiguration() {
                @Override
                public String getHostPackageName() {
                    return base.getPackageName();
                }

                /**
                 * PRIVASI: default engine mengirim logcat + info perangkat ke server
                 * pihak ketiga (logs-sender-api.vercel.app) setiap kali crash.
                 * null = fitur kirim log dimatikan total.
                 */
                @Override
                public String getLogSenderChatId() {
                    return null;
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "doAttachBaseContext gagal", e);
        }
    }

    /** Dipanggil dari Application.onCreate, di semua proses. */
    public static void create() {
        try {
            BlackBoxCore.get().doCreate();
        } catch (Exception e) {
            Log.e(TAG, "doCreate gagal", e);
        }
    }

    /** Pastikan user virtual dengan id ini sudah ada. */
    private static void ensureUser(int userId) {
        for (var user : BlackBoxCore.get().getUsers()) {
            if (user.id == userId) return;
        }
        BlackBoxCore.get().createUser(userId);
    }

    /**
     * Clone aplikasi yang sudah terinstal di HP ke user virtual {@code userId}.
     * Jalankan di background thread, karena proses ini bisa makan beberapa detik.
     *
     * @return null kalau sukses, atau pesan error kalau gagal.
     */
    public static String install(String packageName, int userId) {
        try {
            ensureUser(userId);
            var result = BlackBoxCore.get().installPackageAsUser(packageName, userId);
            if (result != null && result.success) return null;
            return result == null ? "Engine tidak mengembalikan hasil" : String.valueOf(result.msg);
        } catch (Throwable t) {
            Log.e(TAG, "install gagal: " + packageName, t);
            return t.getClass().getSimpleName() + ": " + t.getMessage();
        }
    }

    /** Jalankan clone. @return true kalau engine berhasil memulai aplikasinya. */
    public static boolean launch(String packageName, int userId) {
        try {
            return BlackBoxCore.get().launchApk(packageName, userId);
        } catch (Throwable t) {
            Log.e(TAG, "launch gagal: " + packageName, t);
            return false;
        }
    }

    /** Apakah Google Play Services di HP ini bisa dipasang ke dalam clone. */
    public static boolean isGmsSupported() {
        try {
            return BlackBoxCore.get().isSupportGms();
        } catch (Throwable t) {
            Log.e(TAG, "isSupportGms gagal", t);
            return false;
        }
    }

    /** Apakah Google Play Services sudah terpasang di user virtual ini. */
    public static boolean isGmsInstalled(int userId) {
        try {
            return BlackBoxCore.get().isInstallGms(userId);
        } catch (Throwable t) {
            Log.e(TAG, "isInstallGms gagal", t);
            return false;
        }
    }

    /**
     * Pasang Google Play Services ke user virtual ini (dibutuhkan untuk login Google,
     * download data game, dll). Jalankan di background thread.
     *
     * @return null kalau sukses, atau pesan error kalau gagal.
     */
    public static String installGms(int userId) {
        try {
            ensureUser(userId);
            var result = BlackBoxCore.get().installGms(userId);
            if (result != null && result.success) return null;
            return result == null ? "Engine tidak mengembalikan hasil" : String.valueOf(result.msg);
        } catch (Throwable t) {
            Log.e(TAG, "installGms gagal", t);
            return t.getClass().getSimpleName() + ": " + t.getMessage();
        }
    }

    /** Lepas Google Play Services dari user virtual ini. */
    public static boolean uninstallGms(int userId) {
        try {
            return BlackBoxCore.get().uninstallGms(userId);
        } catch (Throwable t) {
            Log.e(TAG, "uninstallGms gagal", t);
            return false;
        }
    }

    /** Hapus clone beserta seluruh datanya. */
    public static void uninstall(String packageName, int userId) {
        try {
            BlackBoxCore.get().uninstallPackageAsUser(packageName, userId);
        } catch (Throwable t) {
            Log.e(TAG, "uninstall gagal: " + packageName, t);
        }
    }
}
