#!/usr/bin/env bash
# Prepara el emulador, mete fotos de prueba, instala la app y saca capturas.
#
# Reglas de esta version (medidas, no supuestas):
# - Nada de esperas fijas: cada espera mira una condicion real del sistema.
# - Las fotos de prueba viven en ci/fotos, no se bajan de internet.
# - Maestro corre UNA vez; el modo oscuro solo si OSCURO=true.
# - Cada comando de adb y de Maestro va con tope de shell (300 s): un maestro
#   colgado se corta ahi, no al tope del trabajo.
# - Si el intento muere por tiempo o por "device offline", se deja el motivo en
#   capturas/motivo.txt y el flujo decide el reintento. Un fallo de la app NO se
#   reintenta: seria convertir un error real en falso verde.
set -x

# Paquete y recorrido: por defecto la app del dueno; la propuesta pasa los suyos.
PAQUETE=${PAQUETE:-com.dot.gallery}
FLUJO=${FLUJO:-ci/capturas.yaml}

TOPE=300     # tope de cada comando de adb
# Maestro necesita mas: el recorrido completo (biblioteca, colecciones, ajustes, limpieza,
# funciones inteligentes y escaneo) tarda unos 5 minutos y medio, y con el tope de 300 s
# la corrida moria justo despues de la captura del escaneo. 600 s deja margen de sobra.
TOPE_MAESTRO=600
ESPERA=180   # tope de cada espera por condicion

mkdir -p capturas
: > capturas/motivo.txt

adbq() { timeout "$TOPE" adb "$@"; }

# Las capturas ya tomadas se recogen aunque el intento muera despues: antes, un
# timeout de Maestro en el ultimo paso tiraba todas las imagenes del recorrido.
recoger_capturas() {
  [ -f /tmp/marca-capturas ] || return 0
  find "$PWD" "$HOME/.maestro" -name "*.png" -newer /tmp/marca-capturas 2>/dev/null | while read -r f; do
    cp "$f" capturas/ 2>/dev/null || true
  done
}

morir() {  # morir <motivo> <codigo>
  recoger_capturas
  echo "$1" > capturas/motivo.txt
  echo "MOTIVO: $1"
  exit "$2"
}

# Cualquier respuesta de adb que hable de "device offline" es reintentable.
revisar_offline() {
  case "$1" in
    *"device offline"*|*"device not found"*|*"error: device"*) morir offline 76 ;;
  esac
}

# esperar_condicion <descripcion> <comando...>
esperar_condicion() {
  local desc="$1"; shift
  local limite=$((SECONDS + ESPERA))
  while [ $SECONDS -lt $limite ]; do
    if "$@" >/dev/null 2>&1; then echo "listo: $desc"; return 0; fi
    sleep 2
  done
  echo "NO LLEGO: $desc"
  return 1
}

servicios_listos() {
  adbq shell service check input 2>/dev/null | grep -q "found" || return 1
  adbq shell pm path android 2>/dev/null | grep -q "package:" || return 1
  return 0
}
locale_listo() {
  adbq shell getprop persist.sys.locale 2>/dev/null | grep -qi "es-ES"
}
fotos_listas() {
  local n
  n=$(adbq shell content query --uri content://media/external/images/media --projection _id 2>/dev/null | grep -c "_id")
  echo "fotos en MediaStore: ${n:-0}"
  [ "${n:-0}" -ge 12 ]
}
archivos_en_carpetas() {
  local salida n total=0
  for CARPETA in $CARPETAS_PRUEBA; do
    salida=$(adbq shell ls "/sdcard/$CARPETA" 2>&1)
    n=$(echo "$salida" | grep -c "\.jpg")
    total=$((total + ${n:-0}))
  done
  echo "archivos en las carpetas de prueba: $total"
  [ "$total" -ge 12 ]
}
app_ve_las_fotos() {
  local n
  n=$(adbq logcat -d -v brief 2>/dev/null | grep "GaleriaVista" | grep -o "fotos=[0-9]*" | tail -1 | cut -d= -f2)
  echo "la app ve fotos: ${n:-0}"
  [ "${n:-0}" -ge 12 ]
}
modo_oscuro_listo() {
  adbq shell cmd uimode night 2>/dev/null | grep -qi "yes"
}

# 1. Idioma del emulador. El cambio reinicia zygote: se espera a que vuelva.
SALIDA=$(adbq root 2>&1); revisar_offline "$SALIDA"
SALIDA=$(adbq shell "setprop persist.sys.locale es-ES; setprop persist.sys.language es; setprop persist.sys.country ES; setprop ctl.restart zygote" 2>&1); revisar_offline "$SALIDA"
esperar_condicion "servicios de Android" servicios_listos || morir timeout 75
esperar_condicion "idioma es-ES" locale_listo || morir timeout 75

# 2. Fotos de prueba: del repo, no de internet.
#    /sdcard tarda en montarse despues del reinicio de zygote: sin esto el push falla con
#    "stat failed ... Input/output error" y la prueba se va en espera.
almacenamiento_listo() {
  adbq shell 'touch /sdcard/.prueba-escritura && rm -f /sdcard/.prueba-escritura && echo ok' 2>/dev/null | grep -q ok
}
esperar_condicion "almacenamiento montado" almacenamiento_listo || morir timeout 75
# Las fotos van repartidas en varias carpetas con nombres reales y largos, como en un
# telefono de verdad: asi se ven los chips de "Que carpetas se limpian" con nombres que
# no caben en una linea, que es justo donde se rompian.
# DCIM/Camera y Pictures/Camera acaban las dos en "Camara": es justo el caso de los chips
# repetidos que reporto Toby, y asi la captura ensena como se distinguen ahora.
CARPETAS_PRUEBA="Pictures/WhatsApp Images Pictures/Camera Pictures/Screenshots Pictures/Telegram Pictures/Download Pictures/Instagram DCIM/Camera"
for CARPETA in $CARPETAS_PRUEBA; do
  adbq shell mkdir -p "/sdcard/$CARPETA" || true
done
PUSH_OK=no
for intento in 1 2 3; do
  i=0
  SALIDA=""
  for CARPETA in $CARPETAS_PRUEBA; do
    i=$((i + 1))
    FOTO=$(ls ci/fotos/*.jpg 2>/dev/null | sed -n "${i}p")
    [ -n "$FOTO" ] || FOTO=$(ls ci/fotos/*.jpg | head -1)
    # Dos fotos por carpeta: 12 fotos en 6 carpetas.
    SEGUNDA=$(ls ci/fotos/*.jpg | sed -n "$((i + 6))p")
    # Destino con nombre de archivo explicito: el adb nuevo falla con "remote couldn't
    # create file: Is a directory" cuando el destino termina en barra.
    SALIDA="$SALIDA$(adbq push "$FOTO" "/sdcard/$CARPETA/$(basename "$FOTO")" 2>&1)"
    if [ -n "$SEGUNDA" ]; then
      SALIDA="$SALIDA$(adbq push "$SEGUNDA" "/sdcard/$CARPETA/$(basename "$SEGUNDA")" 2>&1)"
    fi
  done
  revisar_offline "$SALIDA"
  case "$SALIDA" in
    *"Input/output error"*|*"No such file"*) sleep 3; continue ;;
  esac
  case "$SALIDA" in
    *"error:"*|*"failed"*) sleep 3; continue ;;
  esac
  PUSH_OK=si; break
done
echo "fotos empujadas: $PUSH_OK"
[ "$PUSH_OK" = "si" ] || morir timeout 75
# El broadcast solo no indexa en Android 14 y "cmd media_scanner" ya no existe en el
# emulador: se pide el escaneo del volumen a MediaProvider por su API de content.
adbq shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/ || true
adbq shell content call --uri content://media/ --method scan_volume --arg external_primary || true
# No se muere por esto: si MediaStore tarda, la app las indexa al abrir. Se comprueba
# al final, con lo que la app ve de verdad.
# Avisos, nunca fallos: las capturas valen aunque el sistema tarde en indexar.
esperar_condicion "12 fotos en MediaStore" fotos_listas || echo "AVISO: MediaStore no las vio"
esperar_condicion "12 archivos en las carpetas" archivos_en_carpetas || echo "AVISO: ls no los ve"
true

# 3. Instalar la app.
APK=$(find apk -name "*.apk" | head -1)
echo "APK: $APK"
SALIDA=$(adbq install -r "$APK" 2>&1); revisar_offline "$SALIDA"
echo "$SALIDA" | tail -2
adbq shell pm grant "$PAQUETE" android.permission.READ_MEDIA_IMAGES || true
adbq shell pm grant "$PAQUETE" android.permission.READ_MEDIA_VIDEO || true
adbq shell pm grant "$PAQUETE" android.permission.ACCESS_MEDIA_LOCATION || true

# 4. Maestro, una sola vez. Se esperan los servicios de verdad, no solo el
#    arranque: es lo que producia "Can't find service: input".
adbq kill-server || true
adbq start-server || true
esperar_condicion "servicios antes de Maestro" servicios_listos || morir timeout 75
touch /tmp/marca-capturas
timeout "$TOPE_MAESTRO" maestro test "$FLUJO"; RC=$?
[ $RC -eq 124 ] && morir timeout 75
[ $RC -ne 0 ] && echo "maestro devolvio $RC (se siguen recogiendo las capturas)"

# 4b. Barra de seleccion y cambio de tema, SIN Maestro, dentro de la app.
#     Antes el guion de Maestro terminaba con un "atras" que, al no haber nada que cerrar,
#     sacaba la app: todas las capturas siguientes eran la pantalla de inicio del emulador.
#     Aqui se abre la app limpia, se captura la rejilla, se mantiene pulsada una foto con
#     "input swipe" (toque largo) y se captura la barra de seleccion. El modo oscuro de mas
#     abajo se captura despues, con esta misma pantalla delante.
if [ "$FLUJO" = "ci/capturas-propuesta.yaml" ]; then
  adbq shell am force-stop "$PAQUETE" || true
  sleep 2
  adbq shell monkey -p "$PAQUETE" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true
  sleep 12
  adbq exec-out screencap -p > capturas/p00-inicio.png || true
  adbq shell input swipe 360 700 360 700 900 || true
  sleep 3
  adbq exec-out screencap -p > capturas/p00b-seleccion.png || true
  echo "capturas de rejilla y de la barra de seleccion tomadas"
fi

# 5. Modo oscuro: solo si se pide a mano.
#    a) EN VIVO, con cualquier recorrido: el telefono pasa a oscuro con la app ABIERTA,
#       sin cerrarla ni relanzarla, y se captura la misma pantalla. Es la prueba de que
#       la app sigue al telefono: antes se quedaba en claro hasta cerrarla y abrirla.
if [ "$OSCURO" = "true" ]; then
  adbq shell cmd uimode night yes || true
  esperar_condicion "modo oscuro" modo_oscuro_listo || morir timeout 75
  sleep 3
  adbq exec-out screencap -p > capturas/p06-oscuro-en-vivo.png || true
  adbq shell cmd uimode night no || true
  sleep 6
  adbq exec-out screencap -p > capturas/p07-claro-otra-vez.png || true
  # Y otra vez a oscuro: la vuelta completa oscuro -> claro -> oscuro.
  adbq shell cmd uimode night yes || true
  esperar_condicion "modo oscuro otra vez" modo_oscuro_listo || morir timeout 75
  sleep 6
  adbq exec-out screencap -p > capturas/p08-oscuro-otra-vez.png || true
fi
#    b) Recorrido completo en oscuro (arranque nuevo), solo para el recorrido del dueno.
if [ "$OSCURO" = "true" ] && [ "$FLUJO" = "ci/capturas.yaml" ]; then
  adbq shell cmd uimode night yes || true
  esperar_condicion "modo oscuro" modo_oscuro_listo || morir timeout 75
  timeout "$TOPE_MAESTRO" maestro test ci/capturas-oscuro.yaml; RC=$?
  [ $RC -eq 124 ] && morir timeout 75
fi

# 6. Recoger SOLO las capturas de esta corrida (antes se barría todo el disco y
#    se colaban imagenes de otros trabajos).
recoger_capturas

# Registro del recorrido: los bloqueos con su pila (GaleriaDiagnostico) y las vistas.
adbq logcat -d -v threadtime > capturas/logcat-recorrido.txt 2>/dev/null || true
grep -E "GaleriaDiagnostico" capturas/logcat-recorrido.txt | tail -10 || true

# Si la app no ve ninguna foto, el montaje del emulador se cayo (pasa: "Transport endpoint
# is not connected") y las capturas no valen. Se marca como fallo del emulador para que el
# flujo lo reintente, no como fallo de la app.
if [ "$PAQUETE" != "com.dot.gallery" ]; then
  echo "paquete de prueba $PAQUETE: se omite la comprobacion de fotos del dueno"
elif app_ve_las_fotos; then
  echo "la app ve las fotos"
else
  echo "AVISO: la app no ve fotos; se reintenta por fallo del emulador"
  morir offline 76
fi

# Arranque en frio de verdad: cerrar la app, limpiar el registro y abrirla sin asistente.
# Los numeros de GaleriaArranque de este tramo son los que se comparan entre versiones.
adbq shell am force-stop com.dot.gallery || true
sleep 1
adbq logcat -c || true
adbq shell am start -W -n com.dot.gallery/.Launcher_ReFra > capturas/arranque.txt 2>&1 || true
sleep 10
adbq logcat -d -v threadtime > capturas/logcat-arranque.txt 2>/dev/null || true
grep -E "GaleriaArranque" capturas/logcat-arranque.txt | tail -10 || true
cat capturas/arranque.txt | tail -5
cp capturas/logcat-arranque.txt capturas/logcat.txt 2>/dev/null || true
ls -la capturas

# crashpad_handler deja el trabajo colgado esperando: se mata al terminar.
pkill -f crashpad_handler || true
adbq kill-server || true
