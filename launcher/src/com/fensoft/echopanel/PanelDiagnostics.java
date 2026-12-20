package com.fensoft.echopanel;
import android.content.Context;
import android.net.wifi.*;
import android.os.*;
import java.io.*;
import org.json.JSONObject;
public final class PanelDiagnostics {
 public static JSONObject read(Context c){
  JSONObject result=new JSONObject();
  try{
   result.put("uptime",SystemClock.elapsedRealtime()/1000);
   result.put("storage",new StatFs(c.getFilesDir().getAbsolutePath()).getAvailableBytes()/1048576);
   WifiInfo wifi=((WifiManager)c.getApplicationContext().getSystemService(Context.WIFI_SERVICE)).getConnectionInfo();
   int signal=wifi==null?-127:wifi.getRssi();
   result.put("wifi",signal>-127&&signal<0?signal:JSONObject.NULL);

  }catch(Exception ignored){}
  return result;
 }
 /** Read the actual display backlight without requiring root or changing settings. */
 public static Integer brightness(Context context) {
  PowerManager power=(PowerManager)context.getSystemService(Context.POWER_SERVICE);
  if(power!=null&&!power.isInteractive())return 0;
  java.lang.Process process=null;
  try {
   // Let dumpsys enforce the deadline: timed Process.waitFor is unavailable on API 25.
   process=new ProcessBuilder("/system/bin/dumpsys","-t","2","display").redirectErrorStream(true).start();
   StringBuilder dump=new StringBuilder();
   try(BufferedReader reader=new BufferedReader(new InputStreamReader(process.getInputStream()))){
    String line;
    while((line=reader.readLine())!=null&&dump.length()<65536)dump.append(line).append('\n');
   }
   return SystemUsage.displayBrightness(dump.toString());
  }catch(IOException|RuntimeException e){return null;}
  finally{if(process!=null)process.destroy();}
 }
}
