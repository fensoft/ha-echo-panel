package com.fensoft.echopanel;
import android.app.*;
import android.os.Bundle;

/** Counts all visible app activities, not just the dashboard. Main-thread only. */
public final class PanelApplication extends Application implements Application.ActivityLifecycleCallbacks {
 private int started;
 public boolean isVisible(){return started>0;}
 @Override public void onCreate(){super.onCreate();registerActivityLifecycleCallbacks(this);}
 @Override public void onActivityStarted(Activity a){started++;AutoReturnService.sync(this);}
 @Override public void onActivityStopped(Activity a){started=Math.max(0,started-1);}
 @Override public void onActivityCreated(Activity a,Bundle b){}
 @Override public void onActivityResumed(Activity a){}
 @Override public void onActivityPaused(Activity a){}
 @Override public void onActivitySaveInstanceState(Activity a,Bundle b){}
 @Override public void onActivityDestroyed(Activity a){}
}
