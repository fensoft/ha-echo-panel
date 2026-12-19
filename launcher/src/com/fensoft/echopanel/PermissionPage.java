package com.fensoft.echopanel;



import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.widget.*;
import java.io.*;
import java.lang.reflect.Field;
import java.util.ArrayList;

/** Read-only provisioning checks; never requests grants or invokes root commands. */
final class PermissionPage extends LinearLayout {
 private final Context context;
 private final LinearLayout results;
 private boolean showAll;
 PermissionPage(Context context){
  super(context);this.context=context;setOrientation(VERTICAL);
  text(this,context.getString(R.string.perm_title),20,Color.WHITE);
  text(this,context.getString(R.string.perm_help),14,Color.LTGRAY);
  Button refresh=new Button(context);refresh.setText(R.string.perm_refresh);refresh.setAllCaps(false);
  addView(refresh,new LayoutParams(-2,-2));
  Switch details=new Switch(context);details.setText(R.string.perm_details);details.setTextColor(Color.WHITE);
  addView(details,new LayoutParams(-1,-2));
  results=new LinearLayout(context);results.setOrientation(VERTICAL);addView(results);
  refresh.setOnClickListener(v->refresh());
  details.setOnCheckedChangeListener((button,checked)->{showAll=checked;refresh();});
 }
 void refresh(){
  results.removeAllViews();
  String pkg=context.getPackageName();PackageManager pm=context.getPackageManager();
  text(results,pkg,16,Color.WHITE);
  try{
   PackageInfo info=pm.getPackageInfo(pkg,PackageManager.GET_PERMISSIONS);
   if(showAll)text(results,context.getString(R.string.perm_version,info.versionName),14,Color.LTGRAY);
   ApplicationInfo app=info.applicationInfo;
   if(app!=null){
    boolean system=(app.flags&ApplicationInfo.FLAG_SYSTEM)!=0;
    if(showAll){
     text(results,app.sourceDir,14,Color.LTGRAY);
     row(context.getString(R.string.perm_system),system);
     text(results,context.getString((app.flags&ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)!=0?R.string.perm_yes:R.string.perm_no)+" — "+context.getString(R.string.perm_updated),16,Color.LTGRAY);
    }
    Boolean privileged=null;
    try{
     // Hidden on API 25; fail visibly as Unknown if a later OS blocks reflection.
     Field flags=ApplicationInfo.class.getDeclaredField("privateFlags");flags.setAccessible(true);
     Field bit=ApplicationInfo.class.getDeclaredField("PRIVATE_FLAG_PRIVILEGED");bit.setAccessible(true);
     privileged=(flags.getInt(app)&bit.getInt(null))!=0;
    }catch(Exception ignored){}
    row(context.getString(R.string.perm_installation),system?privileged:false);
    if(!system||Boolean.FALSE.equals(privileged))text(results,context.getString(R.string.perm_fix_system),14,Color.LTGRAY);
   }
   text(results,context.getString(R.string.perm_requested),18,Color.WHITE);
   if(info.requestedPermissions==null)text(results,context.getString(R.string.perm_unknown),16,Color.YELLOW);
   else for(int i=0;i<info.requestedPermissions.length;i++){
    String permission=info.requestedPermissions[i];Boolean granted=PermissionStatus.granted(info.requestedPermissionsFlags,i);
    int title=permissionTitle(permission);
    if(showAll||title!=0||!Boolean.TRUE.equals(granted)){
     row(title==0?permission:context.getString(title),granted);
     if(showAll&&title!=0)text(results,permission,14,Color.LTGRAY);
     if(Boolean.FALSE.equals(granted)&&title!=0)text(results,context.getString("android.permission.DUMP".equals(permission)?R.string.perm_fix_dump:R.string.perm_fix_system),14,Color.LTGRAY);
    }
   }
  }catch(Exception e){text(results,context.getString(R.string.perm_unknown),16,Color.YELLOW);}
  text(results,context.getString(R.string.perm_setup),18,Color.WHITE);
  Boolean home=null;
  try{
   ResolveInfo resolved=pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
   if(resolved!=null&&resolved.activityInfo!=null){
    ComponentName component=new ComponentName(resolved.activityInfo.packageName,resolved.activityInfo.name);
    home=component.equals(new ComponentName(context,MainActivity.class));
    if(showAll)text(results,context.getString(R.string.perm_home_target,component.flattenToShortString()),14,Color.LTGRAY);
   }
  }catch(Exception ignored){}
  row(context.getString(R.string.perm_home),home);
  if(Boolean.FALSE.equals(home))text(results,context.getString(R.string.perm_fix_home),14,Color.LTGRAY);
  if(!showAll)return;
  Boolean readOnly=null;
  try(BufferedReader reader=new BufferedReader(new FileReader("/proc/mounts"))){
   ArrayList<String> lines=new ArrayList<>();String line;
   while((line=reader.readLine())!=null)lines.add(line);
   readOnly=PermissionStatus.systemReadOnly(lines);
  }catch(Exception ignored){}
  row(context.getString(R.string.perm_readonly),readOnly);
 }
 private int permissionTitle(String permission){
  if("android.permission.DUMP".equals(permission))return R.string.perm_shutter;
  if("com.amazon.knight.hds.permission.GET_HUMAN_PRESENCE_EVENTS".equals(permission))return R.string.perm_presence;
  if("amazon.speech.permission.SEND_DATA_TO_ALEXA".equals(permission))return R.string.perm_alexa_data;
  if("amazon.permission.TEXT_TO_ALEXA".equals(permission))return R.string.perm_alexa_text;
  return 0;
 }
 private void row(String title,Boolean value){
  int label=value==null?R.string.perm_unknown:value?R.string.perm_yes:R.string.perm_no;
  int color=value==null?Color.rgb(255,210,110):value?Color.rgb(130,230,165):Color.rgb(255,150,150);
  text(results,context.getString(label)+" — "+title,16,color);
 }
 private void text(LinearLayout parent,String value,int size,int color){
  TextView view=new TextView(context);view.setText(value);view.setTextSize(size);view.setTextColor(color);
  int pad=Math.round(6*getResources().getDisplayMetrics().density);view.setPadding(0,pad,0,pad);
  parent.addView(view,new LayoutParams(-1,-2));
 }
}
