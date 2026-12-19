package com.fensoft.echopanel;
import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
public class ScaledActivity extends Activity {
 private String appliedLanguage;
 @Override protected void attachBaseContext(Context base) {
  int size=DeviceOptions.scale(base.getSharedPreferences("device",0).getInt("scale",100));
  Configuration config=new Configuration(base.getResources().getConfiguration());
  appliedLanguage=AppLanguage.effective(base);
  config.setLocale(java.util.Locale.forLanguageTag(appliedLanguage));
  config.densityDpi=Math.round(config.densityDpi*size/100f);
  super.attachBaseContext(base.createConfigurationContext(config));
 }
 @Override protected void onResume(){
  super.onResume();
  if(!AppLanguage.effective(this).equals(appliedLanguage))recreate();
 }
}
