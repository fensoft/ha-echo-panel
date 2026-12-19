import com.fensoft.echopanel.PanelPolicy;
public class PanelPolicyTest {
 public static void main(String[] args){
  if(!PanelPolicy.night(23,22,7)||!PanelPolicy.night(2,22,7)||PanelPolicy.night(12,22,7))throw new AssertionError();
  if(PanelPolicy.night(12,8,8)||!PanelPolicy.night(12,8,18))throw new AssertionError();
  if(PanelPolicy.integer("75",1,100)!=75)throw new AssertionError();
  for(String s:new String[]{"0","101","NaN","1.5"})try{PanelPolicy.integer(s,1,100);throw new AssertionError();}catch(IllegalArgumentException ok){}
  if(!PanelPolicy.navigation("http://ha:8123", "/dashboard/room").equals("http://ha:8123/dashboard/room"))throw new AssertionError();
  for(String s:new String[]{"https://evil/page","javascript:alert(1)","//evil/path","/auth/authorize"})try{PanelPolicy.navigation("http://ha:8123",s);throw new AssertionError(s);}catch(IllegalArgumentException ok){}
  System.out.println("PASS: panel schedules, bounded numbers and same-origin navigation");
  com.fensoft.echopanel.PanelQueue queue=new com.fensoft.echopanel.PanelQueue();queue.add("restart","");queue.add("home","");
  if(!queue.poll()[0].equals("restart")||!queue.poll()[0].equals("home")||queue.poll()!=null)throw new AssertionError();
  System.out.println("PASS: remote commands retain FIFO order");
 }
}
