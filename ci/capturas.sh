#!/usr/bin/env bash
# Prepara el emulador, mete fotos de prueba, instala la app y saca capturas.
set -x

adb root || true
adb shell "setprop persist.sys.locale es-ES; setprop persist.sys.language es; setprop persist.sys.country ES; setprop ctl.restart zygote" || true
sleep 25

mkdir -p fotos
for i in 1 2 3 4 5 6 7 8 9 10 11 12; do
  curl -sL "https://picsum.photos/seed/galeria${i}/1200/1600" -o "fotos/f${i}.jpg"
done
adb shell mkdir -p /sdcard/Pictures
adb push fotos/. /sdcard/Pictures/
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures

APK=$(find apk -name "*.apk" | head -1)
echo "APK: $APK"
adb install -r "$APK"

adb shell pm grant com.dot.gallery android.permission.READ_MEDIA_IMAGES || true
adb shell pm grant com.dot.gallery android.permission.READ_MEDIA_VIDEO || true
adb shell pm grant com.dot.gallery android.permission.ACCESS_MEDIA_LOCATION || true

mkdir -p capturas
adb kill-server || true
adb start-server || true
sleep 2
maestro test ci/capturas.yaml || true

# Segunda pasada con el sistema en modo oscuro.
adb shell cmd uimode night yes || true
sleep 5
maestro test ci/capturas-oscuro.yaml || true

# Maestro a veces deja las capturas fuera del directorio de trabajo: recogerlas.
find / \( -name "0[0-9]*.png" -o -name "n[0-9]*.png" \) -newermt "-40 minutes" 2>/dev/null | while read -r f; do
  cp "$f" capturas/ 2>/dev/null || true
done
maestro hierarchy > capturas/jerarquia.txt 2>/dev/null || true
ls -la capturas

# crashpad_handler deja el trabajo colgado esperando: se mata al terminar.
pkill -f crashpad_handler || true
adb kill-server || true
