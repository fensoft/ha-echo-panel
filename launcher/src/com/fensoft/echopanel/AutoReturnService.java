package com.fensoft.echopanel;
import android.app.*;
import android.content.*;
import android.os.*;

/** Local timer, independent of broker reconnects; never wakes or unlocks the screen. */
public final class AutoReturnService extends Service {
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final AutoReturnPolicy policy=new AutoReturnPolicy();
 private SharedPreferences prefs;
 public static void sync(Context c){
  Intent intent=new Intent(c,AutoReturnService.class);
  if(c.getSharedPreferences("device",0).getBoolean("auto_return",false))c.startService(intent);
  else c.stopService(intent);
 }
 private final Runnable tick=new Runnable(){public void run(){
  if(!prefs.getBoolean("auto_return",false)){stopSelf();return;}
  PowerManager power=(PowerManager)getSystemService(POWER_SERVICE);
  KeyguardManager keyguard=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);
  boolean usable=power!=null&&power.isInteractive()&&keyguard!=null&&!keyguard.isKeyguardLocked();
  boolean visible=((PanelApplication)getApplication()).isVisible();
  if(policy.update(true,usable,visible,SystemClock.elapsedRealtime())){
   // Recheck the preference immediately before the side effect.
   if(prefs.getBoolean("auto_return",false))try{
    startActivity(new Intent(AutoReturnService.this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));
   }catch(RuntimeException ignored){}
  }
  timer.postDelayed(this,250);
 }};
 @Override public void onCreate(){super.onCreate();prefs=getSharedPreferences("device",0);timer.post(tick);}
 @Override public int onStartCommand(Intent intent,int flags,int startId){return START_STICKY;}
 @Override public IBinder onBind(Intent intent){return null;}
 @Override public void onDestroy(){timer.removeCallbacks(tick);super.onDestroy();}
}
