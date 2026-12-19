package com.fensoft.echopanel;

import android.content.*;
import android.os.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

/** Application-scoped bridge to the installed Amazon SIM; never executes a shell. */
public final class AlexaController implements AlexaMqtt.Actions {
 private static AlexaController instance;
 public static synchronized AlexaController get(Context c){if(instance==null)instance=new AlexaController(c.getApplicationContext());return instance;}
 private final Context context;
 private final Handler main=new Handler(Looper.getMainLooper());
 // Isolated, queue-free workers: an unresponsive read cannot queue work or block Listen.
 private final ExecutorService listenIo=worker(),speechIo=worker();
 private static ExecutorService worker(){ThreadPoolExecutor e=new ThreadPoolExecutor(1,1,30,TimeUnit.SECONDS,new SynchronousQueue<Runnable>());e.allowCoreThreadTimeOut(true);return e;}
 private final AlexaPolicy.Pending speechPoll=new AlexaPolicy.Pending();
 private final AlexaPolicy.Request request=new AlexaPolicy.Request();
 private final Map<String,ServiceConnection> bindings=new HashMap<>();
 private final Map<String,IBinder> servers=new HashMap<>();
 private Object eventClient;private ClassLoader loader;private int users,epoch;
 private volatile String connection="disconnected",detail="",listening="unknown",speaking="unknown";
 private long listenGeneration,listenAt,speechAt;
 private final Runnable tick=new Runnable(){public void run(){
  if(users==0)return;
  request.expire(SystemClock.elapsedRealtime());
  if(listenAt>0&&SystemClock.elapsedRealtime()-listenAt>60000){listening="unknown";listenGeneration++;listenAt=0;}
  if(SystemClock.elapsedRealtime()-speechAt>10000)speaking="unknown";
  pollSpeech();main.postDelayed(this,2000);
 }};
 private AlexaController(Context c){context=c;}
 public void acquire(){main.post(()->{if(++users==1){epoch++;bind("event");bind("listen");bind("tts");main.post(tick);}});}
 public void release(){main.post(()->{if(users>0&&--users==0){epoch++;main.removeCallbacks(tick);request.cancel();
  for(ServiceConnection c:bindings.values())try{context.unbindService(c);}catch(RuntimeException ignored){}
  bindings.clear();servers.clear();teardown();connection="disconnected";listening=speaking="unknown";speechPoll.invalidate();
 }});}
 private void teardown(){if(eventClient!=null)try{eventClient.getClass().getMethod("teardown").invoke(eventClient);}catch(Exception ignored){}eventClient=null;}
 private void bind(String kind){final int session=epoch;ServiceConnection c=new ServiceConnection(){
  public void onServiceConnected(ComponentName n,IBinder binder){if(session!=epoch)return;servers.put(kind,binder);if(kind.equals("event"))connection="connected";}
  public void onServiceDisconnected(ComponentName n){if(session!=epoch)return;servers.remove(kind);if(kind.equals("event")){connection="disconnected";teardown();request.cancel();}if(kind.equals("listen")){listening="unknown";listenGeneration++;}if(kind.equals("tts")){speaking="unknown";speechPoll.invalidate();}}
 };
  try{if(context.bindService(new Intent("amazon.speech.simclient."+kind+".BIND").setComponent(new ComponentName("amazon.speech.sim","amazon.speech.sim.service.SpeechInteractionService")),c,Context.BIND_AUTO_CREATE))bindings.put(kind,c);else if(kind.equals("event"))connection="unavailable";}
  catch(RuntimeException e){if(kind.equals("event"))connection="denied";detail=kind+": "+e.getClass().getSimpleName();}
 }
 public void send(String value){main.post(()->{
  String command=AlexaPolicy.command(value);if(command==null){detail="Texte attendu : 1–500 caractères";return;}
  if("sending".equals(request.state())&&!"Stop".equalsIgnoreCase(command)){detail="Une commande est déjà en cours";return;}
  final long id=request.begin(SystemClock.elapsedRealtime());final int session=epoch;detail="";
  try{
   if(users==0||!servers.containsKey("event"))throw new IllegalStateException("Service unavailable");
   if(loader==null)loader=context.createPackageContext("amazon.speech.sim",Context.CONTEXT_INCLUDE_CODE|Context.CONTEXT_IGNORE_SECURITY).getClassLoader();
   Class<?> type=loader.loadClass("amazon.speech.simclient.event.EventClient");
   if(eventClient==null)eventClient=type.getConstructor(Context.class).newInstance(context);
   Class<?> metadata=loader.loadClass("amazon.speech.simclient.event.EventMetadata"),callbackType=loader.loadClass("amazon.speech.simclient.event.EventStatusCallback");
   Object data=metadata.getConstructor(String.class,String.class,String.class).newInstance("TTA."+UUID.randomUUID(),"Text","TextMessage");
   Object callback=Proxy.newProxyInstance(loader,new Class<?>[]{callbackType},(obj,method,args)->{
    if(method.getDeclaringClass()==Object.class)return objectMethod(obj,method,args);
    String result=args!=null&&args.length>0?String.valueOf(args[0]):method.getName();
    main.post(()->{if(session!=epoch)return;boolean ok=result.equals("SUCCESS")||result.equals("SUCCESS_NO_CONTENT")||result.equals("SUCCESS_ACCEPTED");
     if(request.finish(id,ok?"success":"error"))detail=result;
    });return null;
   });
   type.getMethod("sendEvent",metadata,String.class,callbackType).invoke(eventClient,data,new JSONObject().put("textMessage",command).toString(),callback);
  }catch(Exception e){request.finish(id,"error");detail=error(e);}
 });}
 private static Object objectMethod(Object obj,Method m,Object[] args){if(m.getName().equals("hashCode"))return System.identityHashCode(obj);if(m.getName().equals("equals"))return obj==args[0];return "EchoAlexaCallback";}
 private static String error(Exception e){Throwable cause=e instanceof InvocationTargetException?((InvocationTargetException)e).getTargetException():e;return cause.getClass().getSimpleName();}
 public void listen(){main.post(()->{
  final IBinder server=servers.get("listen");if(server==null){listening="unavailable";return;}
  if(listening.equals("starting")||listening.equals("listening"))return;
  final long generation=++listenGeneration;final int session=epoch;listening="starting";listenAt=SystemClock.elapsedRealtime();
  Binder callback=new Binder(){protected boolean onTransact(int code,Parcel d,Parcel r,int flags)throws RemoteException{
   if(code==INTERFACE_TRANSACTION){if(r!=null)r.writeString("amazon.speech.simclient.listen.IListenCallback");return true;}
   if(code<1||code>3)return super.onTransact(code,d,r,flags);
   d.enforceInterface("amazon.speech.simclient.listen.IListenCallback");int failure=code==1?d.readInt():0;
   main.post(()->{if(session!=epoch||generation!=listenGeneration)return;listening=code==2?"listening":code==3?"finished":"error";listenAt=SystemClock.elapsedRealtime();if(code==1)detail="Écoute : erreur "+failure;});
   if(r!=null)r.writeNoException();return true;
  }};
  try{listenIo.execute(()->{try{transact(server,"amazon.speech.simclient.listen.ISimClientListenServer",3,callback);}catch(Exception e){main.post(()->{if(session==epoch&&generation==listenGeneration){listening="error";detail=error(e);}});}});}catch(RejectedExecutionException e){listening="unavailable";detail="Service d’écoute occupé";}
  main.postDelayed(()->{if(session==epoch&&generation==listenGeneration&&listening.equals("starting"))listening="timeout";},15000);
 });}
 private void pollSpeech(){final IBinder server=servers.get("tts");if(server==null)return;
  final long poll=speechPoll.begin();if(poll==0)return;final int session=epoch;
  Binder callback=new Binder(){protected boolean onTransact(int code,Parcel d,Parcel r,int flags)throws RemoteException{
   if(code==INTERFACE_TRANSACTION){if(r!=null)r.writeString("amazon.speech.simclient.tts.IBooleanCallback");return true;}
   if(code!=1&&code!=2)return super.onTransact(code,d,r,flags);
   d.enforceInterface("amazon.speech.simclient.tts.IBooleanCallback");String state=code==1?(d.readInt()!=0?"speaking":"silent"):"unknown";
   if(code==2)d.readString();main.post(()->{if(session==epoch&&speechPoll.end(poll)){speaking=state;speechAt=SystemClock.elapsedRealtime();}});
   if(r!=null)r.writeNoException();return true;
  }};
  try{speechIo.execute(()->{try{transact(server,"amazon.speech.simclient.tts.ISimClientTtsServer",1,callback);}catch(Exception e){main.post(()->{if(session==epoch&&speechPoll.end(poll))speaking="unknown";});}});}catch(RejectedExecutionException e){speechPoll.end(poll);speaking="unknown";}
  main.postDelayed(()->{if(session==epoch&&speechPoll.end(poll))speaking="unknown";},5000);
 }
 private static void transact(IBinder server,String descriptor,int code,IBinder callback)throws RemoteException{
  Parcel d=Parcel.obtain(),r=Parcel.obtain();try{d.writeInterfaceToken(descriptor);d.writeStrongBinder(callback);if(!server.transact(code,d,r,0))throw new RemoteException("Unsupported transaction");r.readException();}finally{d.recycle();r.recycle();}
 }
 public JSONObject snapshot(){JSONObject o=new JSONObject();try{o.put("connection",connection).put("command",request.state()).put("detail",detail).put("listen",listening).put("speech",speaking).put("processing","unknown");}catch(Exception ignored){}return o;}
}
