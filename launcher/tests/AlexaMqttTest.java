import com.fensoft.echopanel.AlexaMqtt;
import org.json.JSONObject;
import java.util.*;
public final class AlexaMqttTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  List<String> actions=new ArrayList<>();Map<String,String> published=new HashMap<>();
  AlexaMqtt bridge=new AlexaMqtt(new AlexaMqtt.Actions(){
   public void send(String s){actions.add(s);}public void listen(){actions.add("LISTEN");}
   public JSONObject snapshot(){return new JSONObject().put("connection","connected");}
  },"echoapps/test","test",(topic,data)->published.put(topic,data));
  check(!bridge.command("echoapps/test/alexa/set","PRESS",false));
  check(!bridge.command("echoapps/other/alexa_command/set","Bonjour",false));
  check(bridge.command("echoapps/test/alexa_command/set","Bonjour",true));check(actions.isEmpty());
  bridge.command("echoapps/test/alexa_listen/set","PRESS",true);check(actions.isEmpty());
  bridge.command("echoapps/test/alexa_stop/set","PRESS",true);check(actions.isEmpty());
  bridge.command("echoapps/test/alexa_command/set","  ",false);check(actions.isEmpty());
  bridge.command("echoapps/test/alexa_listen/set","invalid",false);check(actions.isEmpty());
  bridge.command("echoapps/test/alexa_command/set","Quelle heure est-il ?",false);
  bridge.command("echoapps/test/alexa_stop/set","PRESS",false);
  bridge.command("echoapps/test/alexa_listen/set","PRESS",false);
  check(actions.equals(Arrays.asList("Quelle heure est-il ?","Stop","LISTEN")));
  bridge.discovery(new JSONObject().put("identifiers",new org.json.JSONArray().put("test")));
  check(published.size()==8);
  check("".equals(published.get("homeassistant/sensor/test/alexa_processing/config")));
  for(String topic:published.keySet()){
   if(published.get(topic).isEmpty())continue; // Retained discovery tombstone.
   JSONObject config=new JSONObject(published.get(topic));check(config.getString("availability_topic").equals("echoapps/test/availability"));
   if(config.has("command_topic"))check(!config.getBoolean("retain"));
  }
  check(new JSONObject(published.get("homeassistant/text/test/alexa_command/config")).getInt("max")==500);
  bridge.state();check(new JSONObject(published.get("echoapps/test/alexa/state")).getString("connection").equals("connected"));
  System.out.println("AlexaMqttTest passed: dispatch, retained replay, topic isolation, discovery, state");
 }
}
