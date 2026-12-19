package com.fensoft.echopanel;
import android.content.*;
import android.os.*;
import org.json.*;
import java.util.Iterator;
public final class PanelMqtt {
 public interface Sender{void send(String topic,String payload)throws Exception;}
 private final Context c;private final String base,id;private final Sender sender;private final SharedPreferences p;
 public PanelMqtt(Context context,String topic,String identity,Sender s){c=context;base=topic;id=identity;sender=s;p=c.getSharedPreferences("device",0);}
 private void config(String domain,String key,JSONObject o,JSONObject device)throws Exception{
  o.put("unique_id",id+"_"+key).put("device",device);
  if(!o.has("availability"))o.put("availability_topic",base+"/availability");
  sender.send("homeassistant/"+domain+"/"+id+"/"+key+"/config",o.toString());
 }
 public void discovery(JSONObject device)throws Exception{
  config("number","brightness",new JSONObject().put("name","Consigne de luminosité").put("command_topic",base+"/brightness/set").put("state_topic",base+"/brightness/state").put("min",1).put("max",100).put("unit_of_measurement","%").put("mode","slider"),device);
  config("switch","screen",new JSONObject().put("name","Écran").put("command_topic",base+"/screen/set").put("state_topic",base+"/screen/state").put("icon","mdi:monitor"),device);
  config("switch","auto_return",new JSONObject().put("name","Retour automatique à Echo Panel (15 s)").put("command_topic",base+"/auto_return/set").put("state_topic",base+"/auto_return/state").put("payload_on","ON").put("payload_off","OFF").put("retain",false).put("icon","mdi:home-clock").put("entity_category","config"),device);
  config("switch","night",new JSONObject().put("name","Diminution nocturne").put("command_topic",base+"/night/set").put("state_topic",base+"/night/state").put("icon","mdi:weather-night"),device);
  config("switch","presence_auto",new JSONObject().put("name","Luminosité auto — absence (5 min)").put("command_topic",base+"/presence_auto/set").put("state_topic",base+"/presence_auto/state").put("payload_on","ON").put("payload_off","OFF").put("retain",false).put("icon","mdi:brightness-auto"),device);
  config("button","screensaver",new JSONObject().put("name","Économiseur").put("command_topic",base+"/screensaver/set").put("icon","mdi:clock-outline"),device);
  config("text","page",new JSONObject().put("name","Page du tableau de bord").put("command_topic",base+"/page/set").put("state_topic",base+"/page/state").put("max",255),device);
  String[] keys={"reload","home","alexa","restart"};String[] names={"Recharger le tableau de bord","Afficher le tableau de bord","Accueil Alexa","Redémarrer le lanceur"};
  for(int n=0;n<keys.length;n++)config("button",keys[n],new JSONObject().put("name",names[n]).put("command_topic",base+"/"+keys[n]+"/set").put("entity_category","config"),device);
  String[] metrics={"uptime","storage","wifi","temperature"};String[] labels={"Durée de fonctionnement","Stockage disponible","Signal Wi-Fi","Température CPU"};String[] units={"s","MiB","dBm","\u00B0C"};
  for(int n=0;n<metrics.length;n++){
   JSONObject o=new JSONObject().put("name",labels[n]).put("state_topic",base+"/diagnostics").put("value_template","{{ value_json."+metrics[n]+" | default(none) }}")
    .put("unit_of_measurement",units[n]).put("entity_category","diagnostic").put("state_class","measurement").put("expire_after",45);
   if(n==3)o.put("device_class","temperature");
   config("sensor",metrics[n],o,device);
  }
  String[] panelKeys={"illuminance","effective_brightness","panel_mode","version"};
  String[] panelNames={"Luminosité ambiante","Luminosité effective de l’écran","État du panneau","Version installée"};
  for(int n=0;n<panelKeys.length;n++){
   JSONObject o=new JSONObject().put("name",panelNames[n]).put("state_topic",base+"/panel").put("value_template","{{ value_json."+panelKeys[n]+" }}").put("expire_after",45);
   if(n<2)o.put("unit_of_measurement",n==0?"lx":"%").put("state_class","measurement");
   if(n==0)o.put("device_class","illuminance");
   config("sensor",panelKeys[n],o,device);
  }
  config("binary_sensor","screensaver_active",new JSONObject().put("name","Économiseur actif").put("state_topic",base+"/panel").put("value_template","{{ value_json.screensaver }}").put("payload_on","ON").put("payload_off","OFF").put("expire_after",45),device);
  String[] humanKeys={"connection","mode","result","confidence","error","age","events","event_ms","source_ms","utc_ms"};
  String[] humanNames={"HDS connexion","HDS mode","HDS dernier résultat","HDS confiance brute","HDS erreur","HDS âge du dernier événement","HDS événements reçus","HDS horodatage événement brut","HDS horodatage source brut","HDS horodatage UTC brut"};
  for(int n=0;n<humanKeys.length;n++){
   JSONObject o=new JSONObject().put("name",humanNames[n]).put("state_topic",base+"/human").put("value_template","{{ value_json."+humanKeys[n]+" }}").put("entity_category","diagnostic").put("expire_after",45);
   if(n==5)o.put("unit_of_measurement","s");
   if(n>=7)o.put("unit_of_measurement","ms").put("enabled_by_default",false);
   config("sensor","human_"+humanKeys[n],o,device);
  }
  config("binary_sensor","human_service",new JSONObject().put("name","Service HDS actif").put("state_topic",base+"/human").put("value_template","{{ value_json.service_active }}").put("payload_on","ON").put("payload_off","OFF").put("entity_category","diagnostic").put("expire_after",45),device);
  org.json.JSONArray availability=new org.json.JSONArray().put(new JSONObject().put("topic",base+"/availability"))
   .put(new JSONObject().put("topic",base+"/human").put("value_template","{{ 'online' if value_json.presence in ['ON','OFF'] else 'offline' }}"));
  config("binary_sensor","human_presence",new JSONObject().put("name","Présence humaine").put("device_class","occupancy").put("state_topic",base+"/human").put("value_template","{{ value_json.presence }}").put("json_attributes_topic",base+"/human").put("availability",availability).put("availability_mode","all").put("payload_on","ON").put("payload_off","OFF").put("expire_after",45),device);
  config("sensor","command_result",new JSONObject().put("name","Dernière commande").put("state_topic",base+"/command_result").put("entity_category","diagnostic"),device);
  config("sensor","presence_light",new JSONObject().put("name","Luminosité auto par présence").put("state_topic",base+"/panel").put("value_template","{{ value_json.presence_light }}").put("expire_after",45),device);
  config("sensor","dark_lux_min",new JSONObject().put("name","Seuil d’obscurité appris").put("state_topic",base+"/panel").put("value_template","{{ value_json.dark_lux_min }}").put("unit_of_measurement","lx").put("entity_category","diagnostic").put("expire_after",45),device);
 }
 public boolean command(String topic,String text,boolean retained){
  if(!topic.startsWith(base+"/")||!topic.endsWith("/set"))return false;
  String key=topic.substring(base.length()+1,topic.length()-4);
  if(!java.util.Arrays.asList("brightness","screen","page","reload","home","alexa","restart","night","screensaver","notify","weather","presence_auto","auto_return").contains(key))return false;
  if(retained)return true;
  new Handler(Looper.getMainLooper()).post(()->{
   try{
    if(key.equals("notify")){PanelCommands.launch(c,"notify",PanelNotice.validate(text).toString());}
    else if(key.equals("weather")){p.edit().putString("weather_text",ComfortPolicy.text(text,160)).putLong("weather_time",System.currentTimeMillis()).apply();}
    else if(key.equals("brightness"))p.edit().putInt("brightness",PanelPolicy.integer(text,1,100)).apply();
    else if(key.equals("night")){Boolean value=DeviceOptions.kiosk(text);if(value==null)throw new IllegalArgumentException("Valeur attendue : ON ou OFF");p.edit().putBoolean("night",value).apply();}
    else if(key.equals("presence_auto")){Boolean value=DeviceOptions.kiosk(text);if(value==null)throw new IllegalArgumentException("Valeur attendue : ON ou OFF");p.edit().putBoolean("presence_auto",value).apply();PresenceLightService.sync(c);}
    else if(key.equals("auto_return")){Boolean value=DeviceOptions.kiosk(text);if(value==null)throw new IllegalArgumentException("Valeur attendue : ON ou OFF");p.edit().putBoolean("auto_return",value).apply();AutoReturnService.sync(c);}
    else if(key.equals("screen")){Boolean value=DeviceOptions.kiosk(text);if(value==null)throw new IllegalArgumentException("Valeur attendue : ON ou OFF");PanelCommands.screen(c,value);}
    else if(key.equals("page")){
     String target=PanelPolicy.navigation(c.getSharedPreferences("MainActivity",0).getString("dashboard_url",""),text);
     PanelCommands.launch(c,"navigate",target);
    }else{if(!"PRESS".equals(text))throw new IllegalArgumentException("Valeur attendue : PRESS");PanelCommands.launch(c,key,"");}
    p.edit().putString("command_result",key+": OK").apply();
   }catch(Exception e){p.edit().putString("command_result",key+": "+(e instanceof IllegalArgumentException||e instanceof IllegalStateException?e.getMessage():"indisponible")).apply();}
  });return true;
 }
 public void state()throws Exception{
  sender.send(base+"/brightness/state",String.valueOf(p.getInt("brightness",100)));
  sender.send(base+"/night/state",p.getBoolean("night",false)?"ON":"OFF");
  sender.send(base+"/presence_auto/state",p.getBoolean("presence_auto",false)?"ON":"OFF");
  sender.send(base+"/auto_return/state",p.getBoolean("auto_return",false)?"ON":"OFF");
  sender.send(base+"/screen/state",((PowerManager)c.getSystemService(Context.POWER_SERVICE)).isInteractive()?"ON":"OFF");
  SharedPreferences dashboard=c.getSharedPreferences("MainActivity",0);
  String page=dashboard.getString("last_page",dashboard.getString("dashboard_url",""));
  // Only expose the route, not query strings that might contain credentials/tokens.
  try{page=new java.net.URI(page).getPath();}catch(Exception e){page="";}
  sender.send(base+"/page/state",page==null?"":page);
  Float lux=AmbientLight.value();
  JSONObject panel=new JSONObject().put("illuminance",lux==null?JSONObject.NULL:lux)
   .put("presence_light",PresenceLightService.state).put("dark_lux_min",p.getFloat("presence_lux_min",3))
   .put("effective_brightness",PanelScreen.foreground?PanelScreen.effectiveBrightness:JSONObject.NULL)
   .put("panel_mode",PanelScreen.foreground?(PanelScreen.screensaver?"screensaver":"dashboard"):"background")
   .put("screensaver",PanelScreen.screensaver?"ON":"OFF")
   .put("version",c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName);
  sender.send(base+"/panel",panel.toString());
  sender.send(base+"/diagnostics",PanelDiagnostics.read(c).toString());
  sender.send(base+"/command_result",p.getString("command_result","Prêt"));
 }
}
