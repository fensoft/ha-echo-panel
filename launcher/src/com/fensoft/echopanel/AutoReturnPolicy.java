package com.fensoft.echopanel;

/** Monotonic, continuous time outside the application. */
public final class AutoReturnPolicy {
 private long awaySince=-1;
 public boolean update(boolean enabled,boolean usableScreen,boolean inApp,long now){
  if(!enabled||!usableScreen||inApp){awaySince=-1;return false;}
  if(awaySince<0||now<awaySince){awaySince=now;return false;}
  if(now-awaySince<15000)return false;
  awaySince=now; // Rate-limit attempts if Android refuses a launch.
  return true;
 }
}
