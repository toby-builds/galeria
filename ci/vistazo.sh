#!/usr/bin/env bash
# Vistazo rapido: instala el APK, abre la app y saca capturas con adb, sin Maestro
# y sin esperar a MediaStore. Es el camino corto para mirar la app con los ojos.
set -x

PAQUETE="${PAQUETE:-com.dot.gallery}"
ACTIVIDAD="${ACTIVIDAD:-com.dot.gallery.Launcher_ReFra}"
TOPE=300
ESPERA=180

mkdir -p capturas
: > capturas/motivo.txt

adbq() { timeout "$TOPE" adb "$@"; }
morir() { echo "$1" > capturas/motivo.txt; echo "MOTIVO: $1"; exit "$2"; }

esperar_condicion() {
  local desc="$1"; shift
  local limite=$((SECONDS + ESPERA))
  while [ $SECONDS -lt $limite ]; do
    if "$@" >/dev/null 2>&1; then echo "listo: $desc"; return 0; fi
    sleep 2
  done
  echo "NO LLEGO: $desc"; return 1
}
servicios_listos() {
  adbq shell service check input 2>/dev/null | grep -q "found" || return 1
  adbq shell pm path android 2>/dev/null | grep -q "package:" || return 1
}
almacenamiento_listo() {
  adbq shell 'touch /sdcard/.prueba-escritura && rm -f /sdcard/.prueba-escritura && echo ok' 2>/dev/null | grep -q ok
}
vista_lista() { adbq shell pidof $PAQUETE 2>/dev/null | grep -q "[0-9]"; }

adbq root || true
adbq shell "setprop persist.sys.locale es-ES; setprop persist.sys.language es; setprop persist.sys.country ES; setprop ctl.restart zygote" || true
esperar_condicion "servicios de Android" servicios_listos || morir timeout 75
esperar_condicion "almacenamiento montado" almacenamiento_listo || morir timeout 75

# Fotos de prueba del repo. No se espera a MediaStore: la app las indexa al abrir.
adbq shell mkdir -p /sdcard/Pictures || true
adbq push ci/fotos/. /sdcard/Pictures/ || true
echo "ls Pictures: $(adbq shell ls /sdcard/Pictures 2>&1 | head -3 | tr '\n' ' ')"
adbq shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/ || true
adbq shell content call --uri content://media/ --method scan_volume --arg external_primary || true

APK=$(find apk -name "*.apk" | head -1)
echo "APK: $APK"
adbq install -r "$APK" || morir offline 76
adbq shell pm grant $PAQUETE android.permission.READ_MEDIA_IMAGES || true
adbq shell pm grant $PAQUETE android.permission.READ_MEDIA_VIDEO || true
adbq shell pm grant $PAQUETE android.permission.ACCESS_MEDIA_LOCATION || true

adbq logcat -c || true
adbq shell am start -W -n "$PAQUETE/$ACTIVIDAD" || true
esperar_condicion "la app en pantalla" vista_lista || morir timeout 75
sleep 5

# El asistente de primera vez: sus botones estan abajo, centrados. Se toca ahi
# hasta que la app deja de estar en el asistente.
# El boton del asistente esta abajo pero por ENCIMA de la barra de navegacion:
# a y=2250 se toca el gesto de atras y la app se va al escritorio.
for i in $(seq 1 10); do
  adbq shell input tap 540 2150 || true
  sleep 2
done
sleep 3
adbq shell screencap -p /sdcard/01-biblioteca-dias.png || true
adbq pull /sdcard/01-biblioteca-dias.png capturas/ 2>/dev/null || true

# Colecciones (pestana del medio) y una carpeta abierta.
adbq shell input tap 540 2160 || true
sleep 3
adbq shell screencap -p /sdcard/02-colecciones.png || true
adbq pull /sdcard/02-colecciones.png capturas/ 2>/dev/null || true
adbq shell input tap 540 1500 || true
sleep 3
adbq shell screencap -p /sdcard/03-carpeta.png || true
adbq pull /sdcard/03-carpeta.png capturas/ 2>/dev/null || true

# De vuelta a Biblioteca, desplazada, para ver miniaturas y celdas grises.
adbq shell input tap 180 2160 || true
sleep 2
adbq shell input swipe 540 1700 540 900 400 || true
sleep 2
adbq shell screencap -p /sdcard/04-biblioteca-desplazada.png || true
adbq pull /sdcard/04-biblioteca-desplazada.png capturas/ 2>/dev/null || true

adbq logcat -d -v threadtime > capturas/logcat.txt 2>/dev/null || true
grep -E "GaleriaArranque|GaleriaDiagnostico|GaleriaVista" capturas/logcat.txt | tail -20 || true
ls -la capturas

pkill -f crashpad_handler || true
adbq kill-server || true
