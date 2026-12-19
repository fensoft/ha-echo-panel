package com.fensoft.echopanel;
import android.app.AlertDialog;
import android.content.*;
import android.graphics.Color;
import android.os.*;
import android.text.InputFilter;
import android.view.*;
import android.widget.*;
import org.json.*;

/** Local control page. Favorites are private to the app and never published. */
public final class AlexaActivity extends ScaledActivity {
 private AlexaController controller;private SharedPreferences prefs;
 private EditText command;private TextView status;private LinearLayout favorites;
 private final Handler timer=new Handler();private JSONArray saved;
 private final Runnable update=new Runnable(){public void run(){
  JSONObject s=controller.snapshot();status.setText(getString(R.string.alexa_service)+label(s.optString("connection"))+getString(R.string.alexa_command)+label(s.optString("command"))
   +getString(R.string.listen_here)+label(s.optString("listen"))+getString(R.string.alexa_voice)+label(s.optString("speech"))
   +"\n"+UiText.legacy(AlexaActivity.this,s.optString("detail")));timer.postDelayed(this,1000);
 }};
 @Override public void onCreate(Bundle state){super.onCreate(state);setRequestedOrientation(14);
  controller=AlexaController.get(this);prefs=getSharedPreferences("alexa",0);
  try{saved=new JSONArray(prefs.getString("favorites","[]"));}catch(JSONException e){saved=new JSONArray();}
  LinearLayout root=column();root.setBackgroundColor(Color.rgb(14,23,30));
  LinearLayout header=new LinearLayout(this);button(header,getString(R.string.back),()->finish());button(header,getString(R.string.alexa_home),()->{
   try{startActivity(new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName("com.amazon.paladin","com.amazon.paladin.app.MMLauncherActivity")));}catch(RuntimeException e){notice(getString(R.string.alexa_home_unavailable));}
  });button(header,"Stop",()->controller.send("Stop"));root.addView(header);
  ScrollView scroll=new ScrollView(this);LinearLayout body=column();body.setPadding(12,4,12,12);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  TextView title=new TextView(this);title.setText(getString(R.string.alexa_control));title.setTextSize(22);body.addView(title);
  command=new EditText(this);command.setId(0x401);command.setHint(getString(R.string.command_hint));command.setSingleLine(true);command.setFilters(new InputFilter[]{new InputFilter.LengthFilter(500)});body.addView(command);
  LinearLayout actions=new LinearLayout(this);button(actions,getString(R.string.send),()->send());button(actions,getString(R.string.listen),()->controller.listen());button(actions,getString(R.string.add_favorite),()->edit(-1));body.addView(actions);
  status=new TextView(this);status.setTextSize(13);body.addView(status);
  TextView help=new TextView(this);help.setText(getString(R.string.alexa_help));help.setTextSize(12);body.addView(help);
  favorites=column();body.addView(favorites);render();setContentView(root);
 }
 private void send(){String value=AlexaPolicy.command(command.getText().toString());if(value==null)notice(getString(R.string.command_length));else controller.send(value);}
 private void render(){favorites.removeAllViews();
  for(int i=0;i<saved.length();i++){final int index=i;JSONObject item=saved.optJSONObject(i);if(item==null)continue;
   LinearLayout row=new LinearLayout(this);Button launch=button(row,item.optString("label"),()->controller.send(item.optString("command")));launch.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));button(row,getString(R.string.edit),()->edit(index));favorites.addView(row);
  }
 }
 private void edit(int index){if(index<0&&saved.length()>=12){notice(getString(R.string.favorites_limit));return;}
  JSONObject old=index>=0?saved.optJSONObject(index):null;LinearLayout form=column();form.setPadding(16,0,16,0);
  EditText name=new EditText(this);name.setSingleLine(true);name.setHint(getString(R.string.button_name));name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});form.addView(name);
  EditText phrase=new EditText(this);phrase.setHint(getString(R.string.command_alexa));phrase.setFilters(new InputFilter[]{new InputFilter.LengthFilter(500)});form.addView(phrase);
  if(old!=null){name.setText(old.optString("label"));phrase.setText(old.optString("command"));}else phrase.setText(command.getText());
  AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(index<0?getString(R.string.new_favorite):getString(R.string.edit_favorite)).setView(form).setNegativeButton(getString(R.string.cancel),null).setPositiveButton(getString(R.string.save),null);
  if(index>=0)builder.setNeutralButton(getString(R.string.delete),(d,w)->{saved.remove(index);persist();});
  AlertDialog dialog=builder.create();dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   String text=AlexaPolicy.command(phrase.getText().toString()),title=name.getText().toString().trim();
   if(text==null||title.isEmpty()){notice(getString(R.string.favorite_required));return;}
   try{JSONObject item=new JSONObject().put("label",title).put("command",text);if(index<0)saved.put(item);else saved.put(index,item);persist();dialog.dismiss();}catch(JSONException e){notice(getString(R.string.save_error));}
  }));dialog.show();
 }
 private void persist(){prefs.edit().putString("favorites",saved.toString()).apply();render();}
 private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
 private Button button(LinearLayout row,String text,Runnable action){Button b=new Button(this);b.setText(text);b.setAllCaps(false);row.addView(b);b.setOnClickListener(v->action.run());return b;}
 private void notice(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
 private String label(String s){switch(s){case "connected":return getString(R.string.connected);case "disconnected":return getString(R.string.disconnected);case "unavailable":return getString(R.string.unavailable);case "denied":return getString(R.string.denied);case "idle":return getString(R.string.idle);case "sending":return getString(R.string.sending);case "success":return getString(R.string.success);case "error":return getString(R.string.error);case "timeout":return getString(R.string.timeout);case "starting":return getString(R.string.starting);case "listening":return getString(R.string.listening);case "finished":return getString(R.string.finished);case "speaking":return getString(R.string.speaking);case "silent":return getString(R.string.silent);default:return getString(R.string.unknown);}}
 @Override protected void onStart(){super.onStart();controller.acquire();timer.post(update);}
 @Override protected void onStop(){timer.removeCallbacksAndMessages(null);controller.release();super.onStop();}
}
