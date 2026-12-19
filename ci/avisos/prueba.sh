#!/bin/bash
# Perro guardian de la galeria: comprueba que el aviso llega con la app CERRADA.
#
# 1. Instala la copia del emulador y la abre para que Firebase le de su
#    identificador (queda en el registro con la etiqueta GaleriaAvisos).
# 2. Cierra la app de verdad: la quita de la lista de recientes y mata el
#    proceso que quede.
# 3. Arma la alarma del vigilante para dentro de 90 segundos, como si la copia
#    llevara dias caida.
# 4. Espera, baja la barra de avisos y hace la captura. Si el aviso esta ahi,
#    el mecanismo funciona con la app cerrada.
#
# Si ESPERA_FCM es mayor que 0, ademas se queda esperando un aviso del servidor
# al tema "galeria" (se manda desde la consola de Firebase durante la espera).
set -uo pipefail
APP="${APP_ID:-com.dot.gallery}"
EV="${EVIDENCIA:-evidencia}"
ESPERA_FCM="${ESPERA_FCM:-0}"
mkdir -p "$EV"
anota() { echo "$*" | tee -a "$EV/registro.txt"; }
cap() { adb exec-out screencap -p > "$EV/$1.png" 2>/dev/null; anota "captura $1 ($(stat -c%s "$EV/$1.png" 2>/dev/null || echo 0) bytes)"; }

anota "arranca $(date -u)"
adb wait-for-device
sleep 15
anota "google play services: $(adb shell pm list packages 2>/dev/null | grep -c 'com.google.android.gms')"
adb shell settings put global window_animation_scale 0 >/dev/null 2>&1 || true
APK=$(find apk -name "*.apk" | head -1)
anota "instalando $APK"
if ! adb install -r "$APK"; then anota "no se pudo instalar"; exit 1; fi
adb shell pm grant "$APP" android.permission.POST_NOTIFICATIONS 2>/dev/null || true
adb logcat -c >/dev/null 2>&1 || true
adb shell monkey -p "$APP" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
sleep 20
cap 01-abierta

# Esperar a que Firebase de el identificador (hasta 2 minutos).
LISTO=0
for i in $(seq 1 24); do
  if adb logcat -d -s GaleriaAvisos:* 2>/dev/null | grep -q 'token guardado'; then LISTO=1; break; fi
  sleep 5
done
anota "identificador: $LISTO"
adb logcat -d -s GaleriaAvisos:* > "$EV/arranque.log" 2>&1 || true

# Cerrar la app como lo hace una persona: quitarla de recientes.
adb shell input keyevent KEYCODE_APP_SWITCH >/dev/null 2>&1 || true
sleep 2
adb shell input swipe 540 1900 540 300 250 >/dev/null 2>&1 || true
sleep 2
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
sleep 2
adb shell am kill "$APP" >/dev/null 2>&1 || true
sleep 2
anota "proceso tras cerrar: '$(adb shell pidof "$APP" 2>/dev/null | tr -d '\r')'"
cap 02-cerrada

# Alarma exacta: en el emulador se concede a mano lo mismo que el sistema pide al
# instalar (Ajustes > Alarmas y recordatorios).
adb shell appops set "$APP" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
anota "armando la alarma del vigilante para 90 segundos $(date -u)"
adb shell am broadcast -a com.toby.galeria.PRUEBA_VIGILANTE \
  -n "$APP/com.dot.gallery.guardian.ReceptorPrueba" \
  --es clave perro-guardian --ei segundos 90 2>&1 | tee -a "$EV/registro.txt"
sleep 180
anota "--- registro del vigilante ---"
adb logcat -d -s GaleriaAvisos:* > "$EV/vigilante.log" 2>&1 || true
tail -c 3000 "$EV/vigilante.log" >> "$EV/registro.txt" 2>/dev/null || true
adb shell cmd statusbar expand-notifications >/dev/null 2>&1 || true
sleep 3
cap 03-aviso-app-cerrada
adb shell dumpsys notification --noredact 2>/dev/null | grep -i -B2 -A6 'galeria_avisos' | head -40 >> "$EV/registro.txt" || true
adb shell cmd statusbar collapse >/dev/null 2>&1 || true

if [ "$ESPERA_FCM" -gt 0 ]; then
  anota "esperando aviso del servidor $ESPERA_FCM segundos (mandarlo ahora al tema galeria) $(date -u)"
  sleep "$ESPERA_FCM"
  adb logcat -d -s GaleriaAvisos:* FirebaseMessaging:* > "$EV/fcm.log" 2>&1 || true
  tail -c 3000 "$EV/fcm.log" >> "$EV/registro.txt" 2>/dev/null || true
  adb shell cmd statusbar expand-notifications >/dev/null 2>&1 || true
  sleep 3
  cap 04-aviso-fcm
  adb shell dumpsys notification --noredact 2>/dev/null | grep -i -A6 'galeria_avisos' | head -30 >> "$EV/registro.txt" || true
fi
anota "fin"
