"""Device regression: MQTT discovery, telemetry, controls and kiosk persistence.
Temporarily uses a local MQTT broker; restores preferences and audio volume.
"""

import asyncio
import json
import os
import pathlib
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
            ("kiosk", "boolean", "false"),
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
        for kind in ["cpu", "web_cpu", "ram", "kiosk", "web_debug"]:
            topic = (
                "homeassistant/"
                + ("switch" if kind in ("kiosk", "web_debug") else "sensor")
                + "/"
                + device_id
                + "/"
                + kind
                + "/config"
            )
            assert json.loads(received[topic])["device"]["identifiers"] == [device_id]
        assert received[base + "/web_debug/state"] == "OFF"
        for command in ("ON", "OFF"):
            monitor.publish(base + "/web_debug/set", command, 1)
            await wait_for(lambda: received.get(base + "/web_debug/state") == command)
            pid = adb("shell", "pidof", "com.fensoft.echopanel").strip()
            sockets = adb("shell", "cat", "/proc/net/unix")
            assert (b"webview_devtools_remote_" + pid in sockets) == (command == "ON")
        state = json.loads(received[base + "/state"])
        assert 0 <= state["cpu"] <= 100 and 0 <= state["ram"] <= 100
        assert state["web_cpu"] is None or 0 <= state["web_cpu"] <= 100
        print(
            "PASS: discovery, WebView debug toggle and CPU/WebView/RAM percentages",
            flush=True,
        )
        await wait_for(
            lambda: base + "/volume/state" in received
            and base + "/shutter/state" in received
        )
        assert (
            json.loads(
                received["homeassistant/number/" + device_id + "/volume/config"]
            )["max"]
            == 100
        )
        assert (
            json.loads(
                received["homeassistant/binary_sensor/" + device_id + "/shutter/config"]
            )["name"]
            == "Camera shutter"
        )
        assert received[base + "/shutter/state"] in ("OPEN", "CLOSED")
        original_volume = int(received[base + "/volume/state"])
        target = max(0, original_volume - 10) if original_volume else 3
        monitor.publish(base + "/volume/set", str(target), 1)
        await wait_for(lambda: abs(int(received[base + "/volume/state"]) - target) <= 2)
        monitor.publish(base + "/volume/set", str(original_volume), 1)
        await wait_for(lambda: int(received[base + "/volume/state"]) == original_volume)
        print(
            "PASS: volume get/set and restoration; physical shutter: "
            + received[base + "/shutter/state"],
            flush=True,
        )
        diagnostic = json.loads(received[base + "/diagnostics"])
        assert diagnostic["uptime"] > 0 and diagnostic["storage"] > 0
        print(
            "PASS: diagnostics received; Wi-Fi: " + str(diagnostic.get("wifi")),
            flush=True,
        )
        monitor.publish(base + "/brightness/set", "70", 1)
        await wait_for(lambda: received.get(base + "/brightness/state") == "70")
        monitor.publish(base + "/screen/set", "OFF", 1)
        await wait_for(lambda: received.get(base + "/screen/state") == "OFF")
        monitor.publish(base + "/screen/set", "ON", 1)
        await wait_for(lambda: received.get(base + "/screen/state") == "ON")
        print("PASS: brightness set and physical screen OFF/ON feedback", flush=True)
        for command, payload in [
            ("page", "/"),
            ("reload", "PRESS"),
            ("restart", "PRESS"),
            ("alexa", "PRESS"),
            ("home", "PRESS"),
        ]:
            monitor.publish(base + "/" + command + "/set", payload, 1)
            await wait_for(
                lambda: received.get(base + "/command_result") == command + ": OK"
            )
        print(
            "PASS: MQTT navigation, reload, restart, Alexa and dashboard commands",
            flush=True,
        )
        monitor.publish(base + "/kiosk/set", "OFF", 1, retain=True)
        await wait_for(lambda: received.get(base + "/kiosk/state") == "OFF")
        monitor.publish(base + "/kiosk/set", "ON", 1)
        await wait_for(lambda: received.get(base + "/kiosk/state") == "ON")
        adb("shell", "uiautomator", "dump", "/data/local/tmp/echo-test-ui.xml")
        xml = ET.fromstring(adb("shell", "cat", "/data/local/tmp/echo-test-ui.xml"))
        assert not any(n.get("text") == "Applis" for n in xml.iter("node"))
        print("PASS: MQTT ON hides toolbar", flush=True)
        adb("shell", "am", "force-stop", "com.fensoft.echopanel")
        received.pop(base + "/kiosk/state", None)
        adb("shell", "am", "start", "-n", "com.fensoft.echopanel/.MainActivity")
        await wait_for(lambda: received.get(base + "/kiosk/state") == "ON")
        print(
            "PASS: kiosk persists across restart despite stale retained OFF command",
            flush=True,
        )
        adb("shell", "input", "swipe", "10", "10", "10", "10", "1500")
        await wait_for(lambda: received.get(base + "/kiosk/state") == "OFF")
        print("PASS: local long-press exits kiosk and reports OFF", flush=True)
        monitor.publish(base + "/kiosk/set", "ON", 1)
        await wait_for(lambda: received.get(base + "/kiosk/state") == "ON")
        monitor.publish(base + "/kiosk/set", "OFF", 1)
        await wait_for(lambda: received.get(base + "/kiosk/state") == "OFF")
        adb("shell", "am", "start", "-n", "com.amazon.paladin/.app.MMLauncherActivity")
        received.pop(base + "/state", None)
        await wait_for(lambda: base + "/state" in received)
        print(
            "PASS: MQTT OFF acknowledged; telemetry continues in Alexa Home", flush=True
        )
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
