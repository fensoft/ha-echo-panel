package com.fensoft.echopanel;
import android.app.Activity;
import android.graphics.Color;
import android.os.Handler;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;
public final class PanelNotice {
 private final TextView view;private final Handler timer=new Handler();
 private final Runnable hide=()->viewHide();
 private void viewHide(){view.setVisibility(View.GONE);}
 public PanelNotice(Activity a,FrameLayout frame){view=new TextView(a);view.setTextColor(Color.WHITE);view.setTextSize(20);view.setPadding(24,16,24,16);view.setBackgroundColor(0xf0223949);view.setVisibility(View.GONE);view.setOnClickListener(v->clear());frame.addView(view,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));}
 public static JSONObject validate(String raw)throws Exception{
  if(raw.length()>4096)throw new IllegalArgumentException("Notification trop longue");
  JSONObject o=new JSONObject(raw);Object title=o.opt("title"),message=o.opt("message"),seconds=o.opt("seconds");
  if(title!=null&&!(title instanceof String)||!(message instanceof String)||seconds!=null&&!(seconds instanceof Integer))throw new IllegalArgumentException("Format de notification invalide");
  String m=ComfortPolicy.text((String)message,500);if(m.isEmpty())throw new IllegalArgumentException("Message vide");
  return new JSONObject().put("title",ComfortPolicy.text(title==null?"":(String)title,80)).put("message",m).put("seconds",PanelPolicy.integer(seconds==null?"10":seconds.toString(),1,120));
 }
 public void show(String raw){try{JSONObject o=validate(raw);view.setText(o.getString("title")+"\n"+o.getString("message")+view.getContext().getString(R.string.close_notice));view.setVisibility(View.VISIBLE);view.bringToFront();timer.removeCallbacks(hide);timer.postDelayed(hide,o.getInt("seconds")*1000L);}catch(Exception ignored){}}
 public void clear(){timer.removeCallbacks(hide);viewHide();}
}
