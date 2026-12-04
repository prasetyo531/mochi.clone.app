package id.pras.kembar.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import id.pras.kembar.R;
import id.pras.kembar.data.CloneEntry;
import id.pras.kembar.data.CloneRegistry;
import id.pras.kembar.engine.CloneEngine;

/** Layar utama: daftar clone. Ketuk untuk membuka, tekan lama untuk opsi (Google Services, hapus). */
public class MainActivity extends Activity {

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private CloneRegistry registry;
    private CloneAdapter adapter;
    private TextView emptyView;
    private boolean askedPermission;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        registry = new CloneRegistry(this);
        adapter = new CloneAdapter();

        ListView list = findViewById(R.id.list);
        emptyView = findViewById(R.id.empty);
        list.setEmptyView(emptyView);
        list.setAdapter(adapter);

        list.setOnItemClickListener((parent, view, position, id) -> launch(adapter.getItem(position)));
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            showOptions(adapter.getItem(position));
            return true;
        });

        findViewById(R.id.add).setOnClickListener(v ->
                startActivity(new Intent(this, PickAppActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
        if (!askedPermission && !StoragePermission.isGranted(this)) {
            askedPermission = true;
            StoragePermission.request(this);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != StoragePermission.REQUEST_CODE) return;
        if (StoragePermission.hasRuntimePermission(this)) {
            // Lanjut ke langkah berikutnya (Akses semua file di Android 11+).
            StoragePermission.request(this);
        } else {
            Toast.makeText(this, R.string.storage_denied, Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        }
    }

    @Override
    protected void onDestroy() {
        io.shutdown();
        super.onDestroy();
    }

    private void reload() {
        io.execute(() -> {
            List<Row> rows = new ArrayList<>();
            for (CloneEntry e : registry.all()) {
                rows.add(new Row(e, AppInfo.of(this, e.packageName)));
            }
            main.post(() -> adapter.setRows(rows));
        });
    }

    private void launch(Row row) {
        if (!StoragePermission.isGranted(this)) {
            StoragePermission.request(this);
            return;
        }
        Toast.makeText(this, getString(R.string.opening, row.title()), Toast.LENGTH_SHORT).show();
        io.execute(() -> {
            boolean ok = CloneEngine.launch(row.entry.packageName, row.entry.userId);
            if (!ok) {
                main.post(() -> Toast.makeText(this, R.string.open_failed, Toast.LENGTH_LONG).show());
            }
        });
    }

    /** Menu tekan lama: Google Play Services & hapus. */
    private void showOptions(Row row) {
        io.execute(() -> {
            boolean supported = CloneEngine.isGmsSupported();
            boolean installed = supported && CloneEngine.isGmsInstalled(row.entry.userId);
            main.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                String gmsLabel = !supported ? getString(R.string.gms_unsupported)
                        : installed ? getString(R.string.gms_uninstall)
                        : getString(R.string.gms_install);
                new AlertDialog.Builder(this)
                        .setTitle(row.title())
                        .setItems(new CharSequence[]{gmsLabel, getString(R.string.delete_clone)}, (d, which) -> {
                            if (which == 0 && supported) toggleGms(row, installed);
                            else if (which == 1) confirmDelete(row);
                        })
                        .show();
            });
        });
    }

    private void toggleGms(Row row, boolean installed) {
        AlertDialog progress = new AlertDialog.Builder(this)
                .setTitle(installed ? R.string.gms_removing : R.string.gms_installing)
                .setView(new ProgressBar(this))
                .setCancelable(false)
                .show();
        io.execute(() -> {
            String error = installed
                    ? (CloneEngine.uninstallGms(row.entry.userId) ? null : getString(R.string.gms_remove_failed))
                    : CloneEngine.installGms(row.entry.userId);
            main.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                progress.dismiss();
                if (error == null) {
                    Toast.makeText(this, installed ? R.string.gms_removed : R.string.gms_installed,
                            Toast.LENGTH_LONG).show();
                } else {
                    new AlertDialog.Builder(this)
                            .setTitle(R.string.gms_failed)
                            .setMessage(error)
                            .setPositiveButton(android.R.string.ok, null)
                            .show();
                }
            });
        });
    }

    private void confirmDelete(Row row) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.delete_title, row.title()))
                .setMessage(R.string.delete_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> io.execute(() -> {
                    CloneEngine.uninstall(row.entry.packageName, row.entry.userId);
                    registry.remove(row.entry);
                    reload();
                }))
                .show();
    }

    /** Satu baris daftar: data clone + info aplikasi aslinya. */
    private final class Row {
        final CloneEntry entry;
        final AppInfo app;

        Row(CloneEntry entry, AppInfo app) {
            this.entry = entry;
            this.app = app;
        }

        String title() {
            return getString(R.string.clone_title, app.label, entry.number());
        }
    }

    private final class CloneAdapter extends BaseAdapter {
        private List<Row> rows = new ArrayList<>();

        void setRows(List<Row> rows) {
            this.rows = rows;
            notifyDataSetChanged();
        }

        @Override public int getCount() { return rows.size(); }
        @Override public Row getItem(int position) { return rows.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app, parent, false);
            Row row = getItem(position);
            ((ImageView) v.findViewById(R.id.icon)).setImageDrawable(row.app.icon);
            ((TextView) v.findViewById(R.id.title)).setText(row.title());
            ((TextView) v.findViewById(R.id.subtitle)).setText(row.app.packageName);
            return v;
        }
    }
}
