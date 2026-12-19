import com.fensoft.echopanel.ComfortPolicy;
public class ComfortPolicyTest {
 public static void main(String[] args){
  if(ComfortPolicy.brightness(0,10,90)!=10||ComfortPolicy.brightness(500,10,90)!=90)throw new AssertionError();
  int previous=0;for(int lux=0;lux<10000;lux+=7){int b=ComfortPolicy.brightness(lux,10,90);if(b<previous||b<10||b>90)throw new AssertionError();previous=b;}
  if(ComfortPolicy.brightness(Float.NaN,10,90)!=10)throw new AssertionError();
  if(!ComfortPolicy.text("  Bonjour  ",200).equals("Bonjour"))throw new AssertionError();
  try{ComfortPolicy.text(new String(new char[201]).replace('\0','x'),200);throw new AssertionError();}catch(IllegalArgumentException ok){}
  System.out.println("PASS: bounded monotonic brightness curve and notification length");
 }
}
