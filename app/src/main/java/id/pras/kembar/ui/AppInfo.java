package id.pras.kembar.ui;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Label + ikon aplikasi asli yang terinstal di HP. */
final class AppInfo {
    final String packageName;
    final String label;
    final Drawable icon;

    private AppInfo(String packageName, String label, Drawable icon) {
        this.packageName = packageName;
        this.label = label;
        this.icon = icon;
    }

    /** Info satu aplikasi; kalau aplikasi aslinya sudah dihapus, pakai nama paket & ikon default. */
    static AppInfo of(Context context, String packageName) {
        PackageManager pm = context.getPackageManager();
        try {
            ApplicationInfo ai = pm.getApplicationInfo(packageName, 0);
            return new AppInfo(packageName, String.valueOf(pm.getApplicationLabel(ai)), pm.getApplicationIcon(ai));
        } catch (PackageManager.NameNotFoundException e) {
            return new AppInfo(packageName, packageName, pm.getDefaultActivityIcon());
        }
    }

    /** Semua aplikasi yang muncul di launcher, kecuali aplikasi ini sendiri. Urut sesuai nama. */
    static List<AppInfo> launchableApps(Context context) {
        PackageManager pm = context.getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(intent, 0);

        Set<String> seen = new HashSet<>();
        List<AppInfo> apps = new ArrayList<>();
        for (ResolveInfo ri : resolved) {
            ApplicationInfo ai = ri.activityInfo.applicationInfo;
            if (ai.packageName.equals(context.getPackageName())) continue;
            if (!seen.add(ai.packageName)) continue;
            apps.add(new AppInfo(ai.packageName, String.valueOf(ai.loadLabel(pm)), ai.loadIcon(pm)));
        }
        Collator collator = Collator.getInstance();
        apps.sort((a, b) -> collator.compare(a.label, b.label));
        return apps;
    }
}
