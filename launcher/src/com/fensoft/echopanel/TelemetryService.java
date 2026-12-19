package com.fensoft.echopanel;
import android.app.*;
import android.content.*;
import android.os.*;
import android.media.AudioManager;

import org.json.JSONObject;
import org.eclipse.paho.client.mqttv3.*;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import java.io.*;
import java.util.UUID;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;

public final class TelemetryService extends Service {
 private final ScheduledExecutorService io=Executors.newSingleThreadScheduledExecutor();
 private SharedPreferences prefs;
 private MqttClient client;
 private String base, id;
 private long[] lastCpu;
 private String config="";
 private volatile boolean stopping;
 private long retryAt;
 private int retrySeconds=5;
 private AudioManager audio;
 private PanelMqtt panel;
 private AmbientLight ambient;
 private HumanDetection human;
 private AlexaController alexa;
 private AlexaMqtt alexaMqtt;
 private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,key)->{
  if("kiosk".equals(key)) io.execute(()->{try {if(client!=null && client.isConnected()) publish("kiosk/state",p.getBoolean("kiosk",false)?"ON":"OFF");}catch(Exception ignored){}});
 };
 @Override public void onCreate() {
  super.onCreate(); prefs=getSharedPreferences("device",0);
  audio=(AudioManager)getSystemService(AUDIO_SERVICE);
  ambient=new AmbientLight(this);ambient.start();
  human=new HumanDetection(this);human.start();
  id=prefs.getString("id","");
  if(id.isEmpty()){id="echo_"+UUID.randomUUID().toString().replace("-","");prefs.edit().putString("id",id).apply();}
  base="echoapps/"+id;
  alexa=AlexaController.get(this);alexa.acquire();
  alexaMqtt=new AlexaMqtt(alexa,base,id,(topic,payload)->client.publish(topic,payload.getBytes(StandardCharsets.UTF_8),1,true));
  panel=new PanelMqtt(this,base,id,(topic,payload)->client.publish(topic,payload.getBytes(StandardCharsets.UTF_8),1,true));
  prefs.registerOnSharedPreferenceChangeListener(listener);
  io.scheduleWithFixedDelay(()->tick(),0,5,TimeUnit.SECONDS);
 }
 @Override public int onStartCommand(Intent intent,int flags,int startId){return START_STICKY;}
 @Override public IBinder onBind(Intent intent){return null;}
 private void status(String value){prefs.edit().putString("mqtt_status",value).apply();}
 private void tick(){
  if(stopping)return;
  if(!prefs.getBoolean("mqtt_enabled",false)){close();status("Désactivé");stopSelf();return;}
  try {
   String host=prefs.getString("host",""); int port=prefs.getInt("port",1883);
   String uri=DeviceOptions.broker(host,port,prefs.getBoolean("tls",false));
   String username=prefs.getString("username",""), password=prefs.getString("password","");
   String next=uri+"\n"+username+"\n"+password;
   if(!next.equals(config)){close();config=next;retryAt=0;retrySeconds=5;}
   if(client==null || !client.isConnected()){
    if(System.currentTimeMillis()<retryAt)return;
    close(); status("Connexion en cours");
    client=new MqttClient(uri,id,new MemoryPersistence()); client.setTimeToWait(8000);
    client.setCallback(new MqttCallback(){
     public void connectionLost(Throwable cause){status("Déconnecté ; nouvelle tentative");}
     public void deliveryComplete(IMqttDeliveryToken token){}
     public void messageArrived(String topic,MqttMessage message){
      if(message.getPayload().length>4096)return;
      if(alexaMqtt.command(topic,new String(message.getPayload(),StandardCharsets.UTF_8),message.isRetained()))return;
      if(panel.command(topic,new String(message.getPayload(),StandardCharsets.UTF_8),message.isRetained()))return;
      if(topic.equals(base+"/volume/set")){
       // Do not replay a stale retained volume command after reconnect.
       if(message.isRetained())return;
       String command=new String(message.getPayload(),StandardCharsets.UTF_8);
       io.execute(()->{try{
        int level=DeviceOptions.volume(command,audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        audio.setStreamVolume(AudioManager.STREAM_MUSIC,level,0);
        publishVolume();
       }catch(Exception ignored){}});
      } else if(topic.equals(base+"/kiosk/set")){
       if(message.isRetained())return;
       Boolean value=DeviceOptions.kiosk(new String(message.getPayload(),StandardCharsets.UTF_8));
       if(value!=null)prefs.edit().putBoolean("kiosk",value).commit();
      } else if(topic.equals("homeassistant/status") && "online".equals(new String(message.getPayload(),StandardCharsets.UTF_8))){
       io.execute(()->{try{discovery();}catch(Exception ignored){}});
      }
     }
    });
    MqttConnectOptions options=new MqttConnectOptions(); options.setCleanSession(true);
    options.setConnectionTimeout(8); options.setKeepAliveInterval(30);
    options.setHttpsHostnameVerificationEnabled(true);
    if(!username.isEmpty())options.setUserName(username);
    if(!password.isEmpty())options.setPassword(password.toCharArray());
    options.setWill(base+"/availability","offline".getBytes(StandardCharsets.UTF_8),1,true);
    client.connect(options); client.subscribe(base+"/+/set",1); client.subscribe("homeassistant/status",1);
    discovery(); retrySeconds=5; lastCpu=null;
   }
   long[] cpu=null;
   try(BufferedReader r=new BufferedReader(new FileReader("/proc/stat"))){cpu=SystemUsage.parseCpu(r.readLine());}
   catch(IOException | RuntimeException ignored){}
   int percent=SystemUsage.cpuPercent(lastCpu,cpu);lastCpu=cpu;
   ActivityManager.MemoryInfo memory=new ActivityManager.MemoryInfo();
   ((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(memory);
   JSONObject state=new JSONObject();
   state.put("cpu",percent>=0 ? percent : JSONObject.NULL);
   state.put("ram",SystemUsage.ramPercent(memory.totalMem,memory.availMem));
   publish("state",state.toString());
   publishVolume();
   publish("shutter/state",readShutter());
   panel.state();
   alexaMqtt.state();
   publish("human",human.snapshot().toString());
   status("Connecté");
  }catch(Exception e){close();status("Échec de connexion ("+e.getClass().getSimpleName()+"); vérifiez le serveur, les identifiants et TLS");retryAt=System.currentTimeMillis()+retrySeconds*1000L;retrySeconds=Math.min(60,retrySeconds*2);}
 }
 private void discovery()throws Exception{
  JSONObject device=new JSONObject().put("identifiers",new org.json.JSONArray().put(id))
    .put("name","Echo Show").put("manufacturer","Local").put("model","Echo Panel").put("sw_version",getPackageManager().getPackageInfo(getPackageName(),0).versionName);
  panel.discovery(device);
  alexaMqtt.discovery(device);
  for(String kind:new String[]{"cpu","ram","kiosk"}){
   JSONObject item=new JSONObject().put("name",kind.equals("kiosk")?"Mode kiosque":kind.toUpperCase()+" utilisé")
    .put("unique_id",id+"_"+kind).put("device",device).put("availability_topic",base+"/availability");
   if(kind.equals("kiosk"))item.put("command_topic",base+"/kiosk/set").put("state_topic",base+"/kiosk/state").put("icon","mdi:fullscreen");
   else item.put("state_topic",base+"/state").put("value_template","{{ value_json."+kind+" }}")
    .put("unit_of_measurement","%").put("state_class","measurement").put("expire_after",30).put("entity_category","diagnostic");
   client.publish("homeassistant/"+(kind.equals("kiosk")?"switch":"sensor")+"/"+id+"/"+kind+"/config",item.toString().getBytes(StandardCharsets.UTF_8),1,true);
  }
  JSONObject volume=new JSONObject().put("name","Volume multimédia").put("unique_id",id+"_volume").put("device",device)
    .put("availability_topic",base+"/availability").put("command_topic",base+"/volume/set").put("state_topic",base+"/volume/state")
    .put("min",0).put("max",100).put("step",1).put("mode","slider").put("unit_of_measurement","%").put("icon","mdi:volume-high");
  client.publish("homeassistant/number/"+id+"/volume/config",volume.toString().getBytes(StandardCharsets.UTF_8),1,true);
  // Retire the earlier sensor: camera availability is not shutter position.
  client.publish("homeassistant/sensor/"+id+"/camera/config",new byte[0],1,true);
  client.publish(base+"/camera/state",new byte[0],1,true);
  JSONObject shutter=new JSONObject().put("name","Volet caméra").put("unique_id",id+"_shutter").put("device",device)
    .put("availability_topic",base+"/availability").put("state_topic",base+"/shutter/state")
    .put("device_class","opening").put("payload_on","OPEN").put("payload_off","CLOSED")
    .put("expire_after",30).put("icon","mdi:camera-lock");
  client.publish("homeassistant/binary_sensor/"+id+"/shutter/config",shutter.toString().getBytes(StandardCharsets.UTF_8),1,true);
  publish("kiosk/state",prefs.getBoolean("kiosk",false)?"ON":"OFF");publish("availability","online");
 }
 private String readShutter(){
  java.lang.Process process=null;
  try{
   process=new ProcessBuilder("/system/bin/dumpsys","-t","1","window","policy").redirectErrorStream(true).start();
   try(BufferedReader reader=new BufferedReader(new InputStreamReader(process.getInputStream(),StandardCharsets.UTF_8))){
    String line;int length=0;
    while((line=reader.readLine())!=null && (length+=line.length())<65536){
     if(line.contains("mCameraLensCoverState="))return DeviceOptions.shutter(line);
    }
   }
  }catch(IOException | RuntimeException ignored){}
  finally{if(process!=null)process.destroy();}
  return "unknown";
 }
 private void publishVolume()throws Exception{
  int max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
  int value=audio.getStreamVolume(AudioManager.STREAM_MUSIC);
  if(max>0)publish("volume/state",String.valueOf(Math.round(value*100f/max)));
 }
 private void publish(String topic,String value)throws Exception {client.publish(base+"/"+topic,value.getBytes(StandardCharsets.UTF_8),1,true);}
 private void close(){
  if(client!=null){try{if(client.isConnected()){publish("availability","offline");client.disconnect(1000);}}catch(Exception ignored){}
   try{client.close(true);}catch(Exception ignored){}client=null;}
 }
 @Override public void onDestroy(){stopping=true;alexa.release();ambient.stop();human.stop();prefs.unregisterOnSharedPreferenceChangeListener(listener);io.execute(()->close());io.shutdown();super.onDestroy();}
}
