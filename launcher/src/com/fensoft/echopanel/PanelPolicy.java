package com.fensoft.echopanel;
public final class PanelPolicy {
 public static boolean night(int hour,int start,int end){return start!=end && (start<end?hour>=start&&hour<end:hour>=start||hour<end);}
 public static int integer(String value,int min,int max){int n=Integer.parseInt(value);if(n<min||n>max)throw new IllegalArgumentException("Valeur attendue : "+min+"–"+max);return n;}
 public static String navigation(String base,String requested){
  try{
   String url=new java.net.URI(DashboardUrl.normalize(base)).resolve(requested.trim()).toString();
   if(base.isEmpty()||requested.trim().isEmpty()||!DashboardUrl.resume(base,base,url).equals(url))throw new IllegalArgumentException();
   return DashboardUrl.normalize(url);
  }catch(Exception e){throw new IllegalArgumentException("Choisissez une page sur le serveur Home Assistant configuré.");}
 }
}
