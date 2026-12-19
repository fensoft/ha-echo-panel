package com.fensoft.echopanel;
import android.app.Service;
import android.content.*;
import android.os.*;
/** Opt-in screen automation independent of MQTT. Owns only the sleep it requests. */
public final class PresenceLightService extends Service {
 public static volatile boolean dimmed;
 public static volatile String state="disabled";
 public static volatile float minimum=3;
 private static PresenceLightService current;
 private final Handler timer=new Handler(Looper.getMainLooper());
 private android.content.SharedPreferences prefs;private AmbientLight light;private HumanDetection human;
 private PowerManager power;private PowerManager.WakeLock monitor;
 private PresenceLightPolicy policy;private final PresenceLightPolicy.ScreenOwner owner=new PresenceLightPolicy.ScreenOwner();private long retrySleep,lastLightRefresh;
 public static void sync(Context c){c.startService(new Intent(c,PresenceLightService.class));}
 public static void interaction(){PresenceLightService s=current;if(s!=null)s.timer.post(()->{s.policy.touch();dimmed=false;});}
 public static void manualScreen(){PresenceLightService s=current;if(s!=null){s.owner.manual();s.releaseMonitor();s.policy.touch();dimmed=false;}}
 private final BroadcastReceiver screen=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
  if(Intent.ACTION_SCREEN_ON.equals(i.getAction())&&owner.screenOn(SystemClock.elapsedRealtime())){manualScreen();}
 }};
 private final android.content.SharedPreferences.OnSharedPreferenceChangeListener changed=(p,key)->{
  if("presence_auto".equals(key)&&!p.getBoolean(key,false))stopSelf();
  if("presence_lux_min".equals(key)&&p.getFloat(key,3)!=policy.minimum())policy=new PresenceLightPolicy(p.getFloat(key,3));
 };
 private final Runnable tick=new Runnable(){public void run(){
  if(!prefs.getBoolean("presence_auto",false)){stopSelf();return;}
  try{
   long now=SystemClock.elapsedRealtime();String presence=human.presence();
   boolean interactive=power.isInteractive();
   if(now-lastLightRefresh>=15000){light.refresh();lastLightRefresh=now;}
   PresenceLightPolicy.Mode mode=policy.update(now,true,(PanelScreen.foreground&&interactive)||owner.owns()||owner.waking(now),presence,light.freshValue(now));
   minimum=policy.minimum();if(prefs.getFloat("presence_lux_min",3)!=minimum)prefs.edit().putFloat("presence_lux_min",minimum).apply();
   dimmed=mode!=PresenceLightPolicy.Mode.NORMAL;
   if(owner.owns()&&mode!=PresenceLightPolicy.Mode.SLEEP)wake();
   state=mode==PresenceLightPolicy.Mode.NORMAL?("unknown".equals(presence)?"presence_unknown":"normal"):"dimmed";
   if(mode==PresenceLightPolicy.Mode.SLEEP){
    if(owner.owns())state="sleeping";
    else if(!PanelCommands.canSleep(PresenceLightService.this))state="dimmed_admin_required";
    else if(now>=retrySleep&&interactive&&PanelScreen.foreground){
     owner.sleep();holdMonitor();
     try{PanelCommands.automaticScreen(PresenceLightService.this,false);state="sleeping";}
     catch(RuntimeException e){owner.manual();releaseMonitor();retrySleep=now+60000;state="dimmed_sleep_error";}
    }
   }
   if(owner.owns())holdMonitor();
  }catch(RuntimeException e){dimmed=false;state="error";policy.touch();wake();}
  timer.postDelayed(this,1000);
 }};
 @Override public void onCreate(){super.onCreate();current=this;prefs=getSharedPreferences("device",0);
  policy=new PresenceLightPolicy(prefs.getFloat("presence_lux_min",3));minimum=policy.minimum();
  power=(PowerManager)getSystemService(POWER_SERVICE);monitor=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"EchoApps:presenceMonitor");monitor.setReferenceCounted(false);
  // Old ownership cannot prove who last switched the screen off after process death.
  prefs.edit().remove("presence_owned_sleep").apply();
  light=new AmbientLight(this);human=new HumanDetection(this);
  if(prefs.getBoolean("presence_auto",false)){light.start();human.start();}
  prefs.registerOnSharedPreferenceChangeListener(changed);registerReceiver(screen,new IntentFilter(Intent.ACTION_SCREEN_ON));
 }
 @Override public int onStartCommand(Intent intent,int flags,int id){timer.removeCallbacks(tick);timer.post(tick);return START_STICKY;}
 @Override public IBinder onBind(Intent intent){return null;}
 private void holdMonitor(){monitor.acquire(120000);}
 private void releaseMonitor(){if(monitor.isHeld())monitor.release();}
 private void wake(){if(owner.owns()){owner.wake(SystemClock.elapsedRealtime());PanelCommands.automaticScreen(this,true);}releaseMonitor();}
 @Override public void onDestroy(){timer.removeCallbacksAndMessages(null);prefs.unregisterOnSharedPreferenceChangeListener(changed);unregisterReceiver(screen);
  try{wake();}catch(RuntimeException ignored){}light.stop();human.stop();dimmed=false;state="disabled";current=null;super.onDestroy();
 }
}
