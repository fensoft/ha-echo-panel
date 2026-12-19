package com.fensoft.echopanel;
import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.Calendar;
public final class PanelScreen {
 public static volatile boolean foreground,screensaver;
 public static volatile int effectiveBrightness;
 private final Activity activity;private final SharedPreferences p;private final FrameLayout shade;private final TextView clock,date,weather;private final LinearLayout group;
 private final Handler timer=new Handler();private long touched=SystemClock.elapsedRealtime(),position=-1;private boolean active,forced;private float filtered=-1;
 private final Runnable tick=new Runnable(){public void run(){if(!active)return;refresh();timer.postDelayed(this,1000);}};
 public PanelScreen(Activity a,FrameLayout frame){
  activity=a;p=a.getSharedPreferences("device",0);shade=new FrameLayout(a);shade.setBackgroundColor(Color.BLACK);
  group=new LinearLayout(a);group.setOrientation(1);group.setGravity(Gravity.CENTER);
  clock=label(a,52);date=label(a,20);weather=label(a,18);weather.setMaxLines(2);weather.setEllipsize(android.text.TextUtils.TruncateAt.END);
  group.addView(clock);group.addView(date);group.addView(weather);
  shade.addView(group,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
  group.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->move());
  shade.setContentDescription(a.getString(R.string.screensaver_description));shade.setVisibility(View.GONE);
  frame.addView(shade,new FrameLayout.LayoutParams(-1,-1));shade.setOnClickListener(v->touch());
 }
 private TextView label(Activity a,int size){TextView text=new TextView(a);text.setGravity(Gravity.CENTER);text.setTextSize(size);return text;}
 private void move(){
  float x=Math.max(0,(shade.getWidth()-group.getWidth())/2f-16),y=Math.max(0,(shade.getHeight()-group.getHeight())/2f-16);
  boolean moving=p.getBoolean("clock_move",true);group.setTranslationX(moving?(float)Math.sin(position*2.4)*x:0);group.setTranslationY(moving?(float)Math.cos(position*1.7)*y:0);
 }
 public void touch(){forced=false;touched=SystemClock.elapsedRealtime();shade.setVisibility(View.GONE);screensaver=false;}
 public void showNow(){forced=true;refresh();}
 public boolean isShowing(){return shade.getVisibility()==View.VISIBLE;}
 public void resume(){active=true;foreground=true;if(!forced)touch();timer.removeCallbacks(tick);timer.post(tick);}
 public void pause(){active=false;foreground=false;screensaver=false;timer.removeCallbacks(tick);}
 private void refresh(){
  Calendar now=Calendar.getInstance();int hour=now.get(Calendar.HOUR_OF_DAY);
  int brightness=p.getInt("brightness",100);Float lux=AmbientLight.value();
  if(p.getBoolean("auto_brightness",false)&&lux!=null){
   int target=ComfortPolicy.brightness(lux,p.getInt("auto_min",10),p.getInt("auto_max",100));
   filtered=filtered<0?target:filtered*.75f+target*.25f;brightness=Math.round(filtered);
  }else filtered=-1;
  if(p.getBoolean("night",false)&&PanelPolicy.night(hour,p.getInt("night_start",22),p.getInt("night_end",7)))brightness=Math.min(brightness,p.getInt("night_brightness",15));
  brightness=Math.max(1,Math.min(100,brightness));effectiveBrightness=brightness;
  if(PresenceLightService.dimmed)brightness=Math.min(brightness,Math.max(1,p.getInt("auto_min",10)));
  effectiveBrightness=brightness;
  WindowManager.LayoutParams attr=activity.getWindow().getAttributes();float level=brightness/100f;
  if(attr.screenBrightness!=level){attr.screenBrightness=level;activity.getWindow().setAttributes(attr);}
  int idle=p.getInt("idle_minutes",0);
  if(forced||(idle>0&&SystemClock.elapsedRealtime()-touched>=idle*60000L)){
   clock.setText(android.text.format.DateFormat.format("HH:mm",now));
   date.setText(new java.text.SimpleDateFormat("EEE d MMM",AppLanguage.locale(activity)).format(now.getTime()));date.setVisibility(p.getBoolean("clock_date",true)?View.VISIBLE:View.GONE);
   long age=System.currentTimeMillis()-p.getLong("weather_time",0);
   weather.setText(p.getString("weather_text",""));weather.setVisibility(p.getBoolean("clock_weather",false)&&age>=0&&age<10800000L?View.VISIBLE:View.GONE);
   clock.setTextSize(p.getInt("clock_size",52));weather.setMaxWidth(Math.max(100,shade.getWidth()-64));
   int color=p.getInt("clock_color",0),ink=color==1?0xffffc66d:color==2?0xff8acbff:Color.LTGRAY;clock.setTextColor(ink);date.setTextColor(ink);weather.setTextColor(ink);
   shade.setVisibility(View.VISIBLE);screensaver=foreground;
   long minute=SystemClock.elapsedRealtime()/60000;
   position=minute;group.post(()->move());
  }
 }
}
