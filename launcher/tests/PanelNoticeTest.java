import com.fensoft.echopanel.PanelNotice;
public final class PanelNoticeTest {
 static void reject(String value)throws Exception{try{PanelNotice.validate(value);throw new AssertionError(value);}catch(IllegalArgumentException|org.json.JSONException expected){}}
 public static void main(String[] args)throws Exception{
  if(PanelNotice.validate("{\"message\":\"Bonjour\"}").getInt("seconds")!=10)throw new AssertionError();
  reject("{\"message\":\"\"}");reject("{\"message\":3}");reject("{\"message\":\"x\",\"seconds\":0}");reject("{\"message\":\"x\",\"seconds\":121}");reject("{\"message\":\"x\",\"seconds\":1.5}");reject("{\"message\":\"x\",\"title\":false}");
  System.out.println("PASS: notification bounds, defaults and strict types");
 }
}
