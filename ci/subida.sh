#!/usr/bin/env bash
# Prueba de la subida de Galeria en el emulador.
#
# Monta un WebDAV de verdad (wsgidav) en el puerto 8080 de la maquina que corre
# el emulador, deja la app apuntando ahi (10.0.2.2 es el host desde el
# emulador), enciende el interruptor por la interfaz y sube las fotos. Al final
# se listan los archivos que llegaron al servidor: eso es la prueba de que la
# subida es real y no una pantalla bonita.
set -x

TOPE=300
TOPE_MAESTRO=600
ESPERA=180
DAV=/tmp/dav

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

# 3. Fotos de prueba.
almacenamiento_listo() {
  adbq shell 'touch /sdcard/.prueba-escritura && rm -f /sdcard/.prueba-escritura && echo ok' 2>/dev/null | grep -q ok
}
esperar_condicion "almacenamiento montado" almacenamiento_listo || morir timeout 75
adbq shell mkdir -p /sdcard/DCIM/Camera || true
i=0
for FOTO in ci/fotos/f1.jpg ci/fotos/f2.jpg ci/fotos/f3.jpg; do
  [ -f "$FOTO" ] && adbq push "$FOTO" "/sdcard/DCIM/Camera/$(basename "$FOTO")"
done
# El escaneo no es instantaneo: se pide y se espera a que MediaStore las vea,
# mirando el contador real, no con una espera fija.
fotos_indexadas() {
  local n
  n=$(adbq shell content query --uri content://media/external/images/media --projection _id 2>/dev/null | grep -c "_id")
  echo "fotos en MediaStore: ${n:-0}"
  [ "${n:-0}" -ge 3 ]
}
for intento in 1 2 3 4 5 6; do
  adbq shell content call --uri content://media/ --method scan_volume --arg external_primary || true
  adbq shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/DCIM/Camera/ || true
  if esperar_condicion "fotos indexadas (intento $intento)" fotos_indexadas; then break; fi
done
fotos_indexadas || echo "AVISO: MediaStore no ve las fotos; la prueba de subida no tendria nada que subir"

# 4. Instalar la app.
APK=$(find apk -name "*.apk" | head -1)
echo "APK: $APK"
adbq install -r "$APK" | tail -2
adbq shell pm grant com.dot.gallery android.permission.READ_MEDIA_IMAGES || true
adbq shell pm grant com.dot.gallery android.permission.READ_MEDIA_VIDEO || true
adbq shell pm grant com.dot.gallery android.permission.ACCESS_MEDIA_LOCATION || true

# 5. Dejar el destino ya escrito, como si Toby lo hubiera configurado.
#    Asi el recorrido se concentra en el selector y en la subida, sin teclear.
cat > /tmp/galeria_subida.xml <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="activa" value="false" />
    <string name="destino">r2</string>
    <string name="alcance">todo</string>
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
adbq shell "ls -l /data/data/com.dot.gallery/shared_prefs" || true

# 6. Maestro.
adbq kill-server || true
adbq start-server || true
esperar_condicion "servicios antes de Maestro" servicios_listos || morir timeout 75
touch /tmp/marca-capturas
timeout "$TOPE_MAESTRO" maestro test ci/subida.yaml; RC=$?
[ $RC -eq 124 ] && morir timeout 75
[ $RC -ne 0 ] && echo "maestro devolvio $RC (se siguen recogiendo las capturas)"

# 7. Recoger capturas de esta corrida.
find "$PWD" "$HOME/.maestro" -name "*.png" -newer /tmp/marca-capturas 2>/dev/null | while read -r f; do
  cp "$f" capturas/ 2>/dev/null || true
done

# 8. La prueba de verdad: que llego al servidor.
echo "=== archivos en el WebDAV ==="
find "$DAV" -type f -printf "%p %s bytes\n" | tee capturas/archivos-en-el-servidor.txt
SUBIERON=$(find "$DAV" -type f -name '*.jpg' | wc -l)
echo "fotos recibidas: $SUBIERON"
adbq logcat -d -v threadtime > capturas/logcat-subida.txt 2>/dev/null || true
[ "$SUBIERON" -ge 1 ] || morir sin_archivos_en_el_servidor 79
echo "SUBIDA_OK: $SUBIERON fotos en el servidor"
