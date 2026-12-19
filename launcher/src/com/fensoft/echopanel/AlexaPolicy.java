package com.fensoft.echopanel;
/** Limits shared by UI and MQTT. No Android dependencies. */
public final class AlexaPolicy {
 private AlexaPolicy(){}
 public static String command(String value){
  if(value==null||value.length()>500)return null;
  for(int i=0;i<value.length();i++)if(Character.isISOControl(value.charAt(i))&&!Character.isWhitespace(value.charAt(i)))return null;
  value=value.trim();return value.isEmpty()?null:value;
 }
 public static String mqtt(String key,String value,boolean retained){
  if(retained)return null;
  if("alexa_command".equals(key))return command(value);
  if("alexa_stop".equals(key)&&"PRESS".equals(value))return "Stop";
  return null;
 }
 public static final class Request {
  private long generation,deadline;private String state="idle";
  public synchronized long begin(long now){deadline=now+30000;state="sending";return ++generation;}
  public synchronized boolean finish(long id,String result){if(id!=generation||!state.equals("sending"))return false;state=result;return true;}
  public synchronized boolean expire(long now){if(state.equals("sending")&&now>=deadline){state="timeout";return true;}return false;}
  public synchronized String state(){return state;}
  public synchronized void cancel(){generation++;if(state.equals("sending"))state="cancelled";}
 }
 /** At most one poll; old timeout/callback cannot finish a newer poll. */
 public static final class Pending {
  private long generation;private boolean active;
  public long begin(){if(active)return 0;active=true;return ++generation;}
  public boolean end(long id){if(!active||id!=generation)return false;active=false;return true;}
  public void invalidate(){generation++;active=false;}
  public boolean active(){return active;}
 }
}
