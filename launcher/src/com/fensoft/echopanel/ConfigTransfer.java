package com.fensoft.echopanel;
import android.app.*;
import android.content.*;
import android.net.Uri;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
public final class ConfigTransfer {
 public static final int EXPORT=41,IMPORT=42;
 private static final String[] BOOL={"kiosk","tls","night","auto_brightness","clock_date","clock_weather","clock_move","presence_auto"};
 private static final String[] INTS={"scale","port","brightness","idle_minutes","night_start","night_end","night_brightness","auto_min","auto_max","clock_size","clock_color"};
 private static final int[] DEFAULTS={100,1883,100,0,22,7,15,10,100,52,0};
 private static final int[] MIN={100,1,1,0,0,0,1,1,1,24,0},MAX={175,65535,100,1440,23,23,100,100,100,72,2};
 public static void choose(Activity a,boolean export){
  Intent i=new Intent(export?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE);
  if(export)i.putExtra(Intent.EXTRA_TITLE,"echo-panel-settings.json");
  try{a.startActivityForResult(i,export?EXPORT:IMPORT);}catch(ActivityNotFoundException e){a.startActivity(new Intent(a,TransferActivity.class).putExtra("export",export));}
 }
 public static String export(Context c)throws JSONException{
  android.content.SharedPreferences p=c.getSharedPreferences("device",0);
  String address=c.getSharedPreferences("MainActivity",0).getString("dashboard_url","");
  try{java.net.URI u=new java.net.URI(address);address=new java.net.URI(u.getScheme(),null,u.getHost(),u.getPort(),u.getPath(),null,null).toString();}catch(Exception e){address="";}
  JSONObject o=new JSONObject().put("format",1).put("dashboard_url",address)
    .put("host",p.getString("host","")).put("language",p.getString("language","en"));
  for(String k:BOOL)o.put(k,p.getBoolean(k,k.equals("clock_date")||k.equals("clock_move")));
  for(int n=0;n<INTS.length;n++)o.put(INTS[n],p.getInt(INTS[n],DEFAULTS[n]));
  return o.toString(2);
 }
 public static JSONObject validate(String text)throws Exception{
  if(text.length()>65536)throw new IllegalArgumentException("Fichier trop volumineux");
  JSONObject o=new JSONObject(text);if(o.getInt("format")!=1)throw new IllegalArgumentException("Format non pris en charge");
  DashboardUrl.normalize(o.getString("dashboard_url"));
  if(!o.has("language"))o.put("language","en");
  if(!(o.get("language") instanceof String)||!LanguagePolicy.valid(o.getString("language")))throw new IllegalArgumentException("Langue non prise en charge");
  for(int n=3;n<BOOL.length;n++)if(!o.has(BOOL[n]))o.put(BOOL[n],BOOL[n].equals("clock_date")||BOOL[n].equals("clock_move"));
  for(int n=7;n<INTS.length;n++)if(!o.has(INTS[n]))o.put(INTS[n],DEFAULTS[n]);
  if(o.getInt("auto_min")>o.getInt("auto_max"))throw new IllegalArgumentException("Minimum supérieur au maximum");
  for(String k:BOOL)if(!(o.get(k) instanceof Boolean))throw new IllegalArgumentException("Valeur invalide : "+k);
  for(int n=0;n<INTS.length;n++){
   Object raw=o.get(INTS[n]);if(!(raw instanceof Integer))throw new IllegalArgumentException("Valeur invalide : "+INTS[n]);
   PanelPolicy.integer(raw.toString(),MIN[n],MAX[n]);
  }
  if(DeviceOptions.scale(o.getInt("scale"))!=o.getInt("scale"))throw new IllegalArgumentException("Taille non prise en charge");
  if(!o.getString("host").isEmpty())DeviceOptions.broker(o.getString("host"),o.getInt("port"),o.getBoolean("tls"));
  return o;
 }
 public static void apply(Context c,JSONObject o)throws Exception{
  // Validate again before any edits; credentials, cookies and identity never import.
  o=validate(o.toString());android.content.SharedPreferences.Editor e=c.getSharedPreferences("device",0).edit();
  for(String k:BOOL)e.putBoolean(k,o.getBoolean(k));for(String k:INTS)e.putInt(k,o.getInt(k));
  e.putString("language",o.getString("language")).putString("host",o.getString("host")).putBoolean("mqtt_enabled",false).remove("username").remove("password").apply();
  c.getSharedPreferences("MainActivity",0).edit().putString("dashboard_url",DashboardUrl.normalize(o.getString("dashboard_url")))
   .remove("last_page").remove("last_page_base").apply();
  PresenceLightService.sync(c);
 }
 public static void result(Activity a,int code,Uri uri){
  new Thread(()->{
   try{
    if(code==EXPORT){try(OutputStream out=a.getContentResolver().openOutputStream(uri,"wt")){out.write(export(a).getBytes(StandardCharsets.UTF_8));}
     a.runOnUiThread(()->notice(a,a.getString(R.string.export_done)));
    }else{
     ByteArrayOutputStream data=new ByteArrayOutputStream();try(InputStream in=a.getContentResolver().openInputStream(uri)){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(data.size()+n>65536)throw new IOException("Fichier trop volumineux");data.write(b,0,n);}}
     final JSONObject imported=validate(new String(data.toByteArray(),StandardCharsets.UTF_8));
     a.runOnUiThread(()->confirm(a,imported));
    }
   }catch(Exception e){a.runOnUiThread(()->notice(a,a.getString(R.string.transfer_error)+UiText.legacy(a,e.getMessage())));}
  },"ConfigTransfer").start();
 }
 public static void confirm(Activity a,JSONObject imported){
  if(a.isFinishing()||a.isDestroyed())return;
  new AlertDialog.Builder(a).setTitle(a.getString(R.string.import_confirm)).setMessage(a.getString(R.string.import_warning))
   .setNegativeButton(a.getString(R.string.cancel),null).setPositiveButton(a.getString(R.string.import_action),(d,w)->{try{apply(a,imported);a.startService(new Intent(a,TelemetryService.class));
    a.startActivity(new Intent(a,SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_NEW_TASK));a.finish();
   }catch(Exception e){notice(a,a.getString(R.string.import_failed)+UiText.legacy(a,e.getMessage()));}}).show();
 }
 public static void notice(Activity a,String text){if(!a.isDestroyed()&&!a.isFinishing())new AlertDialog.Builder(a).setMessage(text).setPositiveButton("OK",null).show();}
}
