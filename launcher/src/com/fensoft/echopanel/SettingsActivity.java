package com.fensoft.echopanel;
import android.content.*;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

public final class SettingsActivity extends ScaledActivity {
 private SharedPreferences device, dashboard;
 private LinearLayout panels;
 private EditText url,host,port,username,password;
 private Switch kiosk,enabled,tls;
 private Spinner size,language;
 private static final String[] LANGUAGES={"system","fr","en"};
 private TextView status;
 private Switch presenceAuto;private TextView presenceInfo;
 private EditText brightness,idle,nightStart,nightEnd,nightBrightness;
 private Switch night,autoLight,clockDate,clockWeather,clockMove;
 private EditText autoMin,autoMax,clockSize;private Spinner clockColor;
 private PermissionPage permissionPage;
 private final Button[] categoryButtons=new Button[5];
 private static final int[] PAGE_CATEGORY={0,1,2,1,1,3,3,4};
 private final int[] categoryPages={0,1,2,5,7};
 private LinearLayout subnav;
 private final android.os.Handler timer=new android.os.Handler();
 private final Runnable update=new Runnable(){public void run(){status.setText(getString(R.string.connection_prefix)+UiText.legacy(SettingsActivity.this,device.getString("mqtt_status",getString(R.string.disabled))));presenceInfo.setText(String.format(AppLanguage.locale(SettingsActivity.this),getString(R.string.dark_threshold),device.getFloat("presence_lux_min",3)));timer.postDelayed(this,2000);}};
 @Override public void onCreate(Bundle state){
  super.onCreate(state);setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LOCKED);
  device=getSharedPreferences("device",0);dashboard=getSharedPreferences("MainActivity",0);
  LinearLayout root=column();root.setBackgroundColor(Color.rgb(14,23,30));
  LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
  header.setBackgroundColor(ToolbarStyle.BACKGROUND);header.setPadding(dp(8),dp(4),dp(8),dp(4));
  ToolbarStyle.add(header,getString(R.string.back),ToolbarStyle.BACK,()->finish());TextView title=label(getString(R.string.settings),22);title.setPadding(dp(12),0,0,0);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));ToolbarStyle.add(header,getString(R.string.save),ToolbarStyle.SAVE,()->save());root.addView(header);
  LinearLayout body=new LinearLayout(this);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
  ScrollView sideScroll=new ScrollView(this);sideScroll.setFillViewport(true);
  LinearLayout sidebar=column();sidebar.setPadding(dp(8),dp(12),dp(8),dp(12));sidebar.setBackgroundColor(Color.rgb(20,32,41));
  String[] names={getString(R.string.settings_browser),getString(R.string.display),getString(R.string.settings_connections),getString(R.string.settings_device),getString(R.string.about)};
  for(int i=0;i<names.length;i++){
   final int category=i;Button b=button(sidebar,names[i],()->select(categoryPages[category]));categoryButtons[i]=b;
   b.setTextSize(15);b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);b.setPadding(dp(12),0,dp(8),0);
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(52));p.bottomMargin=dp(6);b.setLayoutParams(p);
  }
  sideScroll.addView(sidebar);body.addView(sideScroll,new LinearLayout.LayoutParams(dp(156),-1));
  LinearLayout content=column();body.addView(content,new LinearLayout.LayoutParams(0,-1,1));
  subnav=new LinearLayout(this);subnav.setPadding(dp(12),dp(8),dp(12),0);content.addView(subnav);
  panels=column();content.addView(panels,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout page=page();page.addView(label(getString(R.string.browser_title),20));page.addView(label(getString(R.string.dashboard_intro),14));
  url=field(page,getString(R.string.dashboard_address),dashboard.getString("dashboard_url",""),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
  button(page,getString(R.string.reload_dashboard),()->{dashboard.edit().putLong("reload",System.currentTimeMillis()).apply();finish();});
  kiosk=toggle(page,getString(R.string.kiosk_option),device.getBoolean("kiosk",false));
  page.addView(label(getString(R.string.kiosk_help),14));
  page=page();page.addView(label(getString(R.string.display),20));page.addView(label(getString(R.string.scale_help),14));
  page.addView(label(getString(R.string.language),14));
  language=new Spinner(this);
  language.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{getString(R.string.language_system),"Français","English"}));
  String choice=AppLanguage.selected(this);language.setSelection("fr".equals(choice)?1:"en".equals(choice)?2:0);page.addView(language);
  page.addView(label(getString(R.string.language_help),14));
  size=new Spinner(this);size.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"100%","125%","150%","175%"}));size.setSelection((DeviceOptions.scale(device.getInt("scale",100))-100)/25);page.addView(size);
  page=page();page.addView(label(getString(R.string.settings_connections),20));
  button(page,getString(R.string.alexa_control),()->startActivity(new Intent(this,AlexaActivity.class)));
  page.addView(label("MQTT",20));status=label("",14);page.addView(status);
  enabled=toggle(page,getString(R.string.enable_mqtt),device.getBoolean("mqtt_enabled",false));
  host=field(page,getString(R.string.mqtt_host),device.getString("host",""),InputType.TYPE_CLASS_TEXT);
  port=field(page,"Port",String.valueOf(device.getInt("port",1883)),InputType.TYPE_CLASS_NUMBER);
  tls=toggle(page,getString(R.string.use_tls),device.getBoolean("tls",false));
  username=field(page,getString(R.string.username),device.getString("username",""),InputType.TYPE_CLASS_TEXT);
  password=field(page,getString(R.string.password),device.getString("password",""),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
  page.addView(label(getString(R.string.mqtt_help),14));
  page=page();page.addView(label(getString(R.string.screen_controls),20));
  button(page,getString(R.string.start_screensaver),()->{PanelCommands.launch(this,"screensaver","");finish();});
  page.addView(label(getString(R.string.brightness_help),14));
  brightness=field(page,getString(R.string.brightness),String.valueOf(device.getInt("brightness",100)),InputType.TYPE_CLASS_NUMBER);
  autoLight=toggle(page,getString(R.string.auto_brightness),device.getBoolean("auto_brightness",false));
  presenceAuto=toggle(page,getString(R.string.presence_auto),device.getBoolean("presence_auto",false));
  page.addView(label(getString(R.string.presence_help),14));
  presenceInfo=label("",14);page.addView(presenceInfo);
  button(page,getString(R.string.reset_lux),()->device.edit().putFloat("presence_lux_min",3).apply());
  autoMin=field(page,getString(R.string.auto_min),String.valueOf(device.getInt("auto_min",10)),InputType.TYPE_CLASS_NUMBER);
  autoMax=field(page,getString(R.string.auto_max),String.valueOf(device.getInt("auto_max",100)),InputType.TYPE_CLASS_NUMBER);
  page.addView(label(getString(R.string.light_help),14));
  idle=field(page,getString(R.string.idle_minutes),String.valueOf(device.getInt("idle_minutes",0)),InputType.TYPE_CLASS_NUMBER);
  night=toggle(page,getString(R.string.night_dimming),device.getBoolean("night",false));
  nightStart=field(page,getString(R.string.night_start),String.valueOf(device.getInt("night_start",22)),InputType.TYPE_CLASS_NUMBER);
  nightEnd=field(page,getString(R.string.night_end),String.valueOf(device.getInt("night_end",7)),InputType.TYPE_CLASS_NUMBER);
  nightBrightness=field(page,getString(R.string.night_brightness),String.valueOf(device.getInt("night_brightness",15)),InputType.TYPE_CLASS_NUMBER);
  page=page();page.addView(label(getString(R.string.custom_screensaver),20));
  clockDate=toggle(page,getString(R.string.show_date),device.getBoolean("clock_date",true));
  clockWeather=toggle(page,getString(R.string.show_weather),device.getBoolean("clock_weather",false));
  clockMove=toggle(page,getString(R.string.move_clock),device.getBoolean("clock_move",true));
  clockSize=field(page,getString(R.string.clock_size),String.valueOf(device.getInt("clock_size",52)),InputType.TYPE_CLASS_NUMBER);
  page.addView(label(getString(R.string.color),14));clockColor=new Spinner(this);clockColor.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{getString(R.string.soft_white),getString(R.string.amber),getString(R.string.blue)}));clockColor.setSelection(device.getInt("clock_color",0));page.addView(clockColor);
  page.addView(label(getString(R.string.weather_help),14));
  page=page();page.addView(label("Maintenance",20));
  button(page,getString(R.string.restart_launcher),()->{PanelCommands.launch(this,"restart","");finish();});
  button(page,getString(R.string.export_config),()->ConfigTransfer.choose(this,true));
  button(page,getString(R.string.import_config),()->ConfigTransfer.choose(this,false));
  button(page,getString(R.string.diagnostics),()->new Thread(()->{
   String report=PanelDiagnostics.read(this).toString();runOnUiThread(()->ConfigTransfer.notice(this,report));
  },"Diagnostics").start());
  page=page();permissionPage=new PermissionPage(this);page.addView(permissionPage);
  page=page();page.addView(label("Echo Panel",24));
  page.addView(label(getString(R.string.about_description),16));
  try{
   android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);
   page.addView(label(getString(R.string.about_version,info.versionName==null?getString(R.string.perm_unknown):info.versionName),18));
   page.addView(label(getString(R.string.about_build,info.versionCode),16));
  }catch(android.content.pm.PackageManager.NameNotFoundException e){page.addView(label(getString(R.string.about_version,getString(R.string.perm_unknown)),18));}
  page.addView(label(getPackageName(),14));
  if(state!=null){int[] saved=state.getIntArray("categoryPages");if(saved!=null&&saved.length==categoryPages.length)for(int i=0;i<saved.length;i++)if(saved[i]>=0&&saved[i]<PAGE_CATEGORY.length&&PAGE_CATEGORY[saved[i]]==i)categoryPages[i]=saved[i];}
  setContentView(root);select(state==null?0:state.getInt("tab",0));
  if(state!=null){url.setText(state.getString("url"));host.setText(state.getString("host"));port.setText(state.getString("port"));username.setText(state.getString("user"));password.setText(state.getString("password"));size.setSelection(state.getInt("size"));kiosk.setChecked(state.getBoolean("kiosk"));enabled.setChecked(state.getBoolean("enabled"));tls.setChecked(state.getBoolean("tls"));}
  if(state!=null){autoLight.setChecked(state.getBoolean("autoLight"));autoMin.setText(state.getString("autoMin"));autoMax.setText(state.getString("autoMax"));clockDate.setChecked(state.getBoolean("clockDate"));clockWeather.setChecked(state.getBoolean("clockWeather"));clockMove.setChecked(state.getBoolean("clockMove"));clockSize.setText(state.getString("clockSize"));clockColor.setSelection(state.getInt("clockColor"));}
  if(state!=null){brightness.setText(state.getString("brightness"));idle.setText(state.getString("idle"));night.setChecked(state.getBoolean("night"));nightStart.setText(state.getString("nightStart"));nightEnd.setText(state.getString("nightEnd"));nightBrightness.setText(state.getString("nightBrightness"));}
  if(state!=null){presenceAuto.setChecked(state.getBoolean("presenceAuto",device.getBoolean("presence_auto",false)));language.setSelection(state.getInt("language",language.getSelectedItemPosition()));}
 }
 private int tab;
 private void select(int selected){
  if(selected<0||selected>=PAGE_CATEGORY.length)selected=0;
  tab=selected;int category=PAGE_CATEGORY[selected];categoryPages[category]=selected;
  for(int i=0;i<panels.getChildCount();i++)panels.getChildAt(i).setVisibility(i==selected?View.VISIBLE:View.GONE);
  for(int i=0;i<categoryButtons.length;i++)styleNavigation(categoryButtons[i],i==category);
  subnav.removeAllViews();
  int[] pages=category==1?new int[]{1,3,4}:category==3?new int[]{5,6}:new int[0];
  int[] labels=category==1?new int[]{R.string.settings_interface,R.string.screen,R.string.screensaver}:new int[]{R.string.tools,R.string.perm_tab};
  subnav.setVisibility(pages.length==0?View.GONE:View.VISIBLE);
  for(int i=0;i<pages.length;i++){
   final int target=pages[i];Button b=button(subnav,getString(labels[i]),()->select(target));b.setTextSize(14);
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);p.setMargins(0,0,dp(4),0);b.setLayoutParams(p);styleNavigation(b,target==selected);
  }
  View focus=getCurrentFocus();if(focus!=null)((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(focus.getWindowToken(),0);
  if(selected==6)permissionPage.refresh();
 }
 private void styleNavigation(Button button,boolean active){
  android.graphics.drawable.GradientDrawable background=new android.graphics.drawable.GradientDrawable();
  background.setColor(active?Color.rgb(33,67,63):Color.rgb(24,37,46));background.setCornerRadius(dp(10));
  background.setStroke(dp(1),active?Color.rgb(133,222,215):Color.rgb(49,68,79));
  button.setBackground(background);button.setTextColor(active?Color.rgb(133,222,215):Color.WHITE);button.setSelected(active);
 }
 private void save(){
  String address;
  try{address=DashboardUrl.normalize(url.getText().toString());}catch(IllegalArgumentException e){select(0);url.setError(UiText.legacy(this,e.getMessage()));return;}
  int number;
  try{number=Integer.parseInt(port.getText().toString());if(enabled.isChecked())DeviceOptions.broker(host.getText().toString(),number,tls.isChecked());}
  catch(IllegalArgumentException e){select(2);host.setError(getString(R.string.broker_error));return;}
  int light,minutes,start,end,dim,minimum,maximum,clockPoints;
  try{minimum=PanelPolicy.integer(autoMin.getText().toString(),1,100);maximum=PanelPolicy.integer(autoMax.getText().toString(),minimum,100);clockPoints=PanelPolicy.integer(clockSize.getText().toString(),24,72);}
  catch(IllegalArgumentException e){ConfigTransfer.notice(this,getString(R.string.brightness_error));return;}
  try{light=PanelPolicy.integer(brightness.getText().toString(),1,100);minutes=PanelPolicy.integer(idle.getText().toString(),0,1440);start=PanelPolicy.integer(nightStart.getText().toString(),0,23);end=PanelPolicy.integer(nightEnd.getText().toString(),0,23);dim=PanelPolicy.integer(nightBrightness.getText().toString(),1,100);}
  catch(IllegalArgumentException e){select(3);ConfigTransfer.notice(this,getString(R.string.screen_error));return;}
  dashboard.edit().putString("dashboard_url",address).apply();
  device.edit().putInt("scale",100+size.getSelectedItemPosition()*25).putBoolean("kiosk",kiosk.isChecked()).putBoolean("mqtt_enabled",enabled.isChecked())
   .putString("language",LANGUAGES[language.getSelectedItemPosition()])
   .putBoolean("auto_brightness",autoLight.isChecked()).putInt("auto_min",minimum).putInt("auto_max",maximum)
   .putBoolean("presence_auto",presenceAuto.isChecked())
   .putBoolean("clock_date",clockDate.isChecked()).putBoolean("clock_weather",clockWeather.isChecked()).putBoolean("clock_move",clockMove.isChecked()).putInt("clock_size",clockPoints).putInt("clock_color",clockColor.getSelectedItemPosition())
   .putInt("brightness",light).putInt("idle_minutes",minutes).putBoolean("night",night.isChecked()).putInt("night_start",start).putInt("night_end",end).putInt("night_brightness",dim)
   .putString("host",host.getText().toString().trim()).putInt("port",number).putBoolean("tls",tls.isChecked()).putString("username",username.getText().toString()).putString("password",password.getText().toString()).apply();
  startService(new Intent(this,TelemetryService.class));
  PresenceLightService.sync(this);
  ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(url.getWindowToken(),0);finish();
 }
 private LinearLayout page(){ScrollView scroll=new ScrollView(this);LinearLayout box=column();box.setPadding(dp(16),dp(12),dp(16),dp(16));scroll.addView(box);panels.addView(scroll,new LinearLayout.LayoutParams(-1,-1));return box;}
 private LinearLayout column(){LinearLayout box=new LinearLayout(this);box.setOrientation(1);return box;}
 private int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 private TextView label(String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextColor(Color.WHITE);v.setTextSize(size);v.setPadding(0,dp(4),0,dp(8));return v;}
 private Button button(LinearLayout parent,String title,Runnable run){Button b=new Button(this);b.setText(title);b.setAllCaps(false);parent.addView(b,new LinearLayout.LayoutParams(-2,dp(48)));b.setOnClickListener(v->run.run());return b;}
 private Switch toggle(LinearLayout parent,String title,boolean value){Switch s=new Switch(this);s.setText(title);s.setTextColor(Color.WHITE);s.setMinHeight(dp(48));s.setChecked(value);parent.addView(s);return s;}
 private EditText field(LinearLayout parent,String title,String value,int type){parent.addView(label(title,14));EditText e=new EditText(this);e.setSingleLine(true);e.setInputType(type);e.setTextColor(Color.WHITE);e.setText(value);parent.addView(e);return e;}
 @Override protected void onResume(){super.onResume();timer.post(update);if(tab==6)permissionPage.refresh();}
 @Override protected void onPause(){timer.removeCallbacks(update);super.onPause();}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result==RESULT_OK&&data!=null&&data.getData()!=null&&(request==ConfigTransfer.EXPORT||request==ConfigTransfer.IMPORT))ConfigTransfer.result(this,request,data.getData());}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putIntArray("categoryPages",categoryPages);b.putInt("language",language.getSelectedItemPosition());b.putBoolean("presenceAuto",presenceAuto.isChecked());b.putBoolean("autoLight",autoLight.isChecked());b.putString("autoMin",autoMin.getText().toString());b.putString("autoMax",autoMax.getText().toString());b.putBoolean("clockDate",clockDate.isChecked());b.putBoolean("clockWeather",clockWeather.isChecked());b.putBoolean("clockMove",clockMove.isChecked());b.putString("clockSize",clockSize.getText().toString());b.putInt("clockColor",clockColor.getSelectedItemPosition());b.putString("brightness",brightness.getText().toString());b.putString("idle",idle.getText().toString());b.putBoolean("night",night.isChecked());b.putString("nightStart",nightStart.getText().toString());b.putString("nightEnd",nightEnd.getText().toString());b.putString("nightBrightness",nightBrightness.getText().toString());b.putInt("tab",tab);b.putString("url",url.getText().toString());b.putString("host",host.getText().toString());b.putString("port",port.getText().toString());b.putString("user",username.getText().toString());b.putString("password",password.getText().toString());b.putInt("size",size.getSelectedItemPosition());b.putBoolean("kiosk",kiosk.isChecked());b.putBoolean("enabled",enabled.isChecked());b.putBoolean("tls",tls.isChecked());}
}
