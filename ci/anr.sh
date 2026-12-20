#!/usr/bin/env bash
# Reproduce el bloqueo de Biblioteca > Meses con volumen real de fotos y guarda el
# logcat y el rastro del ANR para saber la causa, en vez de adivinar.
set -x

adb root || true
adb shell settings put system screen_off_timeout 1800000 || true

mkdir -p fotos
for i in 1 2 3 4 5 6 7 8 9 10 11 12; do
  curl -sL "https://picsum.photos/seed/anr${i}/1200/1600" -o "fotos/base${i}.jpg"
done

# 600 fotos repartidas: diciembre 230, noviembre 210, octubre 160.
rm -rf lote && mkdir -p lote
n=0
for mes in 12 11 10 9; do
  case $mes in
    12) total=1100 ;;
    11) total=900 ;;
    10) total=600 ;;
    *) total=400 ;;
  esac
  for k in $(seq 1 $total); do
    n=$((n+1))
    b=$(( (k % 12) + 1 ))
    dia=$(( (k % 27) + 1 ))
    if [ $(( n % 2 )) -eq 0 ] && command -v convert >/dev/null 2>&1; then
      convert "fotos/base${b}.jpg" -quality 80 "lote/f${n}.webp" 2>/dev/null || cp "fotos/base${b}.jpg" "lote/f${n}.jpg"
    else
      cp "fotos/base${b}.jpg" "lote/f${n}.jpg"
    fi
    touch -d "2026-${mes}-$(printf '%02d' $dia) 10:$(( (k % 50) + 10 )):00" lote/f${n}.* 2>/dev/null || true
  done
done
echo "fotos preparadas: $n"

adb shell mkdir -p /sdcard/DCIM/Camera
adb push lote/. /sdcard/DCIM/Camera/
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/DCIM/Camera || true
adb shell cmd media_scanner scan /sdcard/DCIM/Camera || true
sleep 20

APK=$(find apk -name "*.apk" | head -1)
echo "APK: $APK"
adb install -r "$APK"
adb shell pm grant com.dot.gallery android.permission.READ_MEDIA_IMAGES || true
adb shell pm grant com.dot.gallery android.permission.READ_MEDIA_VIDEO || true
adb shell pm grant com.dot.gallery android.permission.ACCESS_MEDIA_LOCATION || true
adb shell pm grant com.dot.gallery android.permission.POST_NOTIFICATIONS || true

adb logcat -c || true
mkdir -p anr
adb kill-server || true
adb start-server || true
sleep 2
maestro test ci/anr.yaml || { echo "maestro fallo: la corrida es roja"; exit 77; }
sleep 5

adb logcat -d -v threadtime > anr/logcat.txt || true
adb shell ls -la /data/anr > anr/lista-anr.txt || true
adb pull /data/anr/ anr/rastros 2>/dev/null || true
adb shell dumpsys activity processes > anr/procesos.txt 2>/dev/null || true
adb shell "cat /proc/meminfo" > anr/meminfo.txt 2>/dev/null || true
grep -n "ANR in\|not responding\|Slow\|Skipped" anr/logcat.txt | head -50 || true
ls -la anr

# crashpad_handler deja el trabajo colgado esperando: se mata al terminar.
pkill -f crashpad_handler || true
adb kill-server || true
