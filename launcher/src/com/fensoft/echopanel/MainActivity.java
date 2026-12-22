package com.fensoft.echopanel;

import android.app.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.webkit.*;
import java.io.*;
import java.util.concurrent.*;

public final class MainActivity extends ScaledActivity {
    private LinearLayout bar;
    private View escape;
    private SharedPreferences device;
    private final SharedPreferences.OnSharedPreferenceChangeListener deviceListener = (p,key) -> {
        if ("kiosk".equals(key)) runOnUiThread(() -> applyKiosk());
    };
    private void applyKiosk() {
        boolean kiosk = device.getBoolean("kiosk",false);
        bar.setVisibility(kiosk ? View.GONE : View.VISIBLE);
        escape.setVisibility(kiosk ? View.VISIBLE : View.GONE);
    }
    private WebView web;
    private LinearLayout body;
    private TextView message, usage;
    private final Handler ticker = new Handler();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private boolean visible;
    private int generation;
    private long[] lastCpu;
    private String dashboard = "";
    private boolean clearHistory;
    private int appliedScale;
    private long reload;
    private PanelScreen panel;
    private PanelNotice notice;
    private AmbientLight ambient;
    private boolean failedLoad, retryNeeded;
    private String failedUrl="";
    private int retryDelay=5;
    private final Runnable retryPage=()->{if(visible&&retryNeeded){showMessage(getString(R.string.reconnecting));loadDashboard();}};
    private final BroadcastReceiver network=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
        android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        android.net.NetworkInfo info=cm.getActiveNetworkInfo();
        if(info==null||!info.isConnected())recover(getString(R.string.network_disconnected),true);
        else if(retryNeeded&&visible){ticker.removeCallbacks(retryPage);ticker.postDelayed(retryPage,1000);}
    }};
    private void recover(String reason,boolean retry){
        failedLoad=true;retryNeeded=retry;ticker.removeCallbacks(retryPage);
        showMessage(reason+(retry?getString(R.string.retry_suffix):getString(R.string.settings_suffix)));
        if(retry&&visible){ticker.postDelayed(retryPage,retryDelay*1000L);retryDelay=Math.min(60,retryDelay*2);}
    }
    private final Runnable sample = new Runnable() {
        public void run() {
            if (!visible) return;
            final int epoch = generation;
            worker.execute(() -> {
                long[] cpu = null;
                try (BufferedReader r = new BufferedReader(new FileReader("/proc/stat"))) {
                    cpu = SystemUsage.parseCpu(r.readLine());
                } catch (IOException | RuntimeException ignored) {}
                ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
                ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(mem);
                final long[] current = cpu;
                runOnUiThread(() -> {
                    if (!visible || epoch != generation || isDestroyed()) return;
                    int percent = SystemUsage.cpuPercent(lastCpu, current);
                    lastCpu = current;
                    usage.setText("CPU " + (percent < 0 ? "--" : percent + "%") + "   RAM "
                            + SystemUsage.ramPercent(mem.totalMem, mem.availMem) + "%");
                    ticker.postDelayed(sample, 2000);
                });
            });
        }
    };
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        // Keep Fire OS ClockDream behind the dashboard and its own clock overlay.
        // Android releases this request when the window is no longer visible.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(1);
        root.setBackgroundColor(Color.rgb(14,23,30));
        device = getSharedPreferences("device",0);
        appliedScale=device.getInt("scale",100);
        reload=getPreferences(MODE_PRIVATE).getLong("reload",0);
        device.registerOnSharedPreferenceChangeListener(deviceListener);
        startService(new Intent(this,TelemetryService.class));
        bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8),0,dp(12),0);
        bar.setBackgroundColor(ToolbarStyle.BACKGROUND);
        HorizontalScrollView actionScroll=new HorizontalScrollView(this);actionScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout actions=new LinearLayout(this);actions.setGravity(Gravity.CENTER_VERTICAL);actionScroll.addView(actions);
        bar.addView(actionScroll,new LinearLayout.LayoutParams(0,-1,1));
        ToolbarStyle.add(actions, getString(R.string.apps),ToolbarStyle.APPS, () -> startActivity(new Intent(this, AppBrowserActivity.class)));
        ToolbarStyle.add(actions, "Alexa",ToolbarStyle.VOICE, () -> startActivity(new Intent(this, AlexaActivity.class)));
        ToolbarStyle.add(actions, getString(R.string.alexa_home),ToolbarStyle.HOME, () -> {
            try { startActivity(new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(
                    "com.amazon.paladin", "com.amazon.paladin.app.MMLauncherActivity"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
            catch (RuntimeException e) { new AlertDialog.Builder(this).setMessage(getString(R.string.alexa_home_error)).setPositiveButton("OK", null).show(); }
        });
        ToolbarStyle.add(actions, getString(R.string.settings),ToolbarStyle.SETTINGS, () -> settings());
        usage = label("CPU --   RAM --");
        usage.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        usage.setTextSize(12);usage.setTextColor(Color.rgb(158,178,190));
        bar.addView(usage, new LinearLayout.LayoutParams(-2,-1));
        root.addView(bar,new LinearLayout.LayoutParams(-1,dp(56)));
        body = new LinearLayout(this);
        body.setOrientation(1);
        message = label("");
        message.setPadding(dp(16),dp(8),dp(16),dp(8));
        body.addView(message,new LinearLayout.LayoutParams(-1,-2));
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        FrameLayout frame = new FrameLayout(this);
        frame.addView(root,new FrameLayout.LayoutParams(-1,-1));
        escape = new View(this);
        escape.setContentDescription(getString(R.string.exit_kiosk));
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.TOP|Gravity.LEFT);
        frame.addView(escape,corner);
        escape.setOnLongClickListener(v -> { device.edit().putBoolean("kiosk",false).apply(); return true; });
        setContentView(frame);
        panel=new PanelScreen(this,frame);
        notice=new PanelNotice(this,frame);
        ambient=new AmbientLight(this);
        registerReceiver(network,new IntentFilter(android.net.ConnectivityManager.CONNECTIVITY_ACTION));
        applyKiosk();
        try {
            web = new WebView(this);
            WebSettings options = web.getSettings();
            // WebView uses its own page scale, not the Activity density override.
            web.setInitialScale(Math.round(DeviceOptions.scale(appliedScale)
                    * getApplicationContext().getResources().getDisplayMetrics().density));
            options.setJavaScriptEnabled(true);
            options.setDomStorageEnabled(true);
            options.setAllowFileAccess(false);
            options.setAllowContentAccess(false);
            options.setAllowFileAccessFromFileURLs(false);
            options.setAllowUniversalAccessFromFileURLs(false);
            web.setWebViewClient(new WebViewClient() {
                @Override public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                    rememberPage(url);
                }
                @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap icon) {
                    // Some Fire OS WebViews deliver the HTTP error before page-start.
                    if(!url.equals(failedUrl)){
                        failedLoad=false;
                        if (!dashboard.isEmpty()) message.setVisibility(View.GONE);
                    }
                }
                @Override public void onPageFinished(WebView view, String url) {
                    if(!failedLoad){retryNeeded=false;retryDelay=5;ticker.removeCallbacks(retryPage);}
                    rememberPage(url);
                    if (clearHistory && !"about:blank".equals(url)) { view.clearHistory(); clearHistory = false; }
                }
                @Override public boolean shouldOverrideUrlLoading(WebView view, String url) { failedUrl="";return blocked(url); }
                @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) { if(request.isForMainFrame())failedUrl="";return blocked(request.getUrl().toString()); }
                @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                    if (request.isForMainFrame()) {failedUrl=request.getUrl().toString();recover(getString(R.string.dashboard_unavailable),true);}
                }
                @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                    if (request.isForMainFrame()) {failedUrl=request.getUrl().toString();recover(getString(R.string.dashboard_http) + response.getStatusCode(),response.getStatusCode()>=500);}
                }
                @Override public void onReceivedSslError(WebView view, android.webkit.SslErrorHandler handler, android.net.http.SslError error) {
                    handler.cancel(); failedUrl=error.getUrl();recover(getString(R.string.certificate_error),false);
                }
            });
            body.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        } catch (RuntimeException error) { web = null; }
        dashboard = getPreferences(MODE_PRIVATE).getString("dashboard_url", "");
        loadDashboard();
        handleCommand();
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleCommand();}
    private void handleCommand(){
        String[] command;
        while((command=PanelCommands.queue.poll())!=null){
        String action=command[0];
        if(action.equals("restart")){recreate();return;}
        if(action.equals("reload")){loadDashboard();continue;}
        if(action.equals("screensaver")){panel.showNow();continue;}
        if(action.equals("notify")){panel.touch();notice.show(command[1]);continue;}
        if(action.equals("navigate")&&web!=null)try{
            String page=PanelPolicy.navigation(dashboard,command[1]);failedUrl="";web.loadUrl(page);
        }catch(Exception e){showMessage(getString(R.string.remote_page_error));}
        }
    }
    private boolean consumedClockTouch;
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent event){
        if(panel!=null&&event.getActionMasked()==android.view.MotionEvent.ACTION_DOWN){PresenceLightService.interaction();consumedClockTouch=panel.isShowing();panel.touch();}
        if(consumedClockTouch){if(event.getActionMasked()==android.view.MotionEvent.ACTION_UP)consumedClockTouch=false;return true;}
        return super.dispatchTouchEvent(event);
    }
    private boolean blocked(String url) {
        try { return DashboardUrl.normalize(url).isEmpty(); }
        catch (IllegalArgumentException error) { showMessage(getString(R.string.http_only)); return true; }
    }
    private void showMessage(String text) { message.setText(text); message.setVisibility(View.VISIBLE); }
    private void rememberPage(String url) {
        if (url == null || dashboard.isEmpty()) return;
        String allowed=DashboardUrl.resume(dashboard,dashboard,url);
        if (!allowed.equals(url)) return;
        SharedPreferences p=getPreferences(MODE_PRIVATE);
        if (!url.equals(p.getString("last_page","")) || !dashboard.equals(p.getString("last_page_base","")))
            p.edit().putString("last_page",url).putString("last_page_base",dashboard).apply();
    }
    private void loadDashboard() {
        if (web == null) { showMessage(getString(R.string.webview_unavailable)); return; }
        web.stopLoading();
        failedUrl="";failedLoad=false;
        if (dashboard.isEmpty()) {
            web.loadUrl("about:blank"); web.setVisibility(View.GONE);
            showMessage(getString(R.string.setup_dashboard));
        } else {
            SharedPreferences p=getPreferences(MODE_PRIVATE);
            String page=DashboardUrl.resume(dashboard,p.getString("last_page_base",""),p.getString("last_page",""));
            message.setVisibility(View.GONE); web.setVisibility(View.VISIBLE); web.loadUrl(page);
        }
    }
    private void settings() { startActivity(new Intent(this, SettingsActivity.class)); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private TextView label(String value) { TextView t = new TextView(this); t.setText(value); t.setTextColor(Color.WHITE); t.setTextSize(15); return t; }
    private void addButton(LinearLayout row, String title, Runnable action) {
        Button b = new Button(this); b.setText(title); b.setAllCaps(false);
        row.addView(b,new LinearLayout.LayoutParams(-2,dp(48))); b.setOnClickListener(v -> action.run());
    }
    @Override public void onBackPressed() {
        if (web != null && web.canGoBack() && !dashboard.isEmpty()) web.goBack();
    }
    @Override protected void onResume() {
        super.onResume();
        PresenceLightService.sync(this);
        if(appliedScale!=device.getInt("scale",100)){recreate();return;}
        String address=getPreferences(MODE_PRIVATE).getString("dashboard_url","");
        long requested=getPreferences(MODE_PRIVATE).getLong("reload",0);
        if(!dashboard.equals(address)||requested!=reload){clearHistory=!dashboard.equals(address);dashboard=address;reload=requested;loadDashboard();}
        visible = true; generation++; lastCpu = null; ticker.post(sample);
        ambient.start();panel.resume();if(retryNeeded)ticker.postDelayed(retryPage,1000);
        if (web != null) { web.onResume(); web.resumeTimers(); }
    }
    @Override protected void onPause() {
        if (web != null) rememberPage(web.getUrl());
        visible = false; generation++; ticker.removeCallbacks(sample);
        ambient.stop();panel.pause();ticker.removeCallbacks(retryPage);
        if (web != null) { web.onPause(); web.pauseTimers(); CookieManager.getInstance().flush(); }
        super.onPause();
    }
    @Override protected void onDestroy() {
        device.unregisterOnSharedPreferenceChangeListener(deviceListener);
        unregisterReceiver(network);
        ticker.removeCallbacks(sample); worker.shutdownNow();
        notice.clear();
        if (web != null) { body.removeView(web); web.destroy(); web = null; }
        super.onDestroy();
    }
}
