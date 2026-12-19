import com.fensoft.echopanel.PresenceLightPolicy;
public final class PresenceLightPolicyTest {
 static void eq(Object expected,Object actual){if(!expected.equals(actual))throw new AssertionError(expected+" != "+actual);}
 static PresenceLightPolicy.Mode step(PresenceLightPolicy p,long t,String h,Float lux){return p.update(t,true,true,h,lux);}
 public static void main(String[] args){
  PresenceLightPolicy p=new PresenceLightPolicy(3);
  eq(PresenceLightPolicy.Mode.NORMAL,step(p,0,"OFF",10f));
  eq(PresenceLightPolicy.Mode.NORMAL,step(p,299999,"OFF",10f));
  eq(PresenceLightPolicy.Mode.DIM,step(p,300000,"OFF",10f));
  eq(PresenceLightPolicy.Mode.NORMAL,step(p,300001,"unknown",0f));
  eq(PresenceLightPolicy.Mode.NORMAL,step(p,300002,"OFF",0f));
  p=new PresenceLightPolicy(3);step(p,0,"OFF",3f);step(p,30000,"OFF",3f);
  eq(PresenceLightPolicy.Mode.SLEEP,step(p,300000,"OFF",3f));
  eq(PresenceLightPolicy.Mode.SLEEP,step(p,300001,"OFF",4f));
  eq(PresenceLightPolicy.Mode.SLEEP,step(p,300002,"OFF",6f));
  eq(PresenceLightPolicy.Mode.DIM,step(p,330002,"OFF",6f));
  eq(PresenceLightPolicy.Mode.NORMAL,step(p,330003,"ON",0f));
  step(p,330004,"OFF",0f);p.touch();
  eq(PresenceLightPolicy.Mode.NORMAL,step(p,630004,"OFF",0f));
  eq(PresenceLightPolicy.Mode.NORMAL,p.update(940004,false,true,"OFF",0f));
  eq(PresenceLightPolicy.Mode.NORMAL,p.update(940005,true,false,"OFF",0f));
  p=new PresenceLightPolicy(3);step(p,0,"ON",1f);step(p,15000,"ON",2f);step(p,30000,"ON",1f);eq(2f,p.minimum());
  step(p,60000,"ON",100f);step(p,90000,"ON",100f);eq(2f,p.minimum());
  p=new PresenceLightPolicy(3);step(p,0,"ON",0f);step(p,30000,"ON",null);step(p,30001,"ON",0f);eq(3f,p.minimum());
  p=new PresenceLightPolicy(Float.NaN);eq(3f,p.minimum());
  step(p,0,"OFF",Float.NaN);eq(PresenceLightPolicy.Mode.DIM,step(p,300000,"OFF",Float.NaN));
  PresenceLightPolicy.ScreenOwner owner=new PresenceLightPolicy.ScreenOwner();
  eq(false,owner.owns());owner.sleep();eq(true,owner.owns());
  owner.wake(100);eq(false,owner.owns());eq(false,owner.screenOn(101));eq(true,owner.waking(102));
  eq(true,owner.screenOn(6000));eq(false,owner.waking(6001));
  owner.sleep();owner.manual();eq(false,owner.owns());
  eq(false,new PresenceLightPolicy.ScreenOwner().owns());
  eq(true,PresenceLightPolicy.freshLux(1f,60000,1000));
  eq(false,PresenceLightPolicy.freshLux(1f,62000,1000));
  eq(false,PresenceLightPolicy.freshLux(1f,0,-1));
  eq(false,PresenceLightPolicy.freshLux(Float.NaN,2000,1000));
  System.out.println("PASS: absence boundary, unknown presence, manual override, darkness hysteresis and calibration");
 }
}
