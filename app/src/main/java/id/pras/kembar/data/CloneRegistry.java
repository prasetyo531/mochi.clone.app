package id.pras.kembar.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Menyimpan daftar clone di SharedPreferences (format JSON).
 * Engine menyimpan aplikasinya sendiri; registry ini hanya untuk UI.
 */
public final class CloneRegistry {

    /** Batas jumlah clone per aplikasi, supaya penyimpanan HP tidak habis. */
    public static final int MAX_CLONES_PER_APP = 20;

    private static final String PREFS = "kembar_clones";
    private static final String KEY = "clones";

    private final SharedPreferences prefs;

    public CloneRegistry(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public synchronized List<CloneEntry> all() {
        List<CloneEntry> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new CloneEntry(o.getString("pkg"), o.getInt("user"), o.optLong("at")));
            }
        } catch (JSONException ignored) {
            // Data rusak: anggap kosong.
        }
        Collections.sort(list, (a, b) -> {
            int c = a.packageName.compareTo(b.packageName);
            return c != 0 ? c : Integer.compare(a.userId, b.userId);
        });
        return list;
    }

    /** userId terkecil yang belum dipakai untuk aplikasi ini, atau -1 kalau sudah penuh. */
    public synchronized int nextFreeUserId(String packageName) {
        boolean[] used = new boolean[MAX_CLONES_PER_APP];
        for (CloneEntry e : all()) {
            if (e.packageName.equals(packageName) && e.userId >= 0 && e.userId < MAX_CLONES_PER_APP) {
                used[e.userId] = true;
            }
        }
        for (int i = 0; i < MAX_CLONES_PER_APP; i++) {
            if (!used[i]) return i;
        }
        return -1;
    }

    public synchronized void add(CloneEntry entry) {
        List<CloneEntry> list = all();
        list.add(entry);
        save(list);
    }

    public synchronized void remove(CloneEntry entry) {
        List<CloneEntry> list = all();
        for (int i = list.size() - 1; i >= 0; i--) {
            CloneEntry e = list.get(i);
            if (e.packageName.equals(entry.packageName) && e.userId == entry.userId) {
                list.remove(i);
            }
        }
        save(list);
    }

    private void save(List<CloneEntry> list) {
        JSONArray arr = new JSONArray();
        try {
            for (CloneEntry e : list) {
                JSONObject o = new JSONObject();
                o.put("pkg", e.packageName);
                o.put("user", e.userId);
                o.put("at", e.createdAt);
                arr.put(o);
            }
        } catch (JSONException ignored) {
            // Tidak akan terjadi untuk tipe data sederhana ini.
        }
        prefs.edit().putString(KEY, arr.toString()).apply();
    }
}
