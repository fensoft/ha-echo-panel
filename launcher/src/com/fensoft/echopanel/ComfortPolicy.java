package com.fensoft.echopanel;
public final class ComfortPolicy {
 public static int brightness(float lux,int min,int max){
  if(Float.isNaN(lux)||Float.isInfinite(lux)||lux<0)return min;
  double fraction=Math.min(1,Math.log10(1+lux)/Math.log10(501));
  return Math.max(min,Math.min(max,(int)Math.round(min+(max-min)*fraction)));
 }
 public static String text(String value,int max){
  if(value==null)throw new IllegalArgumentException("Texte manquant");
  String clean=value.trim();if(clean.length()>max)throw new IllegalArgumentException("Texte trop long ("+max+" caractères maximum)");return clean;
 }
}
