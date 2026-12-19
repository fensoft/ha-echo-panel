import com.fensoft.echopanel.AlexaPolicy;
public final class AlexaPolicyTest {
 private static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  check("Bonjour".equals(AlexaPolicy.command("  Bonjour  ")));
  check(AlexaPolicy.command(" \n ")==null);
  check(AlexaPolicy.command(null)==null);
  check(AlexaPolicy.command(new String(new char[501]).replace('\0','x'))==null);
  check(AlexaPolicy.command("bonjour\u0000")==null);
  check("Stop".equals(AlexaPolicy.mqtt("alexa_stop","PRESS",false)));
  check(AlexaPolicy.mqtt("alexa_stop","PRESS",true)==null);
  check(AlexaPolicy.mqtt("alexa_stop","anything",false)==null);
  check(AlexaPolicy.mqtt("alexa_command","Bonjour",true)==null);
  check(AlexaPolicy.mqtt("alexa","PRESS",false)==null);
  AlexaPolicy.Request r=new AlexaPolicy.Request();long old=r.begin(100);
  check(!r.expire(30100-1));check(r.expire(30100));
  check(!r.finish(old,"success"));
  long next=r.begin(40000);check(!r.finish(old,"error"));
  check(r.finish(next,"success"));check(!r.expire(999999));
  check("success".equals(r.state()));
  AlexaPolicy.Pending p=new AlexaPolicy.Pending();long a=p.begin();
  check(a>0);check(p.begin()==0);check(p.end(a));
  long b=p.begin();check(!p.end(a));check(p.active());
  p.invalidate();check(!p.end(b));check(!p.active());
  check(p.begin()>b);
  System.out.println("AlexaPolicyTest passed (validation, replay, timeout, late callbacks)");
 }
}
