"""Device regression: HTTP recovery, kiosk persistence and idle screensaver.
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


healthy = False
requests = 0


class Page(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        global requests
        requests += 1
        body = (
            b"<html>"
            b"<head>"
            b'<meta name="viewport" content="width=device-width,initial-scale='
            b'1">'
            b"</head>"
            b'<body style="margin:0">'
            b'<button style="width:100px;height:40px;padding:0;border:0">Recov'
            b"ered panel</button>"
            b"</body>"
            b"</html>"
        )
        self.send_response(200 if healthy else 503)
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


def ui():
    adb("shell", "uiautomator", "dump", "/data/local/tmp/echo-panel-ui.xml")
    return ET.fromstring(adb("shell", "cat", "/data/local/tmp/echo-panel-ui.xml"))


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
            ("kiosk", "boolean", "true"),
            ("mqtt_enabled", "boolean", "false"),
            ("idle_minutes", "int", "1"),
        ],
    )
    adb("shell", "am", "start", "-n", "com.fensoft.echopanel/.MainActivity")
    time.sleep(3)
    first = ui()
    print(
        "Initial recovery texts: "
        + str([n.get("text") for n in first.iter("node") if n.get("text")]),
        flush=True,
    )
    assert any("HTTP 503" in n.get("text", "") for n in first.iter("node"))
    healthy = True
    for _ in range(10):
        time.sleep(2)
        tree = ui()
        if not any(
            "nouvelle tentative" in n.get("text", "") for n in tree.iter("node")
        ):
            break
    assert requests >= 2
    assert any(n.get("text") == "Recovered panel" for n in tree.iter("node"))
    assert not any("HTTP 503" in n.get("text", "") for n in tree.iter("node"))
    print(
        "PASS: HTTP 503 offline banner and automatic recovery to HTTP 200", flush=True
    )
    adb("shell", "am", "force-stop", "com.fensoft.echopanel")
    adb("shell", "am", "start", "-n", "com.fensoft.echopanel/.MainActivity")
    time.sleep(3)
    tree = ui()
    assert not any(n.get("text") == "Applis" for n in tree.iter("node"))
    print("PASS: kiosk remains enabled after process restart", flush=True)
    time.sleep(62)
    tree = ui()
    assert any(
        n.get("content-desc", "").startswith("Économiseur") for n in tree.iter("node")
    )
    adb("shell", "input", "tap", "450", "250")
    time.sleep(1)
    tree = ui()
    assert not any(
        n.get("content-desc", "").startswith("Économiseur") for n in tree.iter("node")
    )
    assert not any(n.get("text") == "Applis" for n in tree.iter("node"))
    print(
        "PASS: idle clock appears, touch returns to dashboard, kiosk stays enabled",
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
