"""Device regression: measure a 100 CSS-pixel button at every configured scale.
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
            b'<body style="margin:0">'
            b'<button style="width:100px;height:40px;padding:0;border:0">Scale'
            b" probe</button>"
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


widths = []
try:
    adb("reverse", "tcp:8766", "tcp:8766")
    for scale in (100, 125, 150, 175):
        adb("shell", "am", "force-stop", "com.fensoft.echopanel")
        apply_preferences(
            "MainActivity", [("dashboard_url", "string", "http://127.0.0.1:8766/")]
        )
        apply_preferences(
            "device",
            [
                ("scale", "int", str(scale)),
                ("kiosk", "boolean", "false"),
                ("mqtt_enabled", "boolean", "false"),
            ],
        )
        adb("shell", "am", "start", "-n", "com.fensoft.echopanel/.MainActivity")
        time.sleep(2)
        adb("shell", "uiautomator", "dump", "/data/local/tmp/echo-scale-ui.xml")
        ui = ET.fromstring(adb("shell", "cat", "/data/local/tmp/echo-scale-ui.xml"))
        probe = next(n for n in ui.iter("node") if n.get("text") == "Scale probe")
        x, y, x2, y2 = map(int, re.findall(r"\d+", probe.get("bounds")))
        widths.append(x2 - x)
        print(str(scale) + "%: browser button width " + str(x2 - x) + "px", flush=True)
    assert all(
        abs(w - widths[0] * s / 100) < 3 for w, s in zip(widths, (100, 125, 150, 175))
    ), widths
    print("PASS: web content scales at all four sizes", flush=True)
finally:
    adb("shell", "am", "force-stop", "com.fensoft.echopanel")
    for n, data in original.items():
        write_preferences(n, data)
    adb("reverse", "--remove", "tcp:8766")
    adb("shell", "rm", "/data/local/tmp/echo-scale-test.xml")
    server.shutdown()
    adb("shell", "am", "start", "-n", "com.fensoft.echopanel/.MainActivity")
    print("Restored dashboard and device settings", flush=True)
