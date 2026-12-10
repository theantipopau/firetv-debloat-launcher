# tv-home for Fire TV (Fire TV Stick 4K Max, Fire TV Cube, Fire OS 7, Android 9)

A fast, ad-free, Apple TV style home screen for Fire TV, forked from
[mihirgupta0900/tv-home](https://github.com/mihirgupta0900/tv-home) (MIT). Home Assistant is **optional**.
Not affiliated with Amazon. Everything here is reversible; nothing is uninstalled.

## What you get
- Clean home: greeting, a large clock, landscape slideshow (slow zoom, time-of-day tint), app dock plus an apps list.
  Inter throughout, frosted panels, and a single focus language of scale, shadow and light rather than borders.
- **Home button works, and a reboot comes back here.** Fire OS starts its own launcher at boot even when this
  one is selected as home, so the app takes the screen back a few seconds after boot. An accessibility service
  catches the Home key; Android holds other apps back for about 5 seconds after Home is pressed, so a cover screen
  (greeting, clock, loading bar) is shown meanwhile and the launcher fades in.
- **Hold OK on an app**: move left/right, add to / remove from the main row, hide, app info, uninstall.
  Long-press the Settings pill to reset the row and bring back hidden apps. Recently opened apps float to the front of the list.
- **Settings and Wi-Fi pills** open Amazon's own full-screen pages. Wi-Fi/Ethernet pill with icon and link speed.
- **Inputs**, in Settings, for devices that report an HDMI passthrough input. The list appears under the Settings
  pill, not in the middle of the screen, and choosing an input switches to it where Fire OS allows it.
  On the Cube it cannot: the input is registered (`Hdmi1InputService`) but has no tune target, and the player that
  would switch it requires `com.amazon.tv.permission.TUNE_INPUT` - a signature permission that even the ADB shell
  (uid 2000) is refused, so no sideloaded app can hold it. Picking it there says "Input unavailable" rather than
  silently returning to the home screen.
- **The clock follows the TV's own 12/24-hour setting.** On a TV set to 12-hour, switch it with
  `adb shell settings put system time_12_24 24` (and `12` to go back); the clock, the sun times in the HA sheet and
  the Inputs menu all follow it.
- **Screensaver**: big clock over a drifting painting after 3 minutes idle on Home (also registered as the system
  screensaver); the painting's title and artist fade in briefly in the corner. Under the weather it shows the house's
  battery, solar output and load, then today's generation and the battery's runway when Home Assistant supplies them.
- **Alert cards** over any app (`am broadcast ...`), for doorbell, bins, timers. Optional.
  Test one without Home Assistant (the card appears at once; the picture joins it when it downloads):
  ```
  adb shell am broadcast -n com.mihir.tvhome/.AlertReceiver --es title "Doorbell" \
    --es text "Someone is at the front door" --es kind doorbell --ei seconds 10 \
    --es image http://<ha-ip>:8123/local/tv_doorbell.jpg
  ```
  No card at all means the overlay permission is missing (`adb shell appops set com.mihir.tvhome
  SYSTEM_ALERT_WINDOW allow`); the launcher's log (`adb logcat -s TvHome`) says which step dropped it.
- With **Home Assistant** (optional): info and action panel (weather, solar curve, battery, house power, bins,
  next event; pressable chips for lights, scenes, air con and the PS5), "keep watching" cards from Plex,
  alerts, sleep timer. See [docs/HOME-ASSISTANT.md](docs/HOME-ASSISTANT.md).

## Install (about 10 minutes)
1. On the Fire TV: Settings > My Fire TV > About, press OK on the device name 7 times. Then Developer Options:
   turn on **ADB debugging** (and **Apps from unknown sources** if you sideload another way).
2. On your PC install `adb` ([platform-tools](https://developer.android.com/tools/releases/platform-tools)).
3. Build the APK (`python launcher/build_win.py`; see "Building") or use a release APK.
4. Run:
   ```
   tools/firetv-install.sh <tv-ip> launcher/out/tvhome.apk        # needs adb
   python tools/install-tv.py launcher/out/tvhome.apk --host <tv-ip>   # no adb needed
   ```
   Accept the "Allow USB debugging" prompt on the TV the first time. Both install, grant the permissions the
   launcher needs, select it as the home activity, switch on the Home-button service and reboot the TV.
5. If you install an updated APK another way (`adb install -r`, or a `pm install -r` over `tools/tv.py`), reboot the
   TV afterwards: Android turns an app's accessibility services off when the app is updated, and Fire OS only attaches
   them again at boot. Without the reboot the next Home press goes to Amazon's launcher - and stays there, because a
   settings write does not bring the service back on Fire OS. `tools/install-tv.py` does the reboot for you.
6. Optional clean-up and speed-ups (reversible): `tools/firetv-tune.sh <tv-ip>`.

## Make it yours
Edit [`launcher/res/values/config.xml`](launcher/res/values/config.xml) (or, to keep personal settings out of git, copy it to
`launcher/profiles/<name>/config.xml` and build with `python launcher/build_win.py <name>`):

| Setting | What it does |
|---|---|
| `family_name` | "Good evening, **Smith Family**". Empty = just "Good evening". |
| `device_name` | Shown after the date, e.g. "Living room". Empty = hidden. |
| `dock_apps` | Main row order (package names). Find them with `adb shell pm list packages -3`. |
| `hidden_apps` | Never shown. |
| `launcher_only_apps` | Apps that declare only a phone `LAUNCHER` entry, so a TV app list cannot see them. `com.amazon.venezia` (the Appstore) is there by default; add Audible, Tubi and the like the same way. |
| `ha_json_url`, `keep_json_url` | Home Assistant files. Empty = no panel / no keep-watching row. |
| `columns` | Tiles per row in the apps list. |

**Wallpapers**: the home screen rotates `launcher/assets/wallpapers/` (landscapes); the screensaver rotates
`launcher/assets/art/` (paintings). Both take 1920x1080 (or larger) `.jpg` files; rebuild after adding.
`python tools/fetch_wallpapers.py --nasa 10` downloads NASA public-domain space pictures for the home screen and
records credits in `launcher/WALLPAPER-CREDITS.md`. Delete pictures you do not want first; every picture adds to the
APK size.

**Rename the TV on screen**: set `device_name`, rebuild, reinstall (settings are compiled in, so the launcher needs no account).

**On-TV changes** (no rebuild): hold OK on an app to move or hide it.

## Building
Windows: `setup.sh`-style toolchain is not needed; `launcher/build_win.py` expects `toolchain/` with a JDK 17 and the Android SDK
(platform 28, build-tools 34) next to the repo. No Gradle. Output: `launcher/out/tvhome.apk` (or `tvhome-<profile>.apk`).
Linux/macOS: `launcher/build-and-install.sh` (upstream script).

## Remove it / go back to Amazon's home
```
tools/firetv-undo.sh <tv-ip>
```
This turns the Home service off, re-enables anything `firetv-tune.sh` disabled and uninstalls the launcher. Manual version:
```
adb shell settings put secure enabled_accessibility_services null
adb shell am force-stop com.mihir.tvhome
adb shell pm uninstall --user 0 com.mihir.tvhome
```

## Fire OS facts worth knowing
- `pm disable-user com.amazon.tv.launcher` is refused ("protected package"), so Amazon's home still exists behind ours.
  `cmd package set-home-activity` reports success but changes nothing.
- A real remote's Home button never reaches an accessibility service's key filter. The launcher reacts to Amazon's home window
  opening instead, and the cover hides the wait. (ADB `input keyevent HOME` behaves differently from the remote.)
- Amazon Settings pages open on top of ours and Back returns to the launcher.
- A wired link's rate cannot be read from the driver: `/sys/class/net/eth1/speed` is EACCES for apps **and** for the
  ADB shell on Fire OS 7 (the Cube's wired interface is `eth1`, not `eth0`). The pill still shows the rate because
  Android's Ethernet network carries it as its link bandwidth (`LinkUpBandwidth>=100000Kbps` for the Cube's
  100 Mbps port), which an app may read without a permission. A firmware that reports neither can be covered by
  the optional `eth_mbps` key in the Home Assistant snapshot.
- HDMI switching on the Cube is closed to third-party apps. `am start -d tvinput://…` resolves to
  `com.amazon.tv.inputpreference.service/.player.PassthroughPlayerActivity` and is refused with
  `requires com.amazon.tv.permission.TUNE_INPUT`, for the shell as well as for an app; `com.amazon.tv.devicecontrol`
  is no help either, its input activities being signature-guarded and its home activity disabled.
- The Home service can lose its binding after a force-stop or reinstall; the launcher re-enables it on start
  (needs `WRITE_SECURE_SETTINGS`, granted over ADB by the install script).
- Amazon's home-screen ads are loaded from Amazon's servers. The launcher hides them; to remove them at the network, block the
  hosts listed in [docs/DEBLOAT.md](docs/DEBLOAT.md) in Pi-hole / AdGuard Home / your router.

## Credits and licence
MIT. Original launcher by Mihir Gupta. Fire TV port, Home-key service, cover screen, alerts, screensaver and Home Assistant
integration added here. App icons come from each app's own banner on your device. Wallpaper credits:
[`launcher/WALLPAPER-CREDITS.md`](launcher/WALLPAPER-CREDITS.md).
