import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.concurrent.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;
import org.eclipse.paho.client.mqttv3.*;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

/** Live selected-Echo test; credentials stay in memory, original switch state is restored. */
public final class AutoReturnDeviceTest {
 static final String SERIAL="G091MK08215501W2",PKG="com.fensoft.echopanel";
 static String adb;static Document prefs;
 static String shell(String...cmd)throws Exception{
  String[] args=new String[cmd.length+4];args[0]=adb;args[1]="-s";args[2]=SERIAL;args[3]="shell";System.arraycopy(cmd,0,args,4,cmd.length);
  Process p=new ProcessBuilder(args).redirectErrorStream(true).start();
  String result=new String(p.getInputStream().readAllBytes(),StandardCharsets.UTF_8);
  if(!p.waitFor(20,TimeUnit.SECONDS)||p.exitValue()!=0)throw new IOException("ADB operation failed");return result;
 }
 static String pref(String name,String fallback){NodeList list=prefs.getDocumentElement().getChildNodes();for(int i=0;i<list.getLength();i++)if(list.item(i) instanceof Element){Element e=(Element)list.item(i);if(name.equals(e.getAttribute("name")))return e.hasAttribute("value")?e.getAttribute("value"):e.getTextContent();}return fallback;}
 static String top()throws Exception {String dump=shell("dumpsys","activity","activities"),focused="";for(String line:dump.split("\n")){if(line.contains("mResumedActivity:"))return line;if(line.contains("mFocusedActivity:"))focused=line;}if(focused.isEmpty())throw new IOException("Activity dump unavailable: "+dump.substring(0,Math.min(200,dump.length())));return focused;}
 static void launch(String component)throws Exception{shell("am","start","-n",component);}
 static void check(boolean value,String label){if(!value)throw new AssertionError(label);System.out.println("PASS: "+label);}
 public static void main(String[] args)throws Exception{
  adb=Paths.get("work/tools/platform-tools/adb.exe").toAbsolutePath().toString();
  DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
  prefs=factory.newDocumentBuilder().parse(new ByteArrayInputStream(shell("cat","/data/user/0/"+PKG+"/shared_prefs/device.xml").getBytes(StandardCharsets.UTF_8)));
  if(!"true".equals(pref("mqtt_enabled","false")))throw new IllegalStateException("MQTT must be configured and enabled");
  String base="echoapps/"+pref("id","");String state=base+"/auto_return/state",command=base+"/auto_return/set";
  String discovery="homeassistant/switch/"+pref("id","")+"/auto_return/config";
  ConcurrentHashMap<String,String> received=new ConcurrentHashMap<>();
  MqttClient mqtt=new MqttClient(("true".equals(pref("tls","false"))?"ssl":"tcp")+"://"+pref("host","")+":"+pref("port","1883"),"echo-return-test-"+System.nanoTime(),new MemoryPersistence());
  MqttConnectOptions options=new MqttConnectOptions();options.setConnectionTimeout(8);options.setHttpsHostnameVerificationEnabled(true);
  if(!pref("username","").isEmpty())options.setUserName(pref("username",""));
  if(!pref("password","").isEmpty())options.setPassword(pref("password","").toCharArray());
  mqtt.setTimeToWait(10000);mqtt.setCallback(new MqttCallback(){public void connectionLost(Throwable t){}public void deliveryComplete(IMqttDeliveryToken t){}public void messageArrived(String t,MqttMessage m){received.put(t,new String(m.getPayload(),StandardCharsets.UTF_8));}});
  mqtt.connect(options);mqtt.subscribe(new String[]{state,discovery},new int[]{1,1});
  String original="true".equals(pref("auto_return","false"))?"ON":"OFF";
  try{
   shell("input","keyevent","KEYCODE_WAKEUP");launch(PKG+"/.SettingsActivity");Thread.sleep(1500);
   long until=System.currentTimeMillis()+15000;while(!received.containsKey(discovery)&&System.currentTimeMillis()<until)Thread.sleep(200);
   check(received.getOrDefault(discovery,"").replace("\\/","/").contains(command),"HA switch discovery published");
   mqtt.publish(command,"ON".getBytes(StandardCharsets.UTF_8),1,false);
   until=System.currentTimeMillis()+15000;while(!"ON".equals(received.get(state))&&System.currentTimeMillis()<until)Thread.sleep(200);
   check("ON".equals(received.get(state)),"MQTT ON acknowledged");
   launch("com.amazon.paladin/.app.MMLauncherActivity");Thread.sleep(11000);
   check(top().contains("com.amazon.paladin"),"no early return before 15 seconds: "+top().trim());
   Thread.sleep(7000);check(top().contains(PKG+"/.MainActivity"),"returns to Echo Panel after timeout");
   launch(PKG+"/.SettingsActivity");
   for(int i=0;i<17;i++){Thread.sleep(1000);String activity=top();if(!activity.contains("SettingsActivity"))System.out.println("Settings observation at "+(i+1)+"s: "+activity.trim());}
   String current=top();check(current.contains("SettingsActivity"),"own settings do not trigger auto-return: "+current.trim());
   shell("input","keyevent","KEYCODE_SLEEP");Thread.sleep(17000);
   check(shell("dumpsys","power").contains("mWakefulness=Asleep"),"auto-return does not wake sleeping screen");
   shell("input","keyevent","KEYCODE_WAKEUP");launch(PKG+"/.MainActivity");
   mqtt.publish(command,"OFF".getBytes(StandardCharsets.UTF_8),1,false);
   until=System.currentTimeMillis()+15000;while(!"OFF".equals(received.get(state))&&System.currentTimeMillis()<until)Thread.sleep(200);
   check("OFF".equals(received.get(state)),"MQTT OFF acknowledged");
   launch("com.amazon.paladin/.app.MMLauncherActivity");Thread.sleep(18000);
   check(top().contains("com.amazon.paladin"),"disabled switch leaves other app open");
  }finally{
   mqtt.publish(command,original.getBytes(StandardCharsets.UTF_8),1,false);
   shell("input","keyevent","KEYCODE_WAKEUP");launch(PKG+"/.MainActivity");
   mqtt.disconnect();mqtt.close();System.out.println("Restored original auto-return switch and opened Echo Panel");
  }
 }
}
