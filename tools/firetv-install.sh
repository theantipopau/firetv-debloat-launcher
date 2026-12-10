#!/usr/bin/env bash
# Install the launcher on a Fire TV over ADB and switch on the Home-button service.
# Usage: tools/firetv-install.sh <tv-ip> [path/to/tvhome.apk]
set -e
TV="${1:?usage: firetv-install.sh <tv-ip> [apk]}"
APK="${2:-launcher/out/tvhome.apk}"
PKG=com.mihir.tvhome
adb connect "$TV:5555" >/dev/null
A="adb -s $TV:5555"
$A get-state >/dev/null || { echo "TV did not answer. Turn on ADB debugging and accept the prompt on screen."; exit 1; }
$A install -r "$APK"
$A shell pm grant $PKG android.permission.WRITE_SECURE_SETTINGS
$A shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION || true   # lets the Wi-Fi name show
$A shell appops set $PKG SYSTEM_ALERT_WINDOW allow                       # alert cards over other apps
# Add the Home-key service to the accessibility list without dropping anything else (list is pkg/cls:pkg/cls).
SVC=$PKG/$PKG.HomeKeyService
CUR=$($A shell settings get secure enabled_accessibility_services 2>/dev/null | tr -d '\r' || true)
if [ -z "$CUR" ] || [ "$CUR" = "null" ]; then CUR=""; fi
case ":$CUR:" in
  *":$SVC:"*|*":$PKG/.HomeKeyService:"*) : ;;                                # already enabled
  *) $A shell settings put secure enabled_accessibility_services "${CUR:+$CUR:}$SVC" ;;
esac
$A shell settings put secure accessibility_enabled 1
$A shell settings put secure screensaver_components $PKG/.ClockDream || true
# Select it as the home activity where Fire OS allows it (the accessibility service covers the rest).
$A shell cmd package set-home-activity $PKG/.MainActivity >/dev/null 2>&1 || true
$A shell am start -n $PKG/.MainActivity
# Compile the launcher ahead of time: the first cold start after the reboot is then not interpreted.
$A shell cmd package compile -m speed -f $PKG >/dev/null 2>&1 || true
# Android turns a package's accessibility services off when that package is updated, and Fire OS only binds them
# again at boot. Without this the next Home press goes to Amazon's launcher instead of ours.
echo "Rebooting so the Home-key service re-attaches..."
$A reboot >/dev/null 2>&1 || true
echo "Installed. Home works once the TV is back (about a minute). Undo with tools/firetv-undo.sh $TV"
