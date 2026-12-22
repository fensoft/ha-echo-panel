package com.fensoft.echopanel;
public final class DeviceOptions {
 public static String broker(String host, int port, boolean tls) {
  host=host.trim();
  try {
   java.net.URI u=new java.net.URI((tls?"ssl":"tcp")+"://"+host+":"+port);
   if(host.isEmpty() || u.getHost()==null || u.getUserInfo()!=null || !u.getPath().isEmpty()
      || u.getQuery()!=null || u.getFragment()!=null || port<1 || port>65535) throw new Exception();
   return u.toString();
  } catch(Exception e) { throw new IllegalArgumentException("Saisissez le serveur MQTT et un port entre 1 et 65535 (sans préfixe URL)."); }
 }
 private static Boolean switchValue(String command) { return "ON".equals(command)?Boolean.TRUE:"OFF".equals(command)?Boolean.FALSE:null; }
 public static Boolean kiosk(String command) { return switchValue(command); }
 public static Boolean webDebug(String command,boolean retained) { return retained ? null : switchValue(command); }
 public static int scale(int value) { return value==125 || value==150 || value==175 ? value:100; }
 public static String shutter(String policy) {
  java.util.regex.Matcher m=java.util.regex.Pattern.compile("\\bmCameraLensCoverState=(-?\\d+)\\b").matcher(policy);
  if(!m.find())return "unknown";
  return "0".equals(m.group(1))?"OPEN":"1".equals(m.group(1))?"CLOSED":"unknown";
 }
 public static int volume(String command,int max) {
  double percent=Double.parseDouble(command);
  if(Double.isNaN(percent)||Double.isInfinite(percent)||percent<0||percent>100||max<1)throw new IllegalArgumentException("Le volume doit être compris entre 0 et 100");
  return (int)Math.round(percent*max/100d);
 }
}
