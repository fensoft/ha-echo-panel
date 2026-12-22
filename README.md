# Echo Panel — installation and setup

Echo Panel is a web browser, app launcher and MQTT companion for
Echo Show 5 (2nd generation). The browser can display any HTTP/HTTPS web page:
a website, dashboard or local web app. **Home Assistant is optional**, not a
requirement for browsing. Page compatibility depends on the device’s WebView.
Amazon Alexa Home stays installed.
While the dashboard or its built-in clock is visible, Echo Panel prevents
Amazon's idle clock from taking over. Other apps keep their normal sleep
settings. Explicit screen-off commands still apply.
Documentation is English; the native application supports English and French.

APK: `echo-panel.apk`. Package: `com.fensoft.echopanel`.

## Diagnostics on Echo Show 5 (2nd gen)

Enable **Débogage Chromium** under the Echo Show device's configuration in
Home Assistant to inspect the dashboard at `chrome://inspect/#devices` over
authorized USB ADB. Turn it off after use: DevTools can read and modify the
signed-in page. The switch defaults to OFF on process or MQTT service restart.
Send non-retained ON/OFF to `echoapps/<id>/web_debug/set`; the applied state
is published to `echoapps/<id>/web_debug/state`. CPU monitoring is independent.

Echo Panel shares one HDS subscription. With DUMP granted it checks Fire OS
CPU reports every 10 seconds. Reports can be several minutes apart. A fresh
average of at least 90% of one core over at least 60 seconds, or losing the
service connection, suspends the subscription for five minutes. Presence is
unknown during that time. MQTT `human` includes `cpu_percent_core` (-1 when
unavailable) and `cooldown_ms`. Check `adb logcat -s EchoHDS EchoHDSWatch`.

Amazon ECS may keep detection active independently. For device-wide intervention
on this Fire OS build, run the optional shell monitor from the repo root:

```powershell
adb push launcher/hds-watch.sh /data/local/tmp/echo-hds.sh
adb shell 'nohup sh /data/local/tmp/echo-hds.sh </dev/null >/data/local/tmp/echo-hds.log 2>&1 &'
```

While Echo Panel runs, this samples HDS process CPU every 10 seconds and
force-stops only com.amazon.knight.hds after 60 continuous seconds at or above
90% of a core. This interrupts Amazon presence features too. It waits five
minutes before monitoring again; Amazon may restart HDS sooner. The shell
monitor ends at reboot. To stop it earlier, verify the PID in
`/data/local/tmp/echo-hds.pid` belongs to the monitor before sending TERM.

The MQTT topic `echoapps/<id>/state` includes `web_cpu` (Home Assistant
**CPU WebView**), the dashboard renderer's share of total CPU capacity,
and `web_cpu_age_s`, the sample age in seconds. One busy core is 25% on
the four-core Show. Missing or expired measurements are null, not zero.
For 10-second samples until reboot, run this optional read-only sampler:

```powershell
adb push launcher/web-cpu.sh /data/local/tmp/echo-web-cpu.sh
adb shell 'nohup sh /data/local/tmp/echo-web-cpu.sh </dev/null >/data/local/tmp/echo-web-cpu.log 2>&1 &'
```

Without a recent sample, Echo Panel uses the Fire OS CPU report for the
same renderer PID (DUMP required, maximum report age ten minutes).

## Screenshots

Captured on an Echo Show 5 (2nd generation), with the app in English.

### Display settings

Language and interface scaling, with sidebar navigation and the icon toolbar.

![Display settings with language, scaling, sidebar navigation and icon toolbar](docs/screenshots/display.png)

### Screensaver settings

Clock, date and optional Home Assistant weather settings.

![Screensaver settings with date, weather and clock controls](docs/screenshots/screensaver.png)

### Permission checks

The Device → Perm page shows the actual grants and setup status for the installed app.
This example shows a provisioned device; results depend on your installation.

![Permission checks showing granted HDS, Alexa, DUMP and Home setup](docs/screenshots/permissions.png)

## Prerequisites

- **Echo Show 5 (2nd generation / CRONOS)** running Fire OS. Validated on
  `NS65751/8892` / Android 7.1.2; other versions are unvalidated.
- **Linux computer with `adb` on `PATH`** and authorized access to the Echo.
- **USB data cable and the Echo's normal power supply.**
- **GitHub-built `echo-panel.apk`**, signed with the same key for updates.
- **A web page reachable from the Echo**, using an `http://` or `https://` URL.
  Home Assistant is one option, not a prerequisite.
- **System/privileged app provisioning** with matching Home priority and these
  protected permissions:
  - `com.amazon.knight.hds.permission.GET_HUMAN_PRESENCE_EVENTS`
  - `amazon.speech.permission.SEND_DATA_TO_ALEXA`
  - `amazon.permission.TEXT_TO_ALEXA`

## 1. Root required

Follow this [guide](https://github.com/bboe/firebreak).

## 2. Download the APK and select the device

Download the GitHub-built `echo-panel.apk` (extract it if provided in an artifact ZIP).
Open a Linux terminal in the folder containing the APK. `adb` must be on your
`PATH`; no Java, Android SDK build tools, or local build is needed.

```bash
adb devices -l
SERIAL='REPLACE_WITH_YOUR_ECHO_SERIAL'
```

Continue only if the selected device is listed as `device` (authorized).

## 3. Install and grant required permissions

Run in order; stop if any command fails. `install -r` must report `Success`.

```bash
adb -s "$SERIAL" install -r ./echo-panel.apk
adb -s "$SERIAL" shell pm grant com.fensoft.echopanel android.permission.DUMP
adb -s "$SERIAL" shell dpm set-active-admin --user 0 com.fensoft.echopanel/.PanelAdmin
```

Both grants are required for this setup: `DUMP` enables shutter diagnostics;
device administration enables `force-lock` for screen OFF and automatic sleep.
`android.permission.BIND_DEVICE_ADMIN` protects the receiver; do not grant it.

### 3a. Provision the privileged app through existing TWRP

Root alone does not grant the protected HDS/Alexa permissions listed above.
They require system provisioning for **`com.fensoft.echopanel`**; `pm grant`
rejects them as "not a changeable permission type".

This procedure requires **already-installed TWRP** (validated with 3.7.0_9-0).
It does not install recovery or unlock the bootloader. Use recovery if a live
Fire OS remount fails with `Device or resource busy`.

Skip this step if the verification below already shows SYSTEM/PRIVILEGED and
all three protected permissions granted. Run in the same Linux terminal as
step 3, stopping on any error. Capture the installed APK path before rebooting:

```bash
APK_PATH=$(adb -s "$SERIAL" shell pm path com.fensoft.echopanel | tr -d '\r' | sed -n 's/^package://p')
printf '%s\n' "$APK_PATH"
adb -s "$SERIAL" reboot recovery
```

Wait for the selected Echo to appear as `recovery`, then check TWRP and mount
the system partition read-write:

```bash
adb devices -l
adb -s "$SERIAL" shell getprop ro.twrp.version
adb -s "$SERIAL" shell mount -t ext4 -o rw /dev/block/platform/bootdevice/by-name/system /system
adb -s "$SERIAL" shell mount | grep ' /system '
```

Continue only if TWRP is confirmed, the mount shows `rw`, and `APK_PATH` is a
single `/data/app/com.fensoft.echopanel-.../base.apk` path. Copy that installed APK;
`mkdir` deliberately stops if the destination directory already exists:

```bash
adb -s "$SERIAL" shell "test -f '$APK_PATH' &&
  mkdir /system/priv-app/FensoftEchoPanel &&
  cp '$APK_PATH' /system/priv-app/FensoftEchoPanel/EchoPanel.apk &&
  chown 0:0 /system/priv-app/FensoftEchoPanel /system/priv-app/FensoftEchoPanel/EchoPanel.apk &&
  chmod 755 /system/priv-app/FensoftEchoPanel &&
  chmod 644 /system/priv-app/FensoftEchoPanel/EchoPanel.apk &&
  chcon u:object_r:system_file:s0 /system/priv-app/FensoftEchoPanel /system/priv-app/FensoftEchoPanel/EchoPanel.apk"
adb -s "$SERIAL" shell "sha256sum '$APK_PATH' /system/priv-app/FensoftEchoPanel/EchoPanel.apk"
adb -s "$SERIAL" shell ls -ldZ /system/priv-app/FensoftEchoPanel /system/priv-app/FensoftEchoPanel/EchoPanel.apk
```

Confirm both hashes match, ownership is `root root`, modes are 755/644 and
both contexts are `u:object_r:system_file:s0`. Then unmount and reboot:

```bash
adb -s "$SERIAL" shell 'sync && umount /system'
adb -s "$SERIAL" reboot
adb -s "$SERIAL" wait-for-device
adb -s "$SERIAL" shell getprop sys.boot_completed
```

Repeat the last command until it returns `1`, then verify:

```bash
adb -s "$SERIAL" shell mount | grep ' /system '
adb -s "$SERIAL" shell dumpsys package com.fensoft.echopanel
```

The system mount must show `ro`. The active package must show `SYSTEM` and
`PRIVILEGED`, with all three HDS/Alexa permissions listed in the prerequisites
as `granted=true`. Continue with step 4 only after these checks pass.

## 4. Set Home and launch

```bash
adb -s "$SERIAL" shell cmd package set-home-activity --user 0 com.fensoft.echopanel/.MainActivity
adb -s "$SERIAL" shell input keyevent KEYCODE_HOME
```

Confirm Echo Panel opens, including after your next reboot. A success message alone
does not prove Home replacement on this Fire OS; the privileged base is required.
Amazon Home remains installed. To restore it:

```bash
adb -s "$SERIAL" shell cmd package set-home-activity --user 0 com.amazon.paladin/.app.MMLauncherActivity
adb -s "$SERIAL" shell input keyevent KEYCODE_HOME
```

## 5. Configure the panel

The settings sidebar has five categories: **Browser**, **Display**,
**Connections**, **Device**, and **About**. Use **Save** to apply edits;
switching categories keeps unsaved edits, while **Back** leaves without saving.

1. **Settings → Display → Interface → Language:** select English and save.
2. In **Settings → Browser**, enter any HTTP/HTTPS page URL, save,
   and sign in if required. Home Assistant is optional. For a page hosted on
   another device, use its network address, not `localhost` (which means the Echo).
3. Use **Display → Interface**, **Screen**, and **Screensaver** for appearance
   and screen behavior. Kiosk mode is in **Browser**; to exit it, hold the
   upper-left corner.
4. **Settings → Connections → MQTT (optional):** enter your broker details,
   enable and save. Use the same broker in
   Home Assistant's MQTT integration; the Echo device appears automatically.
   Send MQTT commands without retain.

   Actual screen brightness is reported even outside the panel. Alexa listening
   reports `not_requested` before an app-initiated request and `expired` after
   its observation window ends. CPU temperature, Alexa processing, and raw HDS
   confidence/timestamp entities are not exposed because they are unsupported
   or not useful readings; existing discovery entries are removed on reconnect.
   Buttons can show `unknown` until first pressed (their state is the last press
   time). Presence stays unavailable when Amazon's HDS service reports an error;
   this must not be interpreted as an empty room.
5. **Alexa:** use the toolbar button or **Connections → Control Alexa** for
   commands, favorites, Stop and Listen.
   Alexa may still require Internet access.
6. **Settings → Device → Perm:** inspect actual permission grants, system/privileged app
   status, resolved Home, and whether
   `/system` is read-only. The page checks the running package shown at the top,
   refreshes when opened, and has a **Refresh** button. It never grants permissions
   or changes setup. Unknown means the check could not be completed; it is not a
   pass. Sensor events and Alexa/MQTT operation still need functional testing.
7. **Device → Tools** contains import/export and maintenance actions.
   **About** shows the installed APK version and build number.

Check that your chosen web page, Alexa and screen controls work, then reboot and confirm
Echo Panel starts. Presence-based dimming needs working HDS data; unknown is not absence.

### Automatic return from another app

Home Assistant discovers the **Retour automatique à Echo Panel (15 s)** switch
on the Echo device. It is **off by default**. When enabled, Echo Panel comes
back after it has been outside the foreground for 15 continuous seconds.
Its own Settings, Alexa control and app-list pages do not count as leaving
the app. Returning manually resets the timer.

The timer does not wake a sleeping screen or bypass the lock screen; after
waking, a new 15-second interval starts if another app is still visible.
Detection uses Android activity visibility and may add a small scheduling delay.
The setting persists and the local timer continues during MQTT disconnections.
It resumes when Echo Panel starts; it does not change the default Home selection.

MQTT command: `echoapps/<id>/auto_return/set` (`ON` / `OFF`, **not retained**).
State: `echoapps/<id>/auto_return/state`. Retained commands are ignored.
Turn the switch off when you want to remain in another app.

## 6. Update

Download the new GitHub-built APK signed with the same key, then run:

```bash
adb -s "$SERIAL" install -r ./echo-panel.apk
adb -s "$SERIAL" shell am start -n com.fensoft.echopanel/.MainActivity
```

Settings and login are preserved. Do not uninstall to fix a signing-key mismatch.
