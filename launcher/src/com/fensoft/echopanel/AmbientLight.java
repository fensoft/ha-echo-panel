package com.fensoft.echopanel;
import android.content.Context;
import android.hardware.*;
/** Process-local light sample: never restore an old lux reading after restart. */
public final class AmbientLight implements SensorEventListener {
 private static volatile Float lux;private static int users;
 private final SensorManager manager;private boolean registered;
 private Float ownLux;private long sampled=-1;
 public AmbientLight(Context c){manager=(SensorManager)c.getSystemService(Context.SENSOR_SERVICE);}
 public void start(){if(!registered&&manager!=null){Sensor s=manager.getDefaultSensor(Sensor.TYPE_LIGHT);if(s!=null){registered=manager.registerListener(this,s,SensorManager.SENSOR_DELAY_NORMAL);if(registered)users++;}}}
 public void stop(){if(registered){manager.unregisterListener(this);users--;}registered=false;ownLux=null;sampled=-1;if(users==0)lux=null;}
 /** Re-registration requests an initial sample even from an on-change light sensor. */
 public void refresh(){if(registered){manager.unregisterListener(this);Sensor s=manager.getDefaultSensor(Sensor.TYPE_LIGHT);registered=s!=null&&manager.registerListener(this,s,SensorManager.SENSOR_DELAY_NORMAL);if(!registered){users--;ownLux=null;sampled=-1;if(users==0)lux=null;}}else start();}
 public Float freshValue(long now){return registered&&ownLux!=null&&PresenceLightPolicy.freshLux(ownLux,now,sampled)?ownLux:null;}
 public static Float value(){return lux;}
 public void onSensorChanged(SensorEvent event){float v=event.values[0];if(!Float.isNaN(v)&&!Float.isInfinite(v)&&v>=0){lux=v;ownLux=v;sampled=event.timestamp/1000000L;}}
 public void onAccuracyChanged(Sensor sensor,int accuracy){}
}
