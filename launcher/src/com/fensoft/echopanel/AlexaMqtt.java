package com.fensoft.echopanel;
import org.json.JSONObject;
/** Separate namespace: existing alexa/set continues to open Amazon Home. */
public final class AlexaMqtt {
 public interface Actions{void send(String command);void listen();JSONObject snapshot();}
 public interface Sender{void send(String topic,String payload)throws Exception;}
 private final Actions controller;private final String base,id;private final Sender sender;
 public AlexaMqtt(Actions c,String base,String id,Sender sender){controller=c;this.base=base;this.id=id;this.sender=sender;}
 public boolean command(String topic,String payload,boolean retained){
  String key=null;for(String candidate:new String[]{"alexa_command","alexa_stop","alexa_listen"})if(topic.equals(base+"/"+candidate+"/set"))key=candidate;
  if(key==null)return false;if(retained)return true;
  if(key.equals("alexa_listen")){if("PRESS".equals(payload))controller.listen();}
  else{String text=AlexaPolicy.mqtt(key,payload,false);if(text!=null)controller.send(text);}
  return true;
 }
 private void config(String domain,String key,JSONObject o,JSONObject device)throws Exception{
  o.put("unique_id",id+"_"+key).put("device",device).put("availability_topic",base+"/availability");
  sender.send("homeassistant/"+domain+"/"+id+"/"+key+"/config",o.toString());
 }
 public void discovery(JSONObject device)throws Exception{
  sender.send("homeassistant/sensor/"+id+"/alexa_processing/config","");
  config("text","alexa_command",new JSONObject().put("name","Commande Alexa").put("command_topic",base+"/alexa_command/set").put("min",1).put("max",500).put("retain",false),device);
  for(String key:new String[]{"stop","listen"})config("button","alexa_"+key,new JSONObject().put("name",key.equals("stop")?"Alexa Stop":"Alexa Écouter").put("command_topic",base+"/alexa_"+key+"/set").put("payload_press","PRESS").put("retain",false),device);
  String[] keys={"connection","command","listen","speech"};String[] names={"Connexion Alexa","Résultat commande Alexa","Écoute Alexa depuis Echo Panel","Voix Alexa"};
  for(int i=0;i<keys.length;i++)config("sensor","alexa_"+keys[i],new JSONObject().put("name",names[i]).put("state_topic",base+"/alexa/state").put("value_template","{{ value_json."+keys[i]+" }}").put("expire_after",30),device);
 }
 public void state()throws Exception{sender.send(base+"/alexa/state",controller.snapshot().toString());}
}
