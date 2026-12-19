"""Exercise the production page on the selected Echo; no preference rewrites.
Sends only a time question and Stop; Listen briefly enables normal Alexa listening.
Requires authorized ADB. Run with the existing Python environment.
"""

import pathlib
import subprocess
import time
import re
import os
import xml.etree.ElementTree as ET

ADB = [
    str(
        (
            pathlib.Path(__file__).resolve().parents[2]
            / "work/tools/platform-tools/adb.exe"
        )
    ),
    "-s",
    "G091MK08215501W2",
]


def adb(*args):
    return subprocess.check_output(
        ADB + list(args), stderr=subprocess.STDOUT, timeout=20
    )


def ui():
    adb("shell", "rm", "-f", "/data/local/tmp/echo-alexa-ui.xml")
    result = adb("shell", "uiautomator", "dump", "/data/local/tmp/echo-alexa-ui.xml")
    if b"dumped to:" not in result:
        raise RuntimeError("No fresh UI hierarchy")
    return ET.fromstring(adb("shell", "cat", "/data/local/tmp/echo-alexa-ui.xml"))


def texts(tree):
    return "\n".join(n.get("text", "") for n in tree.iter("node"))


def tap(text):
    tree = ui()
    node = next(
        n
        for n in tree.iter("node")
        if n.get("text") == text and n.get("clickable") == "true"
    )
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))


def wait_text(expected, seconds=35):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        if expected in texts(ui()):
            return
        time.sleep(1)
    raise AssertionError("Missing expected UI status: " + expected)


assert adb("get-state").strip() == b"device", "Authorize USB debugging first"
try:
    adb(
        "shell",
        "am",
        "start",
        "-n",
        "com.fensoft.echopanel/.AlexaActivity",
        "-f",
        "0x14000000",
    )
    wait_text("Service : connecté")
    # ASCII command exercises actual editor and button, not a test-only IPC entry point.
    tree = ui()
    field = next(
        n for n in tree.iter("node") if n.get("class") == "android.widget.EditText"
    )
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", field.get("bounds")))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    adb("shell", "input", "text", "Quelle%sheure%sest-il?")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    tap("Envoyer")
    wait_text("SUCCESS")
    print("PASS: production text editor -> Amazon SUCCESS", flush=True)
    tap("Stop")
    time.sleep(2)
    wait_text("SUCCESS")
    print("PASS: Stop button -> Amazon SUCCESS (no acoustic verification)", flush=True)
    tap("Écouter")
    # A request being sent is not proof of actual microphone listening.
    wait_text("Écoute demandée ici : en cours", 15)
    print("PASS: Amazon callback confirms listening started", flush=True)
    wait_text("Écoute demandée ici : terminée", 60)
    print("PASS: Amazon callback confirms listening ended", flush=True)
    pathlib.Path(os.environ["TEMP"], "echo-alexa-production.png").write_bytes(
        adb("exec-out", "screencap", "-p")
    )
finally:
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    adb("shell", "am", "start", "-n", "com.fensoft.echopanel/.MainActivity")
