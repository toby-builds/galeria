#!/usr/bin/env bash
# Prueba de la subida de Galeria en el emulador.
#
# Monta un WebDAV de verdad (wsgidav) en el puerto 8080 de la maquina que corre
# el emulador y deja la app apuntando ahi (10.0.2.2 es el host desde el
# emulador). Despues:
#   1. enciende el interruptor por la interfaz (eso arma la alarma de subida),
#   2. mete una foto NUEVA con la app ya encendida,
#   3. espera la pasada automatica y comprueba que esa foto llego sola,
#   4. usa "Subir todo" y comprueba que llegan las demas.
# Al final se listan los archivos del servidor: eso es la prueba de que la
# subida es real y no una pantalla bonita.
set -x

TOPE=300
TOPE_MAESTRO=600
ESPERA=180
DAV=/tmp/dav
ESPERA_AUTOMATICA=150

mkdir -p capturas
: > capturas/motivo.txt

adbq() { timeout "$TOPE" adb "$@"; }

morir() {
  echo "$1" > capturas/motivo.txt
  echo "MOTIVO: $1"
  exit "$2"
}

servicios_listos() {
  adbq shell service check input 2>/dev/null | grep -q "found" || return 1
  adbq shell pm path android 2>/dev/null | grep -q "package:" || return 1
  return 0
}
locale_listo() {
  adbq shell getprop persist.sys.locale 2>/dev/null | grep -qi "es-ES"
}
fotos_indexadas() {
  local n
  n=$(adbq shell content query --uri content://media/external/images/media --projection _id 2>/dev/null | grep -c "_id")
  echo "fotos en MediaStore: ${n:-0}"
  [ "${n:-0}" -ge "${1:-3}" ]
}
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
pedir_escaneo() {
  adbq shell content call --uri content://media/ --method scan_volume --arg external_primary || true
  adbq shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/DCIM/Camera/ || true
}

# 1. WebDAV de prueba. Anonimo: aqui lo que se prueba es la subida, no el login.
python3 -m pip install --quiet wsgidav cheroot || morir sin_wsgidav 78
mkdir -p "$DAV"
nohup python3 -m wsgidav.server.server_cli --host=0.0.0.0 --port=8080 \
  --root="$DAV" --auth=anonymous > /tmp/wsgidav.log 2>&1 &
sleep 3
curl -s -o /dev/null -w "webdav: %{http_code}\n" -X PROPFIND -H "Depth: 0" http://127.0.0.1:8080/ || true

# 2. Idioma y servicios.
adbq root || true
adbq shell "setprop persist.sys.locale es-ES; setprop persist.sys.language es; setprop persist.sys.country ES; setprop ctl.restart zygote" || true
esperar_condicion "servicios de Android" servicios_listos || morir timeout 75
esperar_condicion "idioma es-ES" locale_listo || morir timeout 75

# 3. Fotos de prueba (las "viejas", anteriores a encender la subida).
almacenamiento_listo() {
  adbq shell 'touch /sdcard/.prueba-escritura && rm -f /sdcard/.prueba-escritura && echo ok' 2>/dev/null | grep -q ok
}
esperar_condicion "almacenamiento montado" almacenamiento_listo || morir timeout 75
adbq shell mkdir -p /sdcard/DCIM/Camera || true
for FOTO in ci/fotos/f1.jpg ci/fotos/f2.jpg ci/fotos/f3.jpg; do
  [ -f "$FOTO" ] && adbq push "$FOTO" "/sdcard/DCIM/Camera/$(basename "$FOTO")"
done
for intento in 1 2 3 4 5 6; do
  pedir_escaneo
  if esperar_condicion "fotos indexadas (intento $intento)" fotos_indexadas 3; then break; fi
done
fotos_indexadas 3 || echo "AVISO: MediaStore no ve las fotos"

# 4. Instalar la app.
APK=$(find apk -name "*.apk" | head -1)
echo "APK: $APK"
adbq install -r "$APK" | tail -2
adbq shell pm grant com.dot.gallery android.permission.READ_MEDIA_IMAGES || true
adbq shell pm grant com.dot.gallery android.permission.READ_MEDIA_VIDEO || true
adbq shell pm grant com.dot.gallery android.permission.ACCESS_MEDIA_LOCATION || true
adbq shell pm grant com.dot.gallery android.permission.POST_NOTIFICATIONS || true

# 5. Destino ya escrito, como si Toby lo hubiera configurado, y alcance "solo lo nuevo".
cat > /tmp/galeria_subida.xml <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="activa" value="false" />
    <string name="destino">r2</string>
    <string name="alcance">nuevos</string>
    <set name="carpetas">
        <string>DCIM/Camera</string>
    </set>
    <string name="r2_url">http://10.0.2.2:8080/</string>
    <string name="r2_usuario">toby</string>
    <string name="r2_clave">prueba</string>
    <string name="r2_carpeta">galeria</string>
</map>
XML
adbq shell am force-stop com.dot.gallery || true
adbq shell "mkdir -p /data/data/com.dot.gallery/shared_prefs"
adbq push /tmp/galeria_subida.xml /data/data/com.dot.gallery/shared_prefs/galeria_subida.xml
UID_APP=$(adbq shell stat -c %u /data/data/com.dot.gallery | tr -d '\r')
GID_APP=$(adbq shell stat -c %g /data/data/com.dot.gallery | tr -d '\r')
adbq shell "chown ${UID_APP}:${GID_APP} /data/data/com.dot.gallery/shared_prefs/galeria_subida.xml"
adbq shell "chmod 660 /data/data/com.dot.gallery/shared_prefs/galeria_subida.xml"
adbq shell "restorecon -R /data/data/com.dot.gallery/shared_prefs" || true

# 6. Maestro, primera parte: abrir Subir y encender el interruptor.
adbq kill-server || true
adbq start-server || true
esperar_condicion "servicios antes de Maestro" servicios_listos || morir timeout 75
touch /tmp/marca-capturas
timeout "$TOPE_MAESTRO" maestro test ci/subida-parte1.yaml; RC=$?
[ $RC -eq 124 ] && morir timeout 75
[ $RC -ne 0 ] && echo "maestro parte 1 devolvio $RC"

# 7. Foto nueva DESPUES de encender: la tiene que subir la pasada automatica sola.
adbq push ci/fotos/f4.jpg /sdcard/DCIM/Camera/f4.jpg || true
pedir_escaneo
esperar_condicion "cuarta foto indexada" fotos_indexadas 4 || echo "AVISO: la cuarta foto no se indexo"
echo "esperando la pasada automatica (${ESPERA_AUTOMATICA}s)…"
sleep "$ESPERA_AUTOMATICA"
echo "=== archivos tras la pasada automatica ==="
find "$DAV" -type f -printf "%p %s bytes\n" | tee capturas/archivos-tras-automatica.txt
AUTOMATICAS=$(find "$DAV" -type f -name '*.jpg' | wc -l)
echo "subidas automaticas: $AUTOMATICAS"

# 8. Maestro, segunda parte: ver el estado y usar "Subir todo".
timeout "$TOPE_MAESTRO" maestro test ci/subida-parte2.yaml; RC=$?
[ $RC -eq 124 ] && morir timeout 75
[ $RC -ne 0 ] && echo "maestro parte 2 devolvio $RC"

# 9. Recoger capturas de esta corrida.
find "$PWD" "$HOME/.maestro" -name "*.png" -newer /tmp/marca-capturas 2>/dev/null | while read -r f; do
  cp "$f" capturas/ 2>/dev/null || true
done

# 10. La prueba de verdad.
echo "=== archivos en el WebDAV ==="
find "$DAV" -type f -printf "%p %s bytes\n" | tee capturas/archivos-en-el-servidor.txt
SUBIERON=$(find "$DAV" -type f -name '*.jpg' | wc -l)
echo "fotos recibidas: $SUBIERON"
adbq logcat -d -v threadtime > capturas/logcat-subida.txt 2>/dev/null || true
grep -E "GaleriaSubida" capturas/logcat-subida.txt | tail -10 || true
[ "$AUTOMATICAS" -ge 1 ] || morir la_pasada_automatica_no_subio 79
[ "$SUBIERON" -ge 4 ] || morir no_llegaron_las_cuatro 79
echo "SUBIDA_OK: $AUTOMATICAS automatica(s) y $SUBIERON en total"
