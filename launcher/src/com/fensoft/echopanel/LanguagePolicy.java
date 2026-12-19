package com.fensoft.echopanel;
/** Locale selection independent of Android; unsupported system locales use English. */
public final class LanguagePolicy {
 private LanguagePolicy() {}
 public static boolean valid(String value){return "system".equals(value)||"fr".equals(value)||"en".equals(value);}
 public static String resolve(String preference,String systemLanguage){
  if("fr".equals(preference)||"en".equals(preference))return preference;
  return "fr".equals(systemLanguage)?"fr":"en";
 }
}
