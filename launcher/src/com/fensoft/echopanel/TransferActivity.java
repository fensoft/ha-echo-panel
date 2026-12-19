package com.fensoft.echopanel;
import android.os.Bundle;
import android.content.*;
import android.graphics.Color;
import android.widget.*;
public final class TransferActivity extends ScaledActivity {
 @Override public void onCreate(Bundle state){super.onCreate(state);
  boolean export=getIntent().getBooleanExtra("export",false);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(16,8,16,8);root.setBackgroundColor(Color.rgb(14,23,30));
  TextView title=new TextView(this);title.setTextColor(Color.WHITE);title.setText((export?getString(R.string.export):getString(R.string.import_action))+getString(R.string.config_json_suffix));title.setTextSize(22);root.addView(title);
  TextView help=new TextView(this);help.setTextColor(Color.LTGRAY);help.setText(export?getString(R.string.export_help):getString(R.string.import_help));root.addView(help);
  EditText json=new EditText(this);json.setTextColor(Color.WHITE);json.setGravity(android.view.Gravity.TOP);json.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);root.addView(json,new LinearLayout.LayoutParams(-1,0,1));
  if(export)try{json.setText(ConfigTransfer.export(this));}catch(Exception e){ConfigTransfer.notice(this,getString(R.string.export_failed));}
  if(state!=null)json.setText(state.getString("json",json.getText().toString()));
  json.setId(19101);LinearLayout actions=new LinearLayout(this);root.addView(actions);
  Button back=new Button(this);back.setText(getString(R.string.back));actions.addView(back);back.setOnClickListener(v->finish());
  Button action=new Button(this);action.setText(export?getString(R.string.copy_json):getString(R.string.validate_import));actions.addView(action);
  action.setOnClickListener(v->{try{
   if(export){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(getString(R.string.clipboard_settings),json.getText()));Toast.makeText(this,getString(R.string.config_copied),Toast.LENGTH_SHORT).show();}
   else ConfigTransfer.confirm(this,ConfigTransfer.validate(json.getText().toString()));
  }catch(Exception e){ConfigTransfer.notice(this,getString(R.string.invalid_config)+UiText.legacy(this,e.getMessage()));}});
  setContentView(root);
 }
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("json",((EditText)findViewById(19101)).getText().toString());}
}
