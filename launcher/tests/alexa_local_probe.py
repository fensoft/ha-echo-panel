"""Private APK probe: harmless time request, fixed Stop, or brief listening.
Does not read credentials or change preferences. Returns to the dashboard.
"""

import argparse
import pathlib
import subprocess
import time
import os
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser()
parser.add_argument("mode", choices=["text", "fixed", "listen"])
args = parser.parse_args()
adb = [
    str(
        (
            pathlib.Path(__file__).resolve().parents[2]
            / "work/tools/platform-tools/adb.exe"
        )
    ),
    "-s",
    "G091MK08215501W2",
]


def run(*items):
    return subprocess.check_output(adb + list(items), stderr=subprocess.STDOUT)


def evidence():
    run("shell", "rm", "-f", "/data/local/tmp/alexa-probe.xml")
    result = run("shell", "uiautomator", "dump", "/data/local/tmp/alexa-probe.xml")
    if (
        b"UI hierchary dumped to:" not in result
        and b"UI hierarchy dumped to:" not in result
    ):
        return ""
    tree = ET.fromstring(run("shell", "cat", "/data/local/tmp/alexa-probe.xml"))
    return "\n".join(
        n.get("text", "")
        for n in tree.iter("node")
        if n.get("class") == "android.widget.TextView"
    )


try:
    run(
        "shell",
        "am",
        "start",
        "-n",
        "com.fensoft.echopanel/.AlexaTestActivity",
        "-f",
        "0x14000000",
        "--es",
        "probe",
        args.mode,
    )
    for _ in range(5):
        time.sleep(1)
        status_text = evidence()
        if (
            "callback:" in status_text
            or "listen: request accepted" in status_text
            or "SecurityException" in status_text
        ):
            break
    print(status_text)
    path = pathlib.Path(os.environ["TEMP"]) / ("echo-alexa-" + args.mode + ".png")
    path.write_bytes(run("exec-out", "screencap", "-p"))
    assert "SecurityException" not in status_text, "Permission denied"
    if args.mode != "listen":
        assert (
            "callback: onResult [SUCCESS]" in status_text
        ), "No successful Alexa result callback"
    else:
        assert (
            "listen: request accepted" in status_text
        ), "Listening request not accepted"
finally:
    run("shell", "input", "keyevent", "KEYCODE_BACK")
    run("shell", "am", "start", "-n", "com.fensoft.echopanel/.MainActivity")
