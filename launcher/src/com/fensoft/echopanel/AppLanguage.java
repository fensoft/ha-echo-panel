package com.fensoft.echopanel;
import android.content.Context;
import android.content.res.Resources;
import java.util.Locale;
public final class AppLanguage {
 private AppLanguage() {}
 public static String selected(Context c){return c.getSharedPreferences("device",0).getString("language","en");}
 public static String effective(Context c){
  return LanguagePolicy.resolve(selected(c),Resources.getSystem().getConfiguration().getLocales().get(0).getLanguage());
 }
 public static Locale locale(Context c){return Locale.forLanguageTag(effective(c));}
}
