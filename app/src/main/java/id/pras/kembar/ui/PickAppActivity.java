package id.pras.kembar.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import id.pras.kembar.R;
import id.pras.kembar.data.CloneEntry;
import id.pras.kembar.data.CloneRegistry;
import id.pras.kembar.engine.CloneEngine;

/** Pilih aplikasi terinstal untuk di-clone. */
public class PickAppActivity extends Activity {

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private CloneRegistry registry;
    private AppAdapter adapter;
    private ProgressBar loading;
    private List<AppInfo> allApps = new ArrayList<>();
    private boolean busy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pick);
        if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true);

        registry = new CloneRegistry(this);
        adapter = new AppAdapter();
        loading = findViewById(R.id.loading);

        ListView list = findViewById(R.id.list);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> clone(adapter.getItem(position)));

        EditText search = findViewById(R.id.search);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { filter(s.toString()); }
        });

        io.execute(() -> {
            List<AppInfo> apps = AppInfo.launchableApps(this);
            main.post(() -> {
                allApps = apps;
                loading.setVisibility(View.GONE);
                filter(search.getText().toString());
            });
        });
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onDestroy() {
        io.shutdown();
        super.onDestroy();
    }

    private void filter(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<AppInfo> out = new ArrayList<>();
        for (AppInfo a : allApps) {
            if (q.isEmpty()
                    || a.label.toLowerCase(Locale.ROOT).contains(q)
                    || a.packageName.toLowerCase(Locale.ROOT).contains(q)) {
                out.add(a);
            }
        }
        adapter.setApps(out);
    }

    private void clone(AppInfo app) {
        if (busy) return;
        int userId = registry.nextFreeUserId(app.packageName);
        if (userId < 0) {
            Toast.makeText(this, getString(R.string.clone_limit, CloneRegistry.MAX_CLONES_PER_APP),
                    Toast.LENGTH_LONG).show();
            return;
        }
        busy = true;

        AlertDialog progress = new AlertDialog.Builder(this)
                .setTitle(getString(R.string.cloning, app.label))
                .setView(new ProgressBar(this))
                .setCancelable(false)
                .show();

        io.execute(() -> {
            String error = CloneEngine.install(app.packageName, userId);
            if (error == null) {
                registry.add(new CloneEntry(app.packageName, userId, System.currentTimeMillis()));
            }
            main.post(() -> {
                busy = false;
                if (isFinishing() || isDestroyed()) return;
                progress.dismiss();
                if (error == null) {
                    Toast.makeText(this, getString(R.string.clone_done, app.label, userId + 1),
                            Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    new AlertDialog.Builder(this)
                            .setTitle(R.string.clone_failed)
                            .setMessage(error)
                            .setPositiveButton(android.R.string.ok, null)
                            .show();
                }
            });
        });
    }

    private final class AppAdapter extends BaseAdapter {
        private List<AppInfo> apps = new ArrayList<>();

        void setApps(List<AppInfo> apps) {
            this.apps = apps;
            notifyDataSetChanged();
        }

        @Override public int getCount() { return apps.size(); }
        @Override public AppInfo getItem(int position) { return apps.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app, parent, false);
            AppInfo app = getItem(position);
            ((ImageView) v.findViewById(R.id.icon)).setImageDrawable(app.icon);
            ((TextView) v.findViewById(R.id.title)).setText(app.label);
            ((TextView) v.findViewById(R.id.subtitle)).setText(app.packageName);
            return v;
        }
    }
}
