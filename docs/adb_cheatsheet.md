# adb – the Android Debug Bridge

`adb` is the command-line connection between your computer and an Android device or emulator.
Android Studio uses it behind every *Run*, every Logcat line and every Device Explorer view – with
`adb` you can do all of that (and more) by hand, script it, and see what the IDE does for you.

```
your computer                                   device / emulator
  adb (client)  ──►  adb server (port 5037)  ──►  adbd (daemon on the device)
```

Where it lives: `~/Library/Android/sdk/platform-tools/adb` (macOS), `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe` (Windows).
Put `platform-tools` on your `PATH` and `adb` works in any terminal.

The examples use apps from this repo, e.g. `de.fh_aachen.android.sensors` (Sensors), `…photo1`, `…room`,
`…location`, `…preferences`. Replace `<pkg>` with any package name.

Linus/MacOS
`export PATH="$PATH:$HOME/Library/Android/sdk/platform-tools"`

---

## 1. Devices and connections

```bash
adb devices -l                       # list connected devices and emulators (with model names)
adb -s emulator-5554 shell           # several devices? pick one by serial
adb -e shell / adb -d shell          # the only emulator / the only USB device
adb kill-server && adb start-server  # the classic 'turn it off and on again' when a device hangs

# Wireless debugging (Android 11+): Developer options -> Wireless debugging -> Pair with code
adb pair 192.168.1.23:37099          # IP:port and code from the pairing dialog
adb connect 192.168.1.23:41234       # IP:port shown on the Wireless debugging screen
```

## 2. Install, uninstall, inspect apps

```bash
adb install app-debug.apk            # install
adb install -r -g app-debug.apk      # -r reinstall (keep data), -g grant all runtime permissions
adb uninstall de.fh_aachen.android.photo1
adb uninstall -k <pkg>               # uninstall but keep the data (and cache)

adb shell pm list packages -3        # all apps you installed yourself (-3 = third party)
adb shell pm list packages fh_aachen # filter by name
adb shell pm path <pkg>              # where the APK lives on the device ...
adb pull /data/app/…/base.apk        # ... and copy it to your computer

adb shell pm clear <pkg>             # wipe the app's data: like a fresh install (DB, DataStore, files)
```

Gradle does the same for a module: `./gradlew :sensors-Photo1:installDebug`.

## 3. Start and stop apps

```bash
adb shell am start -n de.fh_aachen.android.sensors/.MainActivity   # start an activity
adb shell monkey -p <pkg> -c android.intent.category.LAUNCHER 1     # start 'like a tap on the icon'
adb shell am start -W -n <pkg>/.MainActivity   # -W: wait and print the start-up time (TotalTime, ms)

adb shell am force-stop <pkg>        # stop the app completely (like 'Force stop' in Settings)
adb shell am kill <pkg>              # end the process ONLY if it is in the background
```

**Test process death** (does your `rememberSaveable` / `SavedStateHandle` work?): open the app,
press Home, `adb shell am kill <pkg>`, then reopen it from *Recents*. The process is new, the
saved state must be back. (`force-stop` is different: it also clears the saved state.)

## 4. Intents – talk to apps the way the system does

```bash
# open a URL / a map / the dialer - whichever app handles it
adb shell am start -a android.intent.action.VIEW -d "https://www.fh-aachen.de"
adb shell am start -a android.intent.action.VIEW -d "geo:50.7753,6.0839"
adb shell am start -a android.intent.action.DIAL -d "tel:0241123456"

# the camera intent from Photo1, without Photo1
adb shell am start -a android.media.action.IMAGE_CAPTURE

# share text (extras: --es string, --ei int, --ez boolean)
adb shell am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT Hello

# jump straight to an app's settings page (permissions, storage, ...)
adb shell am start -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:de.fh_aachen.android.photo2
```

Text with spaces passes through two shells (yours and the device's), so quote it twice:
`--es android.intent.extra.TEXT "'Hello world'"`.

## 5. Permissions

```bash
adb shell pm grant  de.fh_aachen.android.photo2 android.permission.CAMERA
adb shell pm revoke de.fh_aachen.android.photo2 android.permission.CAMERA
adb shell pm grant  de.fh_aachen.android.location android.permission.ACCESS_FINE_LOCATION

adb shell dumpsys package <pkg> | grep -A 20 "runtime permissions"   # what is granted right now
adb shell pm list permissions -g -d  # all 'dangerous' (runtime) permissions, grouped
```

Revoking a permission while the app runs ends its process – Android does that on purpose. A good
test for the 'permission was revoked in Settings' path (re-check on resume!).

## 6. Files: copy, browse, peek into your app

```bash
adb push notes.txt /sdcard/Download/          # computer -> device
adb pull /sdcard/Pictures/CameraX-Compose/ .  # device -> computer (Photo2's photos)
adb pull /sdcard/DCIM/Camera/ ./camera        # photos of the system camera

adb shell ls /sdcard                          # shared storage: Download, Pictures, DCIM, ...
```

Your app's private folder (`/data/data/<pkg>`) is closed to everybody – except to `run-as`, which
works for **debuggable** apps (every debug build):

```bash
adb shell run-as de.fh_aachen.android.room ls -R          # files/, databases/, shared_prefs/, cache/
adb shell run-as de.fh_aachen.android.preferences ls files/datastore     # the DataStore file
adb exec-out run-as de.fh_aachen.android.room cat databases/product_category_db > shop.db
```

Careful with Room: in WAL mode (write-ahead logging) the newest data may still be 
in `product_category_db-wal` – copy the `-wal` and `-shm` files too, or simply use 
Android Studio's **App Inspection → Database Inspector**.

What the photo gallery knows (the MediaStore, Photo1/Photo2):

```bash
adb shell content query --uri content://media/external/images/media --projection _display_name:relative_path
```

## 7. A shell on the device

```bash
adb shell                            # interactive shell (exit with 'exit' or Ctrl-D)
adb shell getprop ro.build.version.sdk   # API level, e.g. 37
adb shell getprop ro.product.model       # device model
adb shell pidof de.fh_aachen.android.sensors   # is the app running? (process id)
adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity"   # what is on top
adb shell top -m 10                  # the busiest processes
```

## 8. Screen, fonts, dark mode – test your layout without another device

```bash
adb shell wm size                    # current resolution
adb shell wm size 1080x1920          # pretend to be another screen ...
adb shell wm density 320             # ... with another density: watch your dp layouts
adb shell wm size reset && adb shell wm density reset

adb shell settings put system font_scale 1.3   # larger text: do your sp layouts survive?
adb shell settings put system font_scale 1.0

adb shell cmd uimode night yes       # dark mode on (no = off)

# slow motion for ALL animations (the Animation zoo, shared elements, ...), 1 = normal
adb shell settings put global animator_duration_scale 10
adb shell settings put global transition_animation_scale 10
adb shell settings put global window_animation_scale 10
```

## 9. Screenshots and screen recordings

```bash
adb exec-out screencap -p > screen.png             # screenshot straight to your computer
adb shell screenrecord --time-limit 15 /sdcard/demo.mp4   # record (stop early with Ctrl-C)
adb pull /sdcard/demo.mp4
```

Windows PowerShell mangles binary output with `>` – there use
`adb shell screencap -p /sdcard/screen.png` and then `adb pull /sdcard/screen.png`.

## 10. Logs and system state

```bash
adb logcat                           # everything (a lot ...)
adb logcat -c                        # clear the buffer first
adb logcat -s ROOM                   # only one tag (e.g. the Room module's TAG)
adb logcat '*:E'                     # only errors
adb logcat --pid=$(adb shell pidof -s de.fh_aachen.android.room)   # only one app

adb shell dumpsys meminfo <pkg>      # memory use of the app
adb shell dumpsys gfxinfo <pkg>      # frame statistics: how many 'janky' frames (animations!)
adb bugreport bugreport.zip          # everything at once, for a bug report
```

## 11. Pretend things happen (sensors, battery, location, input)

```bash
# battery: the Sensors app's battery block follows along
adb shell dumpsys battery set level 15
adb shell dumpsys battery unplug     # 'not charging'
adb shell dumpsys battery reset      # back to the real values

# input: taps, swipes, text, keys
adb shell input tap 540 1200
adb shell input swipe 540 1600 540 400 300     # swipe up in 300 ms
adb shell input text hello
adb shell input keyevent KEYCODE_BACK          # also: KEYCODE_HOME, KEYCODE_WAKEUP, KEYCODE_POWER

# Doze: what does your app do when the phone sleeps?
adb shell dumpsys deviceidle force-idle
adb shell dumpsys deviceidle unforce
```

Emulator only (`adb emu` talks to the emulator console):

```bash
adb emu geo fix 6.0839 50.7753       # set the location: LONGITUDE first, then latitude (Aachen)
adb emu sms send 0241123456 Hello    # receive an SMS
adb emu power capacity 20            # battery level of the emulator
adb emu finger touch 1               # touch the fingerprint sensor (enrolled finger 1)
```

## 12. Networking: reach your computer from the device

```bash
# the device's localhost:54321 -> your computer's localhost:54321
# (e.g. a local Supabase, 'supabase start', or a local REST server)
adb reverse tcp:54321 tcp:54321
adb reverse --list
adb reverse --remove-all

adb forward tcp:8080 tcp:8080        # the other direction: computer -> device
```

In the emulator, your computer is also reachable as `10.0.2.2` without any `reverse`.

---

**Rule of thumb:** 
- `am` = activities and intents, 
- `pm` = packages and permissions, 
- `wm` = window size and density, 
- `dumpsys` = everything the system knows, 
- `settings` = system settings,
- `input` = fake touches and keys, 
- `run-as` = your debug app's private files.
