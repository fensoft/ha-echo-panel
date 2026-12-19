import com.fensoft.echopanel.AutoReturnPolicy;
public final class AutoReturnPolicyTest {
 public static void main(String[] args){
  AutoReturnPolicy p=new AutoReturnPolicy();
  check(!p.update(true,true,false,0),"start outside");
  check(!p.update(true,true,false,14999),"no early return");
  check(p.update(true,true,false,15000),"15 seconds");
  check(!p.update(true,true,false,15001),"no repeated launch");
  check(!p.update(true,true,true,16000),"own activity resets");
  check(!p.update(true,true,false,20000),"new departure");
  check(!p.update(true,true,false,34999),"fresh timeout");
  check(!p.update(true,false,false,35000),"sleep resets");
  check(!p.update(true,true,false,60000),"wake starts fresh");
  check(!p.update(false,true,false,75000),"disable cancels");
  check(!p.update(true,true,false,80000),"enable starts fresh");
  check(p.update(true,true,false,95000),"enabled timeout");
  check(!p.update(true,true,true,96000),"settings is in app");
  check(!p.update(true,true,true,120000),"stay in own settings");
  System.out.println("PASS: auto-return boundary, foreground, sleep, disable and retry checks");
 }
 private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
}
