"""Device regression: ambient brightness, notifications and weather screensaver.
Temporarily uses a local MQTT broker; restores the original app preferences.
"""

import asyncio
import json
import os
import pathlib
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from amqtt.broker import Broker
import paho.mqtt.client as mqtt

ADB = str(
    (pathlib.Path(__file__).resolve().parents[2] / "work/tools/platform-tools/adb.exe")
)
SERIAL = "G091MK08215501W2"


def adb(*args):
    return subprocess.check_output([ADB, "-s", SERIAL, *args], stderr=subprocess.STDOUT)


PREF = "/data/user/0/com.fensoft.echopanel/shared_prefs/device.xml"
received = {}


def message(client, userdata, mqtt_message):
    received[mqtt_message.topic] = mqtt_message.payload.decode()


def write_preferences(data, destination=PREF):
    temp_path = pathlib.Path(os.environ["TEMP"]) / "echo-mqtt-test-prefs.xml"
    temp_path.write_bytes(data)
    adb("push", str(temp_path), "/data/local/tmp/echo-mqtt-test-prefs.xml")
    adb("shell", "cp /data/local/tmp/echo-mqtt-test-prefs.xml " + destination)
    adb("shell", "chmod 660 " + destination)
    adb("shell", "restorecon " + destination)
    temp_path.unlink()


async def wait_for(check, seconds=25):
    for _ in range(seconds * 2):
        if check():
            return
        await asyncio.sleep(0.5)
    raise AssertionError("Timed out waiting for MQTT evidence")


async def main():
    broker = Broker(
        {
            "listeners": {"default": {"type": "tcp", "bind": "127.0.0.1:18884"}},
            "plugins": {
                "amqtt.plugins.authentication.AnonymousAuthPlugin": {
                    "allow_anonymous": True
                }
            },
        }
    )
    await broker.start()
    monitor = mqtt.Client(mqtt.CallbackAPIVersion.VERSION2)
    monitor.on_message = message
    monitor.connect("127.0.0.1", 18884)
    monitor.subscribe("#", 1)
    monitor.loop_start()
    original = adb("shell", "cat", PREF)
    dashboard_path = PREF.replace("device.xml", "MainActivity.xml")
    original_dashboard = adb("shell", "cat", dashboard_path)
    root = ET.fromstring(original)
    device_id = next(element.text for element in root if element.attrib["name"] == "id")
    base = "echoapps/" + device_id
    original_kiosk = next(
        (
            element.attrib.get("value") == "true"
            for element in root
            if element.attrib["name"] == "kiosk"
        ),
        False,
    )
    original_volume = None
    try:
        adb("shell", "am", "force-stop", "com.fensoft.echopanel")
        adb("reverse", "tcp:18884", "tcp:18884")
        for name, tag, value in [
            ("mqtt_enabled", "boolean", "true"),
            ("host", "string", "127.0.0.1"),
            ("port", "int", "18884"),
            ("username", "string", ""),
            ("password", "string", ""),
            ("tls", "boolean", "false"),
            ("kiosk", "boolean", "true"),
            ("auto_brightness", "boolean", "true"),
            ("auto_min", "int", "20"),
            ("auto_max", "int", "50"),
            ("clock_weather", "boolean", "true"),
        ]:
            for element in list(root):
                if element.attrib["name"] == name:
                    root.remove(element)
            element = ET.SubElement(root, tag, {"name": name})
            if tag == "string":
                element.text = value
            else:
                element.set("value", value)
        write_preferences(ET.tostring(root, encoding="utf-8", xml_declaration=True))
        adb("shell", "am", "start", "-n", "com.fensoft.echopanel/.MainActivity")
        await wait_for(
            lambda: base + "/state" in received
            and json.loads(received[base + "/state"]).get("cpu") is not None
        )
        await wait_for(
            lambda: base + "/panel" in received
            and json.loads(received[base + "/panel"]).get("illuminance") is not None
        )
        info = json.loads(received[base + "/panel"])
        display_dump = adb("shell", "dumpsys", "display").decode()
        backlight = re.search(r"(?m)^\s*mScreenBrightness=(\d+)\s*$", display_dump)
        assert backlight, "No actual display backlight in dumpsys output"
        actual_percent = round(int(backlight.group(1)) * 100 / 255)
        assert abs(info["effective_brightness"] - actual_percent) <= 2, info
        print("PASS: ambient lux and actual display brightness:", info, flush=True)
        await wait_for(lambda: base + "/human" in received)
        print("HDS:", received[base + "/human"], flush=True)
        for key in [
            "illuminance",
            "effective_brightness",
            "human_connection",
            "human_mode",
            "human_events",
        ]:
            assert (
                "homeassistant/sensor/" + device_id + "/" + key + "/config" in received
            ), key
        monitor.publish(
            base + "/notify/set",
            json.dumps(
                {"title": "Test MQTT", "message": "Notification de test", "seconds": 15}
            ),
            1,
        )
        await wait_for(lambda: received.get(base + "/command_result") == "notify: OK")
        adb("shell", "uiautomator", "dump", "/data/local/tmp/echo-test-ui.xml")
        xml = ET.fromstring(adb("shell", "cat", "/data/local/tmp/echo-test-ui.xml"))
        assert any(
            "Notification de test" in n.get("text", "") for n in xml.iter("node")
        )
        await asyncio.sleep(16)
        adb("shell", "uiautomator", "dump", "/data/local/tmp/echo-test-ui.xml")
        xml = ET.fromstring(adb("shell", "cat", "/data/local/tmp/echo-test-ui.xml"))
        assert not any(
            "Notification de test" in n.get("text", "") for n in xml.iter("node")
        )
        print(
            "PASS: bounded notification displayed then dismissed automatically",
            flush=True,
        )
        monitor.publish(base + "/weather/set", "18 °C — Ciel clair", 1)
        await wait_for(lambda: received.get(base + "/command_result") == "weather: OK")
        monitor.publish(base + "/screensaver/set", "PRESS", 1)
        await wait_for(
            lambda: json.loads(received[base + "/panel"])["screensaver"] == "ON"
        )
        adb("shell", "uiautomator", "dump", "/data/local/tmp/echo-test-ui.xml")
        xml = ET.fromstring(adb("shell", "cat", "/data/local/tmp/echo-test-ui.xml"))
        assert any("Ciel clair" in n.get("text", "") for n in xml.iter("node"))
        temp_path = pathlib.Path(os.environ["TEMP"]) / "echo-comfort-clock.png"
        temp_path.write_bytes(adb("exec-out", "screencap", "-p"))
        adb("shell", "input", "tap", "450", "250")
        await wait_for(
            lambda: json.loads(received[base + "/panel"])["screensaver"] == "OFF"
        )
        print("PASS: weather clock, screensaver state and touch dismissal", flush=True)
        assert received.get(base + "/kiosk/state") == "ON"
        monitor.publish(
            base + "/notify/set",
            json.dumps({"message": "must not appear", "seconds": 999}),
            1,
        )
        await wait_for(
            lambda: received.get(base + "/command_result", "").startswith("notify:")
            and received.get(base + "/command_result") != "notify: OK"
        )
        print("PASS: invalid notification rejected; kiosk remained enabled", flush=True)

    finally:
        adb("shell", "input", "keyevent", "KEYCODE_WAKEUP")
        if original_volume is not None:
            monitor.publish(base + "/volume/set", str(original_volume), 1)
            await asyncio.sleep(1)
        adb("shell", "am", "force-stop", "com.fensoft.echopanel")
        write_preferences(original)
        write_preferences(original_dashboard, dashboard_path)
        adb("reverse", "--remove", "tcp:18884")
        adb("shell", "rm", "/data/local/tmp/echo-mqtt-test-prefs.xml")
        adb("shell", "am", "start", "-n", "com.fensoft.echopanel/.MainActivity")
        monitor.loop_stop()
        monitor.disconnect()
        await broker.shutdown()
        print("Restored original device settings; local broker stopped", flush=True)


asyncio.run(main())
