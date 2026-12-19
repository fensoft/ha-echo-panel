package com.fensoft.echopanel;
/** Monotonic-time policy. Unknown detection is never treated as absence. */
public final class PresenceLightPolicy {
 public enum Mode { NORMAL, DIM, SLEEP }
 private long absent=-1,dark=-1,bright=-1,window=-1;
 private float minimum,windowMax;private Mode mode=Mode.NORMAL;
 public PresenceLightPolicy(float learned){minimum=valid(learned)&&learned<=3?learned:3;}
 private static boolean valid(float v){return !Float.isNaN(v)&&!Float.isInfinite(v)&&v>=0;}
 public static boolean freshLux(float lux,long now,long sampled){return valid(lux)&&sampled>=0&&now>=sampled&&now-sampled<60000;}
 public static final class ScreenOwner {
  private boolean owned;private long wakeUntil=-1;
  public boolean owns(){return owned;}
  public void sleep(){owned=true;wakeUntil=-1;}
  public void wake(long now){owned=false;wakeUntil=now+5000;}
  public boolean waking(long now){return wakeUntil>=0&&now<wakeUntil;}
  public boolean screenOn(long now){if(waking(now))return false;manual();return true;}
  public void manual(){owned=false;wakeUntil=-1;}
 }
 public float minimum(){return minimum;}
 public void touch(){absent=dark=bright=window=-1;mode=Mode.NORMAL;}
 public Mode update(long now,boolean enabled,boolean dashboard,String presence,Float lux){
  if(!enabled||!dashboard){touch();return mode;}
  boolean light= lux!=null&&valid(lux);
  if(mode==Mode.NORMAL&&light){
   if(window<0){window=now;windowMax=lux;}else windowMax=Math.max(windowMax,lux);
   if(now-window>=30000){minimum=Math.min(minimum,windowMax);window=now;windowMax=lux;}
  }else window=-1;
  if(!"OFF".equals(presence)){absent=dark=bright=-1;mode=Mode.NORMAL;return mode;}
  if(absent<0)absent=now;
  if(light&&lux<=minimum){if(dark<0)dark=now;}else dark=-1;
  if(now-absent<300000){mode=Mode.NORMAL;return mode;}
  if(mode==Mode.SLEEP&&light){
   if(lux>minimum+2){if(bright<0)bright=now;if(now-bright>=30000){mode=Mode.DIM;bright=-1;}}
   else bright=-1;
   return mode;
  }
  mode=light&&dark>=0&&now-dark>=30000?Mode.SLEEP:Mode.DIM;return mode;
 }
}
