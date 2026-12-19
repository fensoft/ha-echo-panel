package com.fensoft.echopanel;
import android.app.Activity;
import android.content.*;
import android.os.*;
import android.widget.*;
import org.json.JSONObject;
import java.util.*;
import java.util.concurrent.*;
/** Private diagnostic screen. No MQTT or exported command entry point. */
public final class AlexaTestActivity extends Activity {
 private TextView status;private EditText text;private final List<ServiceConnection> bindings=new ArrayList<>();
 private Object sdkClient;private Class<?> sdkType;
 private final ExecutorService io=Executors.newSingleThreadExecutor();private IBinder events,listen;
 private void report(String s){android.util.Log.i("EchoAlexaTest",s);runOnUiThread(()->{if(!isDestroyed())status.append("\n"+s);});}
 @Override public void onCreate(Bundle b){super.onCreate(b);setRequestedOrientation(14);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(16,8,16,8);
  button(root,"Retour",()->finish());text=new EditText(this);text.setSingleLine(true);text.setText("Quelle heure est-il ?");root.addView(text);
  button(root,"Envoyer la phrase",()->send(text.getText().toString()));
  LinearLayout row=new LinearLayout(this);root.addView(row);button(row,"Heure",()->send("Quelle heure est-il ?"));button(row,"Stop",()->send("Stop"));button(row,"Écouter",()->listen());
  status=new TextView(this);root.addView(status);setContentView(root);
  bind("event",bdr->{events=bdr;if("text".equals(getIntent().getStringExtra("probe")))send("Quelle heure est-il ?");if("fixed".equals(getIntent().getStringExtra("probe")))send("Stop");});
  bind("listen",bdr->{listen=bdr;if("listen".equals(getIntent().getStringExtra("probe")))listen();});
 }
 private void button(LinearLayout row,String title,Runnable r){Button b=new Button(this);b.setText(title);row.addView(b);b.setOnClickListener(v->r.run());}
 private interface Bound{void ready(IBinder b);}
 private void bind(String kind,Bound done){ServiceConnection c=new ServiceConnection(){public void onServiceConnected(ComponentName n,IBinder b){report(kind+": connected");done.ready(b);}public void onServiceDisconnected(ComponentName n){if(kind.equals("event"))events=null;else listen=null;report(kind+": disconnected");}};
  try{boolean bound=bindService(new Intent("amazon.speech.simclient."+kind+".BIND").setComponent(new ComponentName("amazon.speech.sim","amazon.speech.sim.service.SpeechInteractionService")),c,BIND_AUTO_CREATE);if(bound)bindings.add(c);else report(kind+": unavailable");}catch(Exception e){report(kind+": "+e.getClass().getSimpleName());}
 }
 private final Binder callback=new Binder(){protected boolean onTransact(int code,Parcel d,Parcel r,int flags)throws RemoteException{
  if(code==INTERFACE_TRANSACTION){if(r!=null)r.writeString("amazon.speech.simclient.event.IEventCallback");return true;}
  d.enforceInterface("amazon.speech.simclient.event.IEventCallback");
  if(code==1||code==3){String result=d.readString(),avs=d.readString();report("callback: "+result+" / "+avs);}else if(code==2)report("callback: SUCCESS_NO_CONTENT");else return false;
  if(r!=null)r.writeNoException();return true;
 }};
 private void send(String value){String command=value.trim();if(command.isEmpty()||command.length()>500){report("Texte attendu : 1–500 caractères");return;}
  try{
   ClassLoader loader=createPackageContext("amazon.speech.sim",CONTEXT_INCLUDE_CODE|CONTEXT_IGNORE_SECURITY).getClassLoader();
   sdkType=loader.loadClass("amazon.speech.simclient.event.EventClient");if(sdkClient==null)sdkClient=sdkType.getConstructor(Context.class).newInstance(this);
   Class<?> metadata=loader.loadClass("amazon.speech.simclient.event.EventMetadata"),callbackType=loader.loadClass("amazon.speech.simclient.event.EventStatusCallback");
   Object data=metadata.getConstructor(String.class,String.class,String.class).newInstance("TTA."+UUID.randomUUID(),"Text","TextMessage");
   Object callback=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{callbackType},(obj,method,args)->{if(method.getName().equals("toString"))return "EchoAlexaProbe";if(method.getName().equals("hashCode"))return System.identityHashCode(obj);if(method.getName().equals("equals"))return obj==args[0];report("callback: "+method.getName()+" "+java.util.Arrays.toString(args));return null;});
   sdkType.getMethod("sendEvent",metadata,String.class,callbackType).invoke(sdkClient,data,new JSONObject().put("textMessage",command).toString(),callback);
   report("text: SDK submitted (awaiting result)");
  }catch(Exception e){report("text SDK: "+e.toString());}
 }
 private void sendRaw(String value){String command=value.trim();final IBinder b=events;if(b==null){report("event: not connected");return;}
  io.execute(()->{Parcel d=Parcel.obtain(),r=Parcel.obtain();try{
   d.writeInterfaceToken("amazon.speech.simclient.event.ISimClientEventServer");d.writeInt(1);
   d.writeString("Text");d.writeString("TextMessage");d.writeByte((byte)1);
   d.writeString(new JSONObject().put("ID","TTA."+UUID.randomUUID()).put("label","CSM").put("timestamp",-1).toString());
   d.writeString(new JSONObject().put("textMessage",command).toString());d.writeStrongBinder(callback);
   if(!b.transact(1,d,r,0))throw new RemoteException("unsupported");r.readException();report("text: submitted (awaiting result)");
  }catch(Exception e){report("text: "+e.getClass().getSimpleName()+" "+e.getMessage());}finally{d.recycle();r.recycle();}});
 }
 private void listen(){final IBinder b=listen;if(b==null){report("listen: not connected");return;}io.execute(()->{Parcel d=Parcel.obtain(),r=Parcel.obtain();try{d.writeInterfaceToken("amazon.speech.simclient.listen.ISimClientListenServer");d.writeStrongBinder(null);if(!b.transact(3,d,r,0))throw new RemoteException("unsupported");r.readException();report("listen: request accepted (verify state)");}catch(Exception e){report("listen: "+e.getClass().getSimpleName()+" "+e.getMessage());}finally{d.recycle();r.recycle();}});}
 @Override protected void onDestroy(){if(sdkClient!=null)try{sdkType.getMethod("teardown").invoke(sdkClient);}catch(Exception ignored){}for(ServiceConnection c:bindings)unbindService(c);io.shutdown();super.onDestroy();}
}
