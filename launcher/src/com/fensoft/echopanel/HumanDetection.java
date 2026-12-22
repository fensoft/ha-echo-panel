package com.fensoft.echopanel;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import org.json.JSONObject;
import java.util.concurrent.*;
import java.io.*;
import android.util.Log;

/** Both services acquire the same subscription on the main looper. */
public final class HumanDetection {
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final HdsGuard GUARD=new HdsGuard();
    private static volatile HdsClient client;
    static volatile String cpuReport="";
    private static volatile String reason="cpu_overload";
    private static ScheduledExecutorService monitor;
    private static int users;
    private final Context app;
    private boolean active;

    public HumanDetection(Context context) { app=context.getApplicationContext(); }

    public void start() {
        if (active) return;
        active=true;
        if (++users!=1) return;
        ScheduledExecutorService run=monitor=Executors.newSingleThreadScheduledExecutor();
        Context context=app;
        Runnable poll=()->{
            String cpu=readCpu();
            cpuReport=cpu;
            long now=SystemClock.elapsedRealtime();
            MAIN.post(()->{
                if (monitor!=run) return;
                if (GUARD.sample(now,cpu)) {
                    reason="cpu_overload";
                    Log.w("EchoHDS","Sustained overload; releasing subscription for 300s");
                    disconnect();
                }
                Log.i("EchoHDS","cpu="+GUARD.percent+" cooldown_ms="+GUARD.remaining(now));
                connect(context);
            });
        };
        connect(context);
        run.scheduleWithFixedDelay(poll,0,10,TimeUnit.SECONDS);
    }

    private static String readCpu() {
        java.lang.Process process=null;
        try {
            process=new ProcessBuilder("/system/bin/dumpsys","-t","2","cpuinfo")
                .redirectErrorStream(true).start();
            StringBuilder report=new StringBuilder();
            try (BufferedReader in=new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                for (String line; (line=in.readLine())!=null;) {
                    if (line.startsWith("CPU usage from") || line.contains("/com.amazon.knight.hds:")
                            || line.contains(":sandboxed_process"))
                        report.append(line).append('\n');
                }
            }
            if (process.waitFor()==0) return report.toString();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            Log.w("EchoHDS","CPU unavailable",e);
        } finally {
            if (process!=null) process.destroy();
        }
        return "";
    }

    private static void connect(Context context) {
        if (client!=null || GUARD.remaining(SystemClock.elapsedRealtime())>0) return;
        client=new HdsClient(context);
        client.start();
    }

    private static void disconnect() {
        HdsClient old=client;
        client=null;
        if (old!=null) old.stop();
    }

    static void serviceLost(HdsClient lost) {
        if (client!=lost) return;
        reason="service_disconnected";
        GUARD.pause(SystemClock.elapsedRealtime());
        disconnect();
    }

    public void stop() {
        if (!active) return;
        active=false;
        if (--users!=0) return;
        monitor.shutdownNow();
        monitor=null;
        GUARD.sample(SystemClock.elapsedRealtime(),"");
        disconnect();
    }

    public String presence() {
        HdsClient current=client;
        return current==null ? "unknown" : current.presence();
    }

    public JSONObject snapshot() {
        HdsClient current=client;
        JSONObject o=current==null ? new JSONObject() : current.snapshot();
        try {
            if (current==null) o.put("connection","cooldown").put("presence","unknown")
                .put("result","unknown").put("mode","unknown").put("error",reason)
                .put("service_active","unknown").put("events",0).put("age",JSONObject.NULL).put("confidence",JSONObject.NULL);
            o.put("cpu_percent_core",GUARD.percent).put("cooldown_ms",GUARD.remaining(SystemClock.elapsedRealtime()));
        } catch (org.json.JSONException ignored) {}
        return o;
    }
}
/** Read-only adapter for the HDS Binder ABI inspected on cronos. No control methods. */
final class HdsClient {
 private static final String PREFIX="com.amazon.knight.hds.";
 private final Context context;
 private final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new ArrayBlockingQueue<Runnable>(8),new ThreadPoolExecutor.DiscardPolicy());
 private volatile boolean stopped;private boolean bound;private IBinder remote;
 private volatile String connection="starting",mode="unknown",status="unknown",error="";
 private volatile Float confidence;private volatile long received,eventMs,sourceMs,utcMs,count;
 private final Binder callback=new Binder(){
  @Override protected boolean onTransact(int code,Parcel data,Parcel reply,int flags)throws RemoteException{
   if(code==INTERFACE_TRANSACTION){if(reply!=null)reply.writeString(PREFIX+"IHDClient");return true;}
   if(code!=1)return super.onTransact(code,data,reply,flags);
   data.enforceInterface(PREFIX+"IHDClient");IBinder event=data.readStrongBinder();
   if(!stopped)worker.execute(()->read(event));
   if(reply!=null)reply.writeNoException();return true;
  }
 };
 private final ServiceConnection binding=new ServiceConnection(){
  public void onServiceConnected(ComponentName name,IBinder service){remote=service;connection="connected";worker.execute(()->{try{client(service,1);}catch(Exception e){connection="error";}});}
  public void onServiceDisconnected(ComponentName name){
   remote=null;connection="disconnected";received=0;
   HumanDetection.serviceLost(HdsClient.this);
  }
 };
 HdsClient(Context c){context=c;}
 public void start(){
  if(context.checkSelfPermission(PREFIX+"permission.GET_HUMAN_PRESENCE_EVENTS")!=PackageManager.PERMISSION_GRANTED){connection="permission_denied";return;}
  try{bound=context.bindService(new Intent().setComponent(new ComponentName("com.amazon.knight.hds",PREFIX+"HDClientService")),binding,Context.BIND_AUTO_CREATE);if(!bound)connection="indisponible";}
  catch(RuntimeException e){connection="indisponible";}
 }
 private void client(IBinder b,int code)throws Exception{Parcel d=Parcel.obtain(),r=Parcel.obtain();try{d.writeInterfaceToken(PREFIX+"IHDClientService");d.writeStrongBinder(callback);if(!b.transact(code,d,r,0))throw new RemoteException();r.readException();}finally{d.recycle();r.recycle();}}
 private static Object get(IBinder b,String type,int code,int format)throws Exception{
  if(b==null)return null;Parcel d=Parcel.obtain(),r=Parcel.obtain();try{d.writeInterfaceToken(PREFIX+type);if(!b.transact(code,d,r,0))throw new RemoteException();r.readException();if(format==0)return r.readStrongBinder();if(format==1)return r.readString();if(format==2)return Long.valueOf(r.readLong());return Float.valueOf(r.readFloat());}finally{d.recycle();r.recycle();}
 }
 private void read(IBinder event){try{
  IBinder state=(IBinder)get(event,"IHDEvent",1,0),presence=(IBinder)get(event,"IHDEvent",2,0);
  String nextMode=(String)get(state,"IHDState",1,1),nextStatus=(String)get(presence,"IPresenceStatus",1,1);
  String nextError=(String)get(presence,"IPresenceStatus",2,1);Float nextConfidence=(Float)get(presence,"IPresenceStatus",3,3);
  Long em=(Long)get(event,"IHDEvent",3,2),sm=(Long)get(presence,"IPresenceStatus",4,2),um=(Long)get(presence,"IPresenceStatus",5,2);
  mode=nextMode==null?"unknown":nextMode;status=nextStatus==null?"unknown":nextStatus;
  error=nextError==null?"":nextError.substring(0,Math.min(240,nextError.length()));
  confidence=nextConfidence!=null&&!Float.isNaN(nextConfidence)&&!Float.isInfinite(nextConfidence)?nextConfidence:null;
  eventMs=em==null?0:em;sourceMs=sm==null?0:sm;utcMs=um==null?0:um;count++;received=SystemClock.elapsedRealtime();connection="connected";
 }catch(Exception e){connection="read_error";received=0;}}
 public String presence(){
  long age=received==0?-1:SystemClock.elapsedRealtime()-received;
  boolean fresh=!stopped&&age>=0&&age<120000&&"connected".equals(connection)&&!"DISABLED".equals(mode);
  return fresh&&"PRESENCE_DETECTED".equals(status)?"ON":fresh&&("PRESENCE_ABSENT".equals(status)||"ABSENCE_DETECTED".equals(status))?"OFF":"unknown";
 }
 public JSONObject snapshot(){JSONObject o=new JSONObject();try{
  long age=received==0?-1:(SystemClock.elapsedRealtime()-received)/1000;
  boolean running=false;
  android.app.ActivityManager am=(android.app.ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);
  for(android.app.ActivityManager.RunningServiceInfo service:am.getRunningServices(200))if("com.amazon.knight.hds".equals(service.service.getPackageName()))running=true;
  o.put("service_active",running?"ON":"OFF");
  boolean fresh=age>=0&&age<120&&"connected".equals(connection)&&!"DISABLED".equals(mode);
  String occupancy=presence();
  o.put("connection",connection).put("mode",mode).put("result",status).put("presence",occupancy)
   .put("confidence",fresh&&confidence!=null?confidence:JSONObject.NULL).put("error",error.isEmpty()?"none":error)
   .put("age",age<0?JSONObject.NULL:age).put("events",count).put("event_ms",eventMs==0?JSONObject.NULL:eventMs)
   .put("source_ms",sourceMs==0?JSONObject.NULL:sourceMs).put("utc_ms",utcMs==0?JSONObject.NULL:utcMs);
 }catch(Exception ignored){}return o;}
 public void stop(){stopped=true;if(bound){try{context.unbindService(binding);}catch(RuntimeException ignored){}bound=false;}final IBinder b=remote;remote=null;connection="disconnected";worker.getQueue().clear();if(b!=null)worker.execute(()->{try{client(b,2);}catch(Exception ignored){}});worker.shutdown();}
}
