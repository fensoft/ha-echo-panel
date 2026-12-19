package com.fensoft.echopanel;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseExpandableListAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ExpandableListView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

public final class AppBrowserActivity extends ScaledActivity {
    private static final int TEXT = Color.rgb(235, 242, 245);
    private static final int MUTED = Color.rgb(164, 183, 193);
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final List<App> all = new ArrayList<>();
    private final List<App> shown = new ArrayList<>();
    private PackageManager pm;
    private EditText search;
    private TextView status;
    private Button refresh;
    private ExpandableListView list;
    private Rows rows;
    private boolean loading;
    private TextView usage;
    private final Handler ticker = new Handler();
    private int sampleGeneration;
    private boolean visible;
    private long[] lastCpu;
    private final Runnable sample = new Runnable() {
        @Override public void run() {
            if (!visible) return;
            final int generation = sampleGeneration;
            worker.execute(() -> {
                long[] cpu = null;
                try (BufferedReader reader = new BufferedReader(new FileReader("/proc/stat"))) {
                    cpu = SystemUsage.parseCpu(reader.readLine());
                } catch (IOException | IllegalArgumentException | SecurityException ignored) {}
                ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
                ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(memory);
                final long[] current = cpu;
                runOnUiThread(() -> {
                    if (!visible || generation != sampleGeneration || isDestroyed()) return;
                    int percent = SystemUsage.cpuPercent(lastCpu, current);
                    lastCpu = current;
                    int ram = SystemUsage.ramPercent(memory.totalMem, memory.availMem);
                    usage.setText("CPU " + (percent < 0 ? (current == null ? getString(R.string.unavailable) : "...") : percent + "%")
                            + "   RAM " + (ram < 0 ? getString(R.string.unavailable) : ram + "%")
                            + "\n" + ((memory.totalMem - memory.availMem) / 1048576) + " / "
                            + (memory.totalMem / 1048576) + getString(R.string.memory_used));
                    ticker.postDelayed(sample, 2000);
                });
            });
        }
    };

    private static final class Entry {
        ActivityInfo info;
        String label;
        String restriction;
    }
    private static final class App {
        String label;
        String packageName;
        boolean enabled;
        Intent launch;
        final List<Entry> activities = new ArrayList<>();
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        // Freeze the orientation inherited from Fire OS; never write system settings.
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED);
        pm = getPackageManager();
        LinearLayout root = column();
        root.setPadding(dp(16), dp(10), dp(16), 0);
        root.setBackgroundColor(Color.rgb(14, 23, 30));
        LinearLayout header = row();
        TextView title = text("Echo Panel", 24, TEXT);
        header.addView(title, new LinearLayout.LayoutParams(0, dp(52), 1));
        usage = text("CPU ...   RAM ...", 14, MUTED);
        usage.setPadding(dp(8), 0, dp(12), 0);
        usage.setContentDescription(getString(R.string.usage_description));
        header.addView(usage);
        refresh = button(getString(R.string.refresh));
        refresh.setOnClickListener(v -> scan());
        header.addView(refresh);
        Button home = button(getString(R.string.alexa_home));
        home.setCompoundDrawablesWithIntrinsicBounds(android.R.drawable.ic_menu_revert, 0, 0, 0);
        home.setContentDescription(getString(R.string.home_description));
        home.setOnClickListener(v -> alexaHome());
        header.addView(home);
        root.addView(header);
        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(TEXT);
        search.setHintTextColor(MUTED);
        search.setTextSize(18);
        search.setHint(getString(R.string.search_apps));
        search.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(search.getWindowToken(), 0);
            search.clearFocus();
            return true;
        });
        root.addView(search, new LinearLayout.LayoutParams(-1, dp(52)));
        status = text(getString(R.string.loading_apps), 13, MUTED);
        root.addView(status, new LinearLayout.LayoutParams(-1, dp(28)));
        list = new ExpandableListView(this);
        list.setGroupIndicator(null);
        list.setDividerHeight(dp(1));
        rows = new Rows();
        list.setAdapter(rows);
        list.setOnChildClickListener((parent, view, group, child, id) -> {
            Entry entry = shown.get(group).activities.get(child);
            if (!entry.restriction.isEmpty()) {
                explain(UiText.legacy(this,entry.restriction), getString(R.string.restricted_activity)
                        + (entry.info.permission == null ? "" : "\n\n" + entry.info.permission));
            } else {
                launch(new Intent().setComponent(new ComponentName(entry.info.packageName, entry.info.name)));
            }
            return true;
        });
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) { filter(); }
            public void afterTextChanged(Editable s) {}
        });
        scan();
    }

    private void scan() {
        if (loading) return;
        loading = true;
        refresh.setEnabled(false);
        status.setText(getString(R.string.reading_packages));
        worker.execute(() -> {
            try {
                final List<App> result = loadCatalog();
                runOnUiThread(() -> {
                    if (isDestroyed() || isFinishing()) return;
                    all.clear(); all.addAll(result);
                    loading = false; refresh.setEnabled(true); filter();
                });
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (isDestroyed() || isFinishing()) return;
                    loading = false; refresh.setEnabled(true);
                    status.setText(getString(R.string.packages_error));
                });
            }
        });
    }

    private List<App> loadCatalog() {
        List<App> result = new ArrayList<>();
        for (PackageInfo pkg : pm.getInstalledPackages(PackageManager.GET_ACTIVITIES
                | PackageManager.MATCH_DISABLED_COMPONENTS)) {
            if (Thread.currentThread().isInterrupted()) return result;
            if (pkg.applicationInfo == null) continue;
            App app = new App();
            app.packageName = pkg.packageName;
            app.label = String.valueOf(pkg.applicationInfo.loadLabel(pm));
            app.enabled = enabled(pkg.applicationInfo.enabled,
                    pm.getApplicationEnabledSetting(pkg.packageName));
            app.launch = app.enabled ? pm.getLaunchIntentForPackage(pkg.packageName) : null;
            if (pkg.activities != null) for (ActivityInfo info : pkg.activities) {
                Entry entry = new Entry();
                entry.info = info;
                entry.label = String.valueOf(info.loadLabel(pm));
                boolean componentEnabled = enabled(info.enabled, pm.getComponentEnabledSetting(
                        new ComponentName(info.packageName, info.name)));
                boolean allowed = info.permission == null || info.permission.isEmpty()
                        || pm.checkPermission(info.permission, getPackageName()) == PackageManager.PERMISSION_GRANTED;
                entry.restriction = Catalog.restriction(app.enabled, componentEnabled,
                        info.exported || getPackageName().equals(info.packageName), allowed);
                app.activities.add(entry);
            }
            Collections.sort(app.activities, (a, b) -> a.info.name.compareToIgnoreCase(b.info.name));
            result.add(app);
        }
        Collections.sort(result, Comparator.comparing((App a) -> a.label, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(a -> a.packageName));
        return result;
    }

    private static boolean enabled(boolean manifest, int override) {
        if (override == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) return manifest;
        return override == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    private void filter() {
        for (int i = 0; i < shown.size(); i++) list.collapseGroup(i);
        shown.clear();
        String query = search.getText().toString();
        for (App app : all) {
            boolean match = Catalog.matches(query, app.label, app.packageName);
            if (!match) for (Entry entry : app.activities) {
                if (Catalog.matches(query, entry.label, entry.info.name)) { match = true; break; }
            }
            if (match) shown.add(app);
        }
        rows.notifyDataSetChanged();
        if (!loading) status.setText(shown.size() + " / " + all.size()
                + getString(R.string.packages_hint));
    }

    private void launch(Intent intent) {
        try {
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(search.getWindowToken(), 0);
            startActivity(new Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException error) {
            explain(getString(R.string.activity_error), getString(R.string.activity_error_help)
                    + error.getClass().getSimpleName());
        }
    }

    private void alexaHome() {
        Intent intent = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(
                "com.amazon.paladin", "com.amazon.paladin.app.MMLauncherActivity"));
        try { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException error) {
            launch(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
        }
    }

    private void explain(String title, String message) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK", null).show();
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private LinearLayout column() { LinearLayout v = new LinearLayout(this); v.setOrientation(1); return v; }
    private LinearLayout row() { LinearLayout v = new LinearLayout(this); v.setGravity(Gravity.CENTER_VERTICAL); return v; }
    private TextView text(String value, int size, int color) {
        TextView v = new TextView(this); v.setText(value); v.setTextSize(size); v.setTextColor(color);
        v.setGravity(Gravity.CENTER_VERTICAL); return v;
    }
    private Button button(String value) {
        Button b = new Button(this); b.setText(value); b.setAllCaps(false); b.setMinHeight(dp(48)); return b;
    }

    private final class Rows extends BaseExpandableListAdapter {
        public int getGroupCount() { return shown.size(); }
        public int getChildrenCount(int group) { return shown.get(group).activities.size(); }
        public Object getGroup(int group) { return shown.get(group); }
        public Object getChild(int group, int child) { return shown.get(group).activities.get(child); }
        public long getGroupId(int group) { return group; }
        public long getChildId(int group, int child) { return child; }
        public boolean hasStableIds() { return false; }
        public boolean isChildSelectable(int group, int child) { return true; }
        public View getGroupView(int group, boolean expanded, View recycled, ViewGroup parent) {
            LinearLayout container;
            if (recycled instanceof LinearLayout) container = (LinearLayout) recycled;
            else {
                container = row(); container.setPadding(dp(10), dp(6), dp(4), dp(6));
                LinearLayout labels = column();
                labels.addView(text("", 19, TEXT)); labels.addView(text("", 12, MUTED));
                container.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
                Button open = button(getString(R.string.open)); open.setFocusable(false);
                container.addView(open, new LinearLayout.LayoutParams(dp(88), dp(48)));
            }
            App app = shown.get(group);
            LinearLayout labels = (LinearLayout) container.getChildAt(0);
            ((TextView) labels.getChildAt(0)).setText((expanded ? "▾  " : "▸  ") + app.label);
            ((TextView) labels.getChildAt(1)).setText(app.packageName + "  ·  " + app.activities.size()
                    + getString(R.string.activities_suffix) + (app.enabled ? "" : getString(R.string.disabled_suffix)));
            Button open = (Button) container.getChildAt(1);
            open.setVisibility(app.launch == null ? View.GONE : View.VISIBLE);
            open.setOnClickListener(v -> launch(app.launch));
            return container;
        }
        public View getChildView(int group, int child, boolean last, View recycled, ViewGroup parent) {
            TextView v = recycled instanceof TextView ? (TextView) recycled : text("", 15, TEXT);
            v.setPadding(dp(28), dp(12), dp(8), dp(12)); v.setMinHeight(dp(64));
            v.setBackgroundColor(Color.rgb(22, 35, 44));
            Entry entry = shown.get(group).activities.get(child);
            v.setText(entry.label + "\n" + entry.info.name + "\n"
                    + (entry.restriction.isEmpty() ? getString(R.string.tap_launch) : UiText.legacy(AppBrowserActivity.this,entry.restriction)));
            v.setTextColor(entry.restriction.isEmpty() ? TEXT : MUTED);
            return v;
        }
    }

    @Override protected void onResume() {
        super.onResume(); visible = true; sampleGeneration++; lastCpu = null; ticker.post(sample);
    }
    @Override protected void onPause() {
        visible = false; sampleGeneration++; ticker.removeCallbacks(sample); super.onPause();
    }
    @Override protected void onDestroy() { worker.shutdownNow(); super.onDestroy(); }
}
