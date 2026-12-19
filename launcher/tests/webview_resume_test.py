"""Device regression: restore SPA navigation after force-stop and relaunch.
Temporarily replaces dashboard/device preferences; restores exact originals.
"""

import http.server
import threading
import subprocess
import pathlib
import os
import xml.etree.ElementTree as ET
import re
import time

adb_path = str(
    (pathlib.Path(__file__).resolve().parents[2] / "work/tools/platform-tools/adb.exe")
)


def adb(*args):
    return subprocess.check_output(
        [adb_path, "-s", "G091MK08215501W2", *args], stderr=subprocess.STDOUT
    )


class Page(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        body = (
            b"<html>"
            b"<head>"
            b'<meta name="viewport" content="width=device-width,initial-scale='
            b'1">'
            b"</head>"
            b"<body>"
            b'<button style="width:200px;height:60px" onclick="history.pushSta'
            b"te({},String(),String.fromCharCode(47)+String.fromCharCode(114,1"
            b"11,111,109));document.getElementById(String.fromCharCode(115)).t"
            b'extContent=location.pathname">Open room</button>'
            b'<p id="s">'
            b"</p>"
            b'<script>document.getElementById("s").textContent=location.pathna'
            b"me</script>"
            b"</body>"
            b"</html>"
        )
        self.send_response(200)
        self.send_header("Content-Type", "text/html")
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *args):
        pass


server = http.server.ThreadingHTTPServer(("127.0.0.1", 8766), Page)
threading.Thread(target=server.serve_forever, daemon=True).start()
base = "/data/user/0/com.fensoft.echopanel/shared_prefs/"
original = {
    n: adb("shell", "cat", base + n + ".xml") for n in ("device", "MainActivity")
}


def write_preferences(name, data):
    path = pathlib.Path(os.environ["TEMP"]) / "echo-scale-test.xml"
    path.write_bytes(data)
    adb("push", str(path), "/data/local/tmp/echo-scale-test.xml")
    adb("shell", "cp /data/local/tmp/echo-scale-test.xml " + base + name + ".xml")
    adb("shell", "restorecon " + base + name + ".xml")
    path.unlink()


def apply_preferences(name, values):
    root = ET.fromstring(original[name])
    for key, tag, value in values:
        for element in list(root):
            if element.get("name") == key:
                root.remove(element)
        element = ET.SubElement(root, tag, {"name": key})
        if tag == "string":
            element.text = value
        else:
            element.set("value", value)
    write_preferences(name, ET.tostring(root, encoding="utf-8", xml_declaration=True))


try:
    adb("reverse", "tcp:8766", "tcp:8766")
    adb("shell", "am", "force-stop", "com.fensoft.echopanel")
    apply_preferences(
        "MainActivity", [("dashboard_url", "string", "http://127.0.0.1:8766/")]
    )
    apply_preferences(
        "device",
        [
            ("scale", "int", "100"),
            ("kiosk", "boolean", "false"),
            ("mqtt_enabled", "boolean", "false"),
        ],
    )
    adb("shell", "am", "start", "-n", "com.fensoft.echopanel/.MainActivity")
    time.sleep(2)
    adb("shell", "input", "tap", "100", "90")
    time.sleep(2)
    saved = ET.fromstring(adb("shell", "cat", base + "MainActivity.xml"))
    assert (
        next(element.text for element in saved if element.get("name") == "last_page")
        == "http://127.0.0.1:8766/room"
    )
    adb("shell", "am", "force-stop", "com.fensoft.echopanel")
    adb("shell", "am", "start", "-n", "com.fensoft.echopanel/.MainActivity")
    time.sleep(2)
    adb("shell", "uiautomator", "dump", "/data/local/tmp/echo-resume-ui.xml")
    ui = ET.fromstring(adb("shell", "cat", "/data/local/tmp/echo-resume-ui.xml"))
    assert any(n.get("text") == "/room" for n in ui.iter("node"))
    print(
        "PASS: SPA history navigation persisted and restored after force-stop/relaunch",
        flush=True,
    )
finally:
    adb("shell", "am", "force-stop", "com.fensoft.echopanel")
    for n, data in original.items():
        write_preferences(n, data)
    adb("reverse", "--remove", "tcp:8766")
    adb("shell", "rm", "/data/local/tmp/echo-scale-test.xml")
    server.shutdown()
    adb("shell", "am", "start", "-n", "com.fensoft.echopanel/.MainActivity")
    print("Restored dashboard and device settings", flush=True)
