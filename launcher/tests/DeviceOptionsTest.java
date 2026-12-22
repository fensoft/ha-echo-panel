import com.fensoft.echopanel.DeviceOptions;
public class DeviceOptionsTest {
 public static void main(String[] args) {
  if(DeviceOptions.webDebug("ON",false)!=Boolean.TRUE || DeviceOptions.webDebug("OFF",false)!=Boolean.FALSE
      || DeviceOptions.webDebug("ON",true)!=null || DeviceOptions.webDebug("1",false)!=null) throw new AssertionError();
  if (!DeviceOptions.broker("192.168.1.2",1883,false).equals("tcp://192.168.1.2:1883")) throw new AssertionError();
  if (!DeviceOptions.broker("mqtt.example",8883,true).equals("ssl://mqtt.example:8883")) throw new AssertionError();
  for(String host : new String[]{"", "user:pass@host", "https://host", "bad host", "host/path"}) {
   try { DeviceOptions.broker(host,1883,false); throw new AssertionError(host); } catch(IllegalArgumentException ok) {}
  }
  try { DeviceOptions.broker("host",65536,false); throw new AssertionError(); } catch(IllegalArgumentException ok) {}
  if (DeviceOptions.kiosk("ON") != Boolean.TRUE || DeviceOptions.kiosk("OFF") != Boolean.FALSE || DeviceOptions.kiosk("oops") != null) throw new AssertionError();
  if(DeviceOptions.scale(175)!=175 || DeviceOptions.scale(120)!=100) throw new AssertionError();
  if(!"OPEN".equals(DeviceOptions.shutter("mCameraLensCoverState=0 mHdmiPlugged=false")))throw new AssertionError();
  if(!"CLOSED".equals(DeviceOptions.shutter("mCameraLensCoverState=1")))throw new AssertionError();
  if(!"unknown".equals(DeviceOptions.shutter("mCameraLensCoverState=-1")))throw new AssertionError();
  if(!"unknown".equals(DeviceOptions.shutter("Permission Denial")))throw new AssertionError();
  if(DeviceOptions.volume("50",15)!=8 || DeviceOptions.volume("0",15)!=0 || DeviceOptions.volume("100",15)!=15) throw new AssertionError();
  for(String value:new String[]{"-1","101","NaN","Infinity","hello"}) {
   try {DeviceOptions.volume(value,15);throw new AssertionError(value);}catch(IllegalArgumentException ok){}
  }
  System.out.println("PASS: MQTT options, kiosk commands, scaling");
 }
}
