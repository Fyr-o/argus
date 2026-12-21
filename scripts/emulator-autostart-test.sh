#!/usr/bin/env bash
# Démarrage au branchement sur un téléphone virtuel Android 14 (comme le Galaxy A15).
set -x
PKG=io.github.fyro.argus
APK=app/build/outputs/apk/debug/app-debug.apk
OUT=test-output-android14
mkdir -p "$OUT"
shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
state() {
  echo "== $1" >> "$OUT/etat.txt"
  adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" | head -2 >> "$OUT/etat.txt"
  adb shell dumpsys activity services $PKG | grep -E "ServiceRecord|isForeground" | head -4 >> "$OUT/etat.txt"
}

adb install -r -g "$APK"
adb shell settings put secure location_mode 3
adb shell appops set $PKG SYSTEM_ALERT_WINDOW allow

cat > /tmp/prefs.xml <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarding_done" value="true" />
    <boolean name="auto_launch_asked" value="true" />
    <string name="segment_minutes">1</string>
</map>
XML
adb push /tmp/prefs.xml /data/local/tmp/prefs.xml
adb shell run-as $PKG mkdir -p shared_prefs
adb shell run-as $PKG cp /data/local/tmp/prefs.xml shared_prefs/${PKG}_preferences.xml

# 1. Téléphone débranché : on ouvre Argus une fois (ce qui planifie la tâche), puis on le quitte
adb shell dumpsys battery unplug
adb logcat -c
adb shell am start -n $PKG/.MainActivity
sleep 6
shot a14-01-ouvert
adb shell input keyevent KEYCODE_HOME
sleep 3
adb shell dumpsys jobscheduler | grep -A3 "$PKG" | head -20 > "$OUT/taches.txt"
state "Avant branchement"
shot a14-02-accueil-android

# 2. On branche : la tâche « pendant la charge » doit ouvrir Argus et lancer l'enregistrement
adb shell dumpsys battery set ac 1
adb shell dumpsys battery set status 2
sleep 2
adb shell cmd jobscheduler run -f $PKG 4201 || adb shell cmd jobscheduler run -f $PKG 4202
sleep 12
state "Après branchement"
shot a14-03-apres-branchement
sleep 20
shot a14-04-enregistrement

adb shell dumpsys battery reset
adb shell run-as $PKG cat files/journal.txt > "$OUT/journal.txt"
adb logcat -d -v time > "$OUT/logcat-complet.txt"
grep -iE "argus|dashcam|camerax|AndroidRuntime|FATAL|JobScheduler.*$PKG" "$OUT/logcat-complet.txt" > "$OUT/logcat-appli.txt"
cat "$OUT/etat.txt"
exit 0
