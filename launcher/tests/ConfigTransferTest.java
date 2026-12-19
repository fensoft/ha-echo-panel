import com.fensoft.echopanel.ConfigTransfer;
import org.json.JSONObject;
public final class ConfigTransferTest {
 static JSONObject valid()throws Exception{return new JSONObject("{\"format\":1,\"dashboard_url\":\"http://ha:8123/view\",\"host\":\"mqtt.local\",\"kiosk\":false,\"tls\":false,\"night\":false,\"scale\":150,\"port\":1883,\"brightness\":75,\"idle_minutes\":5,\"night_start\":22,\"night_end\":7,\"night_brightness\":10}");}
 static void reject(String key,Object value)throws Exception{JSONObject o=valid();o.put(key,value);try{ConfigTransfer.validate(o.toString());throw new AssertionError(key);}catch(IllegalArgumentException|org.json.JSONException expected){}}
 public static void main(String[] args)throws Exception{
  ConfigTransfer.validate(valid().toString());
  JSONObject upgraded=ConfigTransfer.validate(valid().toString());
  if(!"en".equals(upgraded.optString("language")))throw new AssertionError("old exports default to English");
  for(String language:new String[]{"system","fr","en"})if(!language.equals(ConfigTransfer.validate(valid().put("language",language).toString()).getString("language")))throw new AssertionError("language lost");
  reject("language","de");reject("language",true);reject("language",JSONObject.NULL);
  if(upgraded.getBoolean("presence_auto"))throw new AssertionError("old exports must not activate screen automation");
  reject("presence_auto","true");
  if(!upgraded.getBoolean("clock_date")||upgraded.getBoolean("auto_brightness")||upgraded.getInt("auto_max")!=100)throw new AssertionError("old exports need compatible defaults");
  reject("auto_min",101);reject("clock_size",73);reject("clock_color",3);reject("clock_weather","true");
  JSONObject inverted=valid().put("auto_min",90).put("auto_max",20);
  try{ConfigTransfer.validate(inverted.toString());throw new AssertionError("inverted brightness");}catch(IllegalArgumentException expected){}
  reject("format",2);reject("dashboard_url","javascript:alert(1)");reject("host","user:password@broker");reject("scale",120);reject("brightness",0);reject("night_start",24);reject("port",65536);reject("idle_minutes",-1);reject("kiosk","true");reject("brightness",25.5);
  System.out.println("PASS: configuration schema, URLs, bounds and strict types (11 checks)");
 }
}
