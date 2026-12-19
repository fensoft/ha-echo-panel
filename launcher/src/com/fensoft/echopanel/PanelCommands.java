package com.fensoft.echopanel;
import android.app.admin.DevicePolicyManager;
import android.content.*;
import android.os.*;
public final class PanelCommands {
 static final PanelQueue queue=new PanelQueue();
 public static ComponentName admin(Context c){return new ComponentName(c,PanelAdmin.class);}
 public static boolean canSleep(Context c){return ((DevicePolicyManager)c.getSystemService(Context.DEVICE_POLICY_SERVICE)).isAdminActive(admin(c));}
 public static void screen(Context c,boolean on){
  PresenceLightService.manualScreen();automaticScreen(c,on);
 }
 static void automaticScreen(Context c,boolean on){
  if(on){
   PowerManager pm=(PowerManager)c.getSystemService(Context.POWER_SERVICE);
   PowerManager.WakeLock wake=pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK|PowerManager.ACQUIRE_CAUSES_WAKEUP,"EchoApps:remoteWake");
   wake.acquire(2000);
  }else{
   if(!canSleep(c))throw new IllegalStateException("Autorisez l’extinction de l’écran dans Réglages > Outils");
   ((DevicePolicyManager)c.getSystemService(Context.DEVICE_POLICY_SERVICE)).lockNow();
  }
 }
 public static void launch(Context c,String action,String value){
  if("alexa".equals(action)){
   c.startActivity(new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName("com.amazon.paladin","com.amazon.paladin.app.MMLauncherActivity")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return;
  }
  queue.add(action,value);
  c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP));
 }
}
