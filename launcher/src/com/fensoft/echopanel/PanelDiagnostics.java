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
   Double temperature=temperature();result.put("temperature",temperature==null?JSONObject.NULL:temperature);
  }catch(Exception ignored){}
  return result;
 }
 private static Double temperature(){
  File[] zones=new File("/sys/class/thermal").listFiles();if(zones==null)return null;
  for(File zone:zones)try{
   if(!"mtktscpu".equals(line(new File(zone,"type"))))continue;
   double value=Double.parseDouble(line(new File(zone,"temp")))/1000d;
   if(value>-30&&value<150)return value;
  }catch(Exception ignored){}
  return null;
 }
 private static String line(File f)throws IOException{try(BufferedReader r=new BufferedReader(new FileReader(f))){return r.readLine();}}
}
