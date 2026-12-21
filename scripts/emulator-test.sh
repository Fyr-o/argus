#!/usr/bin/env bash
# Scénario de test sur un téléphone virtuel Android 7.1 (proche du Galaxy J5 2016).
set -x
PKG=io.github.fyro.argus
APK=app/build/outputs/apk/debug/app-debug.apk
OUT=test-output
mkdir -p "$OUT"
UI="python3 scripts/ui.py"
shot() { adb exec-out screencap -p > "$OUT/$1.png"; }

adb install -r -g "$APK"
adb shell settings put secure location_providers_allowed +gps
adb shell settings put system accelerometer_rotation 0

# 1. Premier lancement : écran d'accueil
adb shell am start -n $PKG/.MainActivity
sleep 6
shot 01-accueil

# Réglages de test : accueil passé, segments d'1 minute
adb shell am force-stop $PKG
cat > /tmp/prefs.xml <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarding_done" value="true" />
    <string name="segment_minutes">1</string>
</map>
XML
adb push /tmp/prefs.xml /data/local/tmp/prefs.xml
adb shell run-as $PKG mkdir -p shared_prefs
adb shell run-as $PKG cp /data/local/tmp/prefs.xml shared_prefs/${PKG}_preferences.xml

# 2. Écran principal et démarrage de l'enregistrement
adb logcat -c
adb shell am start -n $PKG/.MainActivity
sleep 5
shot 02-principal-arret
$UI tap id btnRecord
$UI drive 20
shot 03-enregistrement

# 3. Protection manuelle au milieu du premier segment
$UI tap id btnLock
sleep 2
shot 04-protection
$UI drive 55
shot 05-apres-premier-segment

# 4. Galerie et trajets
$UI tap id btnClips
sleep 4
shot 06-clips
$UI drive 5
adb shell input keyevent KEYCODE_BACK
sleep 2

# 4 bis. L'appli est tuée en plein enregistrement : Android doit la relancer
PID=$(adb shell ps | grep " $PKG\$" | awk '{print $2}' | tr -d '\r')
adb shell run-as $PKG kill -9 "$PID"
sleep 20
NEWPID=$(adb shell ps | grep " $PKG\$" | awk '{print $2}' | tr -d '\r')
echo "Processus avant : $PID, après : $NEWPID"
adb shell dumpsys activity services $PKG | grep -i "RecordingService" | head -3
adb shell am start -n $PKG/.MainActivity
sleep 5
shot 06b-apres-relance
$UI drive 5

# 5. Arrêt, puis carnet de trajets
$UI tap id btnRecord
sleep 5
shot 07-arrete
$UI tap id btnClips
sleep 3
$UI tap text TRAJETS || $UI tap text Trajets
sleep 3
shot 08-trajets
adb shell input keyevent KEYCODE_BACK
sleep 1
$UI tap text "COPIER PAR WI-FI" || $UI tap text "Copier par Wi-Fi"
sleep 3
shot 09-wifi

# 6. Récupération des fichiers et du journal
adb pull /sdcard/Android/data/$PKG/files/Movies "$OUT/videos"
adb shell run-as $PKG cat files/trajets.txt > "$OUT/trajets.txt"
adb shell run-as $PKG cat files/journal.txt > "$OUT/journal.txt"
adb logcat -d -v time > "$OUT/logcat-complet.txt"
grep -iE "argus|dashcam|camerax|AndroidRuntime|FATAL" "$OUT/logcat-complet.txt" > "$OUT/logcat-appli.txt"
find "$OUT" -type f | sort
exit 0
