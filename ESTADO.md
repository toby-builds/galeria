# Galeria — estado del proyecto

App de fotos propia de Toby, tipo Apple Photos por dentro y por fuera, con buscador estilo Google Photos y un interruptor de sincronizacion hacia su servidor (R2). Nada se le entrega hasta que este completa, compilada y con las pantallas revisadas.

Ultima actualizacion: 2026-12-19 18:00 (America/Caracas)

## Base

- Fork: `toby-builds/galeria` (publico), copia de `IacobIonut01/ReFra`, licencia Apache-2.0.
- Commit base: `c2cdef9` "ReFra 6.0.0 Release".
- ReFra es Kotlin Multiplatform + Compose Multiplatform, con codecs nativos (HEIF, RAW, JP2, ZXing) compilados por ABI. La nightly del proyecto tarda hasta 90 min por arquitectura.
- Solo se compila `arm64-v8a` y variante `NoML` (los modelos de IA se pueden descargar despues). APK de referencia: ~113 MB.

## Compilacion

- Flujo: `.github/workflows/compilar.yml` (workflow_dispatch y push a main; ignora cambios en `**.md` y `docs/**`).
- Tarea: `:app:androidApp:assembleArm64-v8aNoMLRelease`.
- Firma: llave permanente de sus apps. Secretos del repo: `SIGNING_KEY` (base64 del .jks), `ALIAS`, `KEY_STORE_PASSWORD`, `KEY_PASSWORD`.
- La llave vive en R2: `boveda-respaldo/llaves-del-sistema/firma.tar.gz` (llave.jks, alias.txt, pass.txt; alias `clave-toby`, certificado SHA-256 `DE:D4:2E:A7:95:03:D6:66:25:18:A6:1A:D8:01:46:D5:37:54:15:99:DD:FE:2E:31:4B:10:43:9A:8C:76:36:6A`). En el sandbox se descomprime en `/tmp/sign/perm` (no persiste entre arranques).
- Disparar: `curl -X POST -H "Authorization: token $TOKEN" https://api.github.com/repos/toby-builds/galeria/actions/workflows/compilar.yml/dispatches -d '{"ref":"main"}'`.
- El APK sale como artefacto `apk-galeria` (14 dias) y se descarga por la API de artefactos.
- GitHub: token clasico de la cuenta `toby-builds` con permisos `repo` + `workflow`, creado por el navegador y guardado solo en `/tmp/tok.txt` del sandbox (no va al repo).

## Hecho

- 2026-12-18 21:56 — fork creado y renombrado a `galeria`; flujo de compilacion empujado (`cfed04e`); secretos de firma cargados; primera corrida lanzada (run 50428413541).


## Hecho (continuacion)

- 2026-12-18 22:05 — especificacion de diseno de Gemini guardada en `docs/diseno-gemini.md` (tokens, seis pantallas, medidas, estados y adaptacion).
- 2026-12-18 22:05 — primera pegada del diseno: paleta de la especificacion (`AppleScheme.kt`, semilla `apple` como opcion de fabrica), tipografia Inter con la escala de la tabla 0.2, nombre de la app (Galería) y etiquetas de la barra inferior (Biblioteca / Colecciones).


## Donde va todo (para el que siga)

- Corridas de compilacion: `https://api.github.com/repos/toby-builds/galeria/actions/runs` con el token de `/tmp/tok.txt` (se pierde al reiniciar el sandbox: si no esta, crear otro token clasico con `repo` + `workflow` en github.com/settings/tokens con el navegador, cuenta toby-builds).
- Artefactos: `apk-galeria-Arm64-v8a` (telefono) y `apk-galeria-X86_64` (emulador), mas `capturas`.
- Descargar un artefacto: `curl -L -H "Authorization: token $TOKEN" https://api.github.com/repos/toby-builds/galeria/actions/artifacts/<id>/zip -o apk.zip`.
- Emulador: el trabajo `capturas` de `compilar.yml` arranca un Pixel 6 (API 34, x86_64), mete 12 fotos de picsum, instala el APK x86_64 y pasa `ci/capturas.yaml` con Maestro. Deja las imagenes en el artefacto `capturas`.
- Servidor WebDAV sobre R2: `server/webdav/` (worker.js + wrangler.toml + LEEME.md). Falta desplegarlo: bucket `galeria`, secretos `DAV_USER` y `DAV_PASS`, y luego dar de alta la cuenta en la app (Ajustes > Nube > WebDAV).
- Diseno: `docs/diseno-gemini.md`, la especificacion completa (tokens, seis pantallas). Es la fuente de verdad del diseno; no reinterpretar.

## Lo que esta en vuelo ahora mismo

- Corrida 50428413541 (commit `cfed04e`, base sin cambios): primera compilacion.
- Corrida 50428937577 (commit `b5d78bb`): compilacion con paleta y tipografia nuevas.
- Corrida 50428969097 (commit `141fbb8`): flujo con capturas.
- Ninguna habia terminado a las 22:10; la compilacion tarda decenas de minutos por los codecs nativos.

## Siguiente, en orden

1. Mirar el resultado de las tres corridas. Si la de base falla, el problema es del entorno, no del diseno: revisar el paso "Compilar" y arreglarlo antes de tocar nada mas.
2. Cuando haya APK y capturas: mirarlas y seguir con la barra inferior (60 dp, tres destinos, etiquetas caption2, fondo translucido) y la pantalla Colecciones, que es la que falta de verdad.
3. Desplegar el WebDAV y probar subida y bajada real desde la app.
4. Perro guardian (FCM). Reutilizar el proyecto de Firebase de Notas (`toby-builds/notas/app/google-services.json`): anadir la app `com.dot.gallery`, servicio que escuche, y envio desde el Worker. Probar con la app cerrada en el emulador, como `notas/.github/workflows/avisos.yml`.


## Hitos cumplidos

- Compilacion verde: corridas 50428413541 (base) y 50428937577 (con la paleta y la tipografia nuevas) terminaron en exito. Corrida 50429213849: los dos APK (arm64 y x86_64) compilaron; solo fallo el trabajo de capturas, ya corregido (el script del emulador iba suelto en el YAML y rompia el `for`; ahora vive en `ci/capturas.sh`).
- APK arm64 descargado y guardado en `/tmp/apk-arm64/` del sandbox: 210.035.393 bytes, nombre `ReFra-6.0.0-600094-NoML-arm64-v8a-release.apk`.
- Servidor WebDAV DESPLEGADO Y PROBADO: https://galeria-webdav.cesarronier.workers.dev/dav — responde 401 sin credenciales y con ellas acepta PROPFIND, MKCOL, PUT, GET y listado. Bucket R2 `galeria`. Credenciales en R2: `boveda-respaldo/llaves-del-sistema/galeria-webdav-2026-12-18.txt` (usuario `toby`). Codigo en `server/webdav/`.
- Firebase: app `com.dot.gallery` (alias Galeria) registrada en el proyecto `calendario-toby`, el mismo de Notas, Clave y Recordatorios. App ID `1:873968048743:android:f7fcae91e5f6622d5d52c2`. `google-services.json` reconstruido y puesto en `app/androidApp/`.
- Perro guardian, lado app: `app/androidApp/src/main/java/com/toby/galeria/AvisosFcm.kt` (servicio de FCM, canal "galeria_avisos", no molesta si la app esta abierta) y sus permisos y servicio en el manifiesto. Pendiente el envio desde el servidor (Worker con la cuenta de servicio de Firebase) y la prueba con la app cerrada.


## 2026-12-19 00:15

- Flujo de capturas suelto (`capturas.yml`, workflow_dispatch con `run_id`): baja el APK x86_64 de una corrida anterior y no recompila. Tarda unos 10 minutos.
- Primera tanda de capturas ejecutada con exito: Maestro abrio la app y tomo las cuatro pantallas, pero las imagenes no llegaron al artefacto y las etiquetas "Colecciones/Buscar/Biblioteca" no se encontraron (probablemente el emulador seguia en ingles). Corregido en `ci/capturas.sh` y `ci/capturas.yaml`: locale forzado, recogida de las capturas con `find` y volcado de la jerarquia de vistas en `capturas/jerarquia.txt`.
- Barra inferior reescrita a la especificacion (`ClassicNavigationBar.kt`): 60 dp, tres destinos, icono 24 dp, etiqueta caption2 a 3 dp, separador de 0.5 dp y fondo translucido. Sustituye la NavigationBar de Material y su pastilla.

## Perro guardian: decision de diseno

- Aviso instantaneo (copia terminada, error de subida): lo lanza la propia app al terminar la copia; no depende de nadie y llega con la app en segundo plano.
- Vigilancia de que el mecanismo sigue vivo: trabajo periodico (WorkManager) que compara la ultima copia buena con la regla y avisa si lleva demasiado tiempo callado. Es lo que responde a "si el mecanismo se cae, enterarse".
- Aviso desde el servidor (FCM): el servicio de la app ya esta puesto y compila. Falta la cuenta de servicio de Firebase para que el Worker pueda empujar mensajes; sin ella, el canal instantaneo del servidor queda sin usar.


## 2026-12-19 01:35 — primera captura real de la app

- El asistente de primera vez tiene CINCO pasos (permisos, apariencia, nube, IA y fin). El ultimo boton es "Start browsing". El flujo de capturas ya lo recorre entero.
- La app abre en espanol cuando el emulador esta en espanol.
- Lo que se ve hoy: la biblioteca ya agrupa por dia ("Hoy"), con tarjeta de destacados arriba; la pantalla de colecciones tiene Papelera/Favoritos/Caja fuerte, Albumes con chips y Tipos de contenido.
- La barra inferior que se veia era el muelle flotante de ReFra (dos iconos y un circulo de busqueda, sin etiquetas), no la barra clasica. Se reescribio `GalleryNavigationBarContent` a la especificacion: ancho completo, 60 dp, separador de medio dp, tres destinos con icono de 24 dp y etiqueta caption2. `ComponentSize.NavigationBarHeight` paso de 64 a 60 dp.
- Traducciones: los modulos library, albums, timeline y search no tenian NADA en espanol (197 cadenas). Se tradujeron las 197 y se crearon sus `values-es-rES/strings.xml`.

## 2026-12-19 04:10 — capturas de la compilacion a160d83 y perro guardian

Capturas reales revisadas (artefacto `capturas` de la corrida 50461968337, commit a160d83):

- La biblioteca abre en espanol, agrupa por dia ("Hoy") y muestra 12 fotos de prueba.
- **Fallo encontrado mirando la captura**: la barra inferior pintaba los iconos pero NO las
  etiquetas. El relleno de la barra de sistema se aplicaba dentro de los 60 dp, asi que el
  contenido quedaba aplastado. Arreglado en `0103216` (orden de `navigationBarsPadding()` y
  `height()`).
- La biblioteca llevaba una tarjeta grande "Pictures" encima de la rejilla (funcion de ReFra).
  La especificacion (1.1) no la pone ahi: `aboveGridContent` queda en null. Quitada en `0103216`.
- La barra superior seguia siendo la de ReFra (logo circular + cuatro botones). Nueva
  `GaleriaBarraSuperior` en `2fd992e`: titulo grande "Biblioteca" (34 sp) que se encoge a 17 sp
  al hacer scroll, capsula "Seleccionar/Cancelar" de 34 dp y el menu de siempre.

Perro guardian (commit `dc51c2e`), en `app/commonApp/src/androidMain/kotlin/com/dot/gallery/guardian/PerroGuardian.kt`:

- `AvisoGaleria`: canal `galeria_avisos`, notificacion con la app cerrada.
- `EstadoCopia`: el worker de subida anota la ultima copia buena y si la copia esta encendida
  (se engancha en `CloudUploadWorker`, sin tocar su comportamiento).
- `Vigilante`: alarma exacta cada 6 h (`setExactAndAllowWhileIdle`, permiso SCHEDULE_EXACT_ALARM;
  si el sistema no deja alarmas exactas cae a `setAndAllowWhileIdle`), receptor
  `ReceptorVigilante`, y `ReceptorArranque` para BOOT_COMPLETED / MY_PACKAGE_REPLACED.
  Avisa "La copia dejo de funcionar" si la copia esta encendida y no hay copia buena en 48 h.
- Con la copia apagada no avisa nada: `copia_activa` queda en false y el vigilante calla.
- Camino de servidor: `AvisosFcm` recibe avisos del tema `galeria` (Firebase) y los deja en la
  barra si la app no esta abierta.

Prueba con la app cerrada: `.github/workflows/avisos.yml` + `ci/avisos/prueba.sh`.
Instala, abre para que Firebase de el identificador, quita la app de recientes, mata el proceso,
arma la alarma del vigilante a 90 s y hace captura de la barra de avisos. Evidencia en la rama
`avisos-evidencia` y en el artefacto `avisos`.

## 2026-12-19 06:06 — aviso con la app cerrada PROBADO

Corrida `50473419061` (compilacion `7c5e33d`), artefacto `avisos`:

- La app se abrio, Firebase dio identificador y se suscribio al tema `galeria`.
- Se cerro de verdad: quitada de recientes y proceso matado ("proceso tras cerrar: ''").
- Se armo la alarma del vigilante a 90 s con la copia marcada como encendida y sin copia buena.
- A los 90 s, con la app cerrada: `vigilante revisando: activa=true ultimo=0` y notificacion
  "La copia dejo de funcionar" en la barra (canal `galeria_avisos`, pkg `com.dot.gallery`).
- Evidencia: `03-aviso-app-cerrada.png` en el artefacto `avisos` y en la rama `avisos-evidencia`.

La primera corrida (`50468224328`) NO cumplio: sin permiso de alarma exacta Android la dejo en la
cola de las imprecisas y no sono. Arreglo: `USE_EXACT_ALARM` en el manifiesto y la prueba concede
`SCHEDULE_EXACT_ALARM` con `appops` (lo mismo que el sistema pide al instalar).

Icono: `ic_launcher_foreground.xml` es la flor de ocho petalos (el objeto de la app de fotos de
Apple) sobre fondo blanco, en la familia de las apps de Toby (objeto solo, sin letras). Monocromo
para iconos tematizados.

Nombre: la app se llamaba "ReFra" en los idiomas que no eran espanol (se vio en la notificacion).
Ahora `app_name` es "Galería" en los 44 archivos de cadenas de Android.

## 2026-12-19 08:30 — diseno: biblioteca y colecciones con la forma de la especificacion

Lo que ya se ve en las capturas del emulador (compilacion `689df90`):

- Biblioteca: titulo grande "Biblioteca" (34 sp) que se encoge al hacer scroll, capsula
  "Seleccionar", menu, encabezado de dia "Hoy", rejilla de 3 columnas y barra inferior de ancho
  completo con etiquetas Biblioteca / Colecciones / Buscar.
- Conmutador Anos | Meses | Dias bajo el titulo (`SelectorVista`), que agrupa la rejilla por mes o
  por ano usando los ajustes que ya trae ReFra. Es el "zoom out" de Apple Photos como control que
  se puede tocar; el gesto de pellizcar no esta hecho.
- Colecciones: barra Apple con titulo "Colecciones" y las secciones de ReFra (Papelera, Favoritos,
  Caja fuerte, Albumes, Tipos de contenido). En `142feb3` las pastillas de color pasan a tarjetas
  blancas con borde fino y desaparece "Mostrar mas": todas las secciones a la vista.
- Buscar: campo redondeado, sugerencias, tipos de medio y la tarjeta de busqueda inteligente.
- La app habla espanol siempre: el idioma se fija en `GalleryApp.attachBaseContext`, no depende
  del idioma del telefono (el emulador estaba en ingles y por eso las capturas salian en ingles).

Lo que NO esta hecho y no se va a presentar como hecho:

- Recuerdos como carrusel de tarjetas dentro de Colecciones. ReFra ya tiene la pantalla de
  Recuerdos y su acceso en Colecciones; falta el carrusel grande al estilo Apple.
- El gesto de pellizcar para pasar de Dias a Meses y Anos (hay conmutador, no gesto).
- Meses y Anos como rejilla de tarjetas con portada y recuento (hoy es la misma rejilla agrupada).
- Las tarjetas de Album al estilo Apple (hoy son las tarjetas de ReFra con sus chips).
- Captura del visor con una foto abierta: el flujo de Maestro no llegaba a abrirla; corregido en
  `6093368` (reabre la app y toca una foto).

## 2026-12-19 09:10 — idioma y capturas al dia

- La busqueda paso a espanol: 181 cadenas traducidas en `feature/classifier`
  (`values-es-rES/strings.xml`), que era el unico modulo de pantallas visibles sin traducir.
- El asistente de primera vez (93 cadenas) y el panel de informacion de la foto (66) tambien estan
  en espanol.
- Sigue SIN traducir el modulo de ajustes (972 cadenas), mas las pantallas menores de Ocultos (73)
  y el selector de archivos (29). Con el telefono en espanol esas pantallas se ven en ingles.
- Capturas del emulador (compilacion `94a01ae`): biblioteca con titulo grande y conmutador
  Dias/Meses/Anos; colecciones con las seis secciones sobre fondo agrupado y tarjetas blancas;
  busqueda en espanol; visor abierto en una foto (con su hoja de ayuda la primera vez).

## 2026-12-19 09:15 — entrega preparada (no enviada a Toby)

- Enlace publico del instalador (Worker `galeria-webdav`, ruta `/apk/`):
  `https://galeria-webdav.cesarronier.workers.dev/apk/galeria-6.0.0-arm64.apk`
- Tamano: 210.516.639 bytes. sha256: `bd91e34e1d0cd32c0ef4375adab490b4ab54e1b3aafb649c617663c297f6061f`
  (comprobado bajando otra vez desde el enlace).
- Copia en R2 `boveda-respaldo/apk/galeria-6.0.0-arm64.apk`.
- Firmado con la llave permanente (alias `clave-toby`).
- Capturas revisadas: `01-biblioteca`, `02-colecciones`, `03-buscar`, `04-visor` de la corrida
  50488476650 (commit 94a01ae), en el artefacto `capturas`.

**No se manda a Toby hasta que el diseno este completo.** Lo que falta, en orden de importancia:

1. Ajustes en ingles (972 cadenas), Ocultos (73) y selector de archivos (29).
2. Recuerdos: carrusel de tarjetas dentro de Colecciones (la pantalla y la entrada ya existen).
3. Meses y Anos: rejilla de tarjetas con portada y recuento, y el gesto de pellizcar.
4. Tarjetas de album al estilo de la especificacion.

## 2026-12-19 18:00 — miniaturas por el sistema (cambio de fondo pedido por Toby)

Decision de Toby (por el padre, 17:56): dejar de decodificar miniaturas con el motor propio en la
biblioteca y usar el del sistema, como la galeria del telefono; y sacar cualquier decodificacion o
reciclado del hilo que dibuja.

- `core/image/SistemaThumbnailRenderer.kt` (nuevo): pide `MediaStore.loadThumbnail` al tamano de la
  celda, decodifica en `Dispatchers.IO`, guarda en un `LruCache` y dibuja. Se conecta en
  `SetupMediaProviders` (`LocalMediaImageRenderer`). El decodificador propio (Glide + codecs raros)
  queda como respaldo: cuando el sistema no da miniatura, cuando el modelo no es `content://`, en
  Android < 29 y cuando se pide tamano completo (visor, lado > 640 px).
- Medido antes del cambio, en la prueba de 3000 fotos con un nucleo (corrida 50540544386, commit
  08be31b): 26 bloqueos del hilo principal, 17.363 ms en total, media 668 ms, el peor 2022 ms.
  Esa es la linea base para comparar el despues.
- El diagnostico compacto (8 marcos por bloqueo) ya esta en `b8aa3a0`.
- Pendiente: comparar la misma prueba con el cambio, y que Toby lo pruebe en su telefono.

## 2026-12-19 16:50 — diagnostico dentro de la app y pantallas nuevas vistas

- Toby sigue viendo bloqueos en su telefono con 6.0.1 y 6.0.2, pero su biblioteca son ~280 fotos y el emulador no reproduce nada ni con 3000 y un nucleo. Dejo de suponer: la app se mide a si misma.
- `Diagnostico.kt` + `DiagnosticoPantalla.kt` (Ajustes > Diagnostico): anota cada bloqueo del hilo principal con hora, pantalla, memoria y pila, y lo comparte como texto con un boton. Entregado en 6.0.3 (sha256 `4acdb72c526a05b261d5d22f094953ad888c2d7a80f782d02714301c76a8449e`).
- Primer informe de Toby: bloqueos de 517 y 568 ms, memoria 36 MB de 512 MB (no es memoria ni volumen), pero la pila salia desde el callback de Choreographer: no senalaba al culpable.
- Arreglo del diagnostico en `08be31b`: un hilo aparte mira al hilo principal cada 120 ms y copia SU pila cuando lleva mas de 400 ms trabajando; ademas etiqueta Colecciones y Buscar. Con eso la pila trae el trabajo real.
- Tambien en 6.0.3: cache de miniaturas de Sketch del 70% al 30% de la memoria disponible, y la rejilla de Dias congelada (no recibe fotos) mientras Meses o Anos esta encima.
- Pantallas nuevas verificadas con capturas: Ajustes > Limpieza (interruptor, aviso de permiso, intervalo 3/4/6/12/24 h, edad 7/30/60/90 dias, carpetas, papelera) y Ajustes > Diagnostico (texto, Compartir diagnostico, Vaciar, informe).

## 2026-12-19 13:46 — el bloqueo de Biblioteca > Meses: que se midio y que se arreglo

Toby reporto (12:07 y 12:24) que la 6.0.0 se traba en Biblioteca > Meses, con el pellizco y tambien tocando rapido Dias-Meses-Anos.

Medido, no supuesto:
- Corridas 50509122462 (600 fotos, ciclo lento) y 50510815655 (600 fotos, toques rapidos): el emulador NO reproduce el "no responde". Pero dejan numeros: con 600 fotos los primeros fotogramas de la biblioteca tardan 2,7 s y 3,1 s (Davey) y el GC suelta 22 MB de golpe.
- `VistaMesesAnos.kt` agrupaba TODA la biblioteca en el hilo principal dentro de la composicion, y el flujo de fotos emite muchas veces mientras la app indexa: cada emision volvia a agrupar en el hilo que dibuja.
- Arreglo en `7f585ce`: agrupar sale a `Dispatchers.Default` con 120 ms de espera para juntar rafagas, tope de 36 tarjetas con "Ver mas" y aviso "Preparando los meses…".
- Corrida 50516022177 (3000 fotos, un solo nucleo, toques rapidos): SIN ANR. Cambios de vista en 40–350 ms y agrupar en 1–7 ms. Registros con la etiqueta `GaleriaVista`.

Lo que queda abierto y medido: la rejilla de Dias se reconstruye entera en cada cambio de vista (2,7–3,1 s la primera vez con 600 fotos en el emulador). Si Toby vuelve a ver el bloqueo, ese es el siguiente punto: mantener la rejilla compuesta mientras se muestra Meses/Anos, con un fondo que trague los toques para que no se pulse una foto invisible.

APK entregada: `https://galeria-webdav.cesarronier.workers.dev/apk/galeria-6.0.1-arm64.apk`, 210.713.312 bytes, sha256 `ccfa1acb446e4cfbb3b9695b05a89a80caf177850bdde6afa64d0025f5d5d69f`.

## 2026-12-19 12:25 — Limpieza dentro de la galeria (modulo nuevo)

Orden del padre: arrancar el modulo de Limpieza que Toby aprobo, con lo que el ya definio en su app Limpieza 1.5 (carpetas elegidas por el, intervalo personalizable, gratis y sin Google).

Hecho en `f8c397b` (sin tocar nada del diseno):
- `app/commonApp/src/androidMain/kotlin/com/dot/gallery/limpieza/Limpieza.kt`: `LimpiezaPrefs` (carpetas, intervalo en horas, edad minima, ultima corrida), `PapeleraLimpieza` (copia el archivo a la carpeta privada y borra el original; a los 30 dias se borra de verdad; se puede recuperar), `MotorLimpieza` (consulta MediaStore por carpeta y edad, salta favoritos y papelera, maximo 300 por corrida, avisa al terminar) y `VigilanteLimpieza` (alarma exacta cada intervalo + vigilante que avisa si una corrida no ocurre; receptores de arranque y de actualizacion de la app).
- `LimpiezaPantalla.kt` en Ajustes: interruptor, intervalo (3/4/6/12/24 h), edad (7/30/60/90 dias), carpetas del telefono con su nombre corto, papelera con recuperar y vaciar, ultima corrida y boton "Probar ahora".
- Cableado: `SettingsRoute.LIMPIEZA`, `Screen.SettingsLimpiezaScreen`, fila en el panel de Ajustes, entrada en el grafo de navegacion y receptores en el manifiesto.
- Requisito real: sin el permiso de "modificar fotos" (MANAGE_MEDIA) la app no puede borrar en segundo plano. La pantalla lo detecta, avisa y lleva al permiso; el vigilante tambien avisa si falta. Sin permiso no se toca ni una foto.

## 2026-12-19 12:01 — APK completa entregada

- Compilacion `257dec1` verde (corrida 50503887403): APK arm64 con todos los arreglos y el pellizco.
- Entregada: `https://galeria-webdav.cesarronier.workers.dev/apk/galeria-6.0.0-arm64.apk`, 210.696.704 bytes, sha256 `240e46ba0432143d6dd681571391f08490f5b995870ab1b3dee12dec87f1e746`, firma permanente verificada, copia en `boveda-respaldo/apk/galeria-6.0.0-arm64.apk`.
- Comprobada en emulador Android 14 antes de mandarla: abre, recorre asistente, Biblioteca (Dias/Meses/Anos), Colecciones, Buscar, Visor y Ajustes en claro y oscuro, sin cerrarse.
- El pellizco no se pudo probar en el emulador (Maestro no hace gestos de dos dedos); se le dijo a Toby tal cual.
- Avisado: los modelos ya descargados (527,7 MB) se conservan al actualizar, mismo paquete y misma llave.

## 2026-12-19 11:17 — arreglos de la grabacion de Toby y pellizco

Orden del padre: Toby aprobo la APK ("ya la APK de Gallery la doy por aprobada") y quiere UNA sola APK completa con todo dentro, no mas versiones de prueba. La proxima compilacion se le manda encima de la que tiene (mismo paquete y llave).

Aplicado en `257dec1`:
- Asistente, paso 2: fuera el selector de nombre e icono y el aviso de reinicio; ahora una fila fija con el icono de la familia y "Galería" (`SetupLooksFeelContent.kt`).
- Asistente, paso 3: solo WebDAV (`SetupScreen.kt`, `listOf(ProviderType.WEBDAV)`), y el subtitulo dice que es para copiar a su servidor por WebDAV.
- Albumes: nombres de carpeta del telefono traducidos y limpios (Camara, Capturas, Grabaciones, Imagenes, Descargas, Videos, WhatsApp...) con `AlbumDisplayName` en `core/domain/util`, aplicado solo al mostrar; la identidad del album (id, ruta) no cambia.
- Colecciones: el recuento ya no corta la etiqueta ("Papel..."); en tarjetas estrechas el numero se aparta (`ShortcutTileContent.kt`).
- Buscar: la lista sube por encima del teclado (`imePadding`) y al desplazarla el teclado se cierra solo, asi que la fila de Tipos de contenido se ve.
- Busqueda inteligente: el texto dice que descarga un modelo de IA una vez y ocupa espacio.
- Pellizco de Apple Fotos: `PellizcarVista.kt` (solo consume con dos dedos, no toca el arrastre de un dedo). Dias -> Meses -> Anos al juntar los dedos, y de vuelta al separarlos; enganchado en `TimelineScreen.kt` y en `VistaMesesAnos`.
- Comprobado antes: la rejilla de Meses y Anos se dibuja (capturas `01b-meses` y `01c-anios` de la corrida 50500878713): tarjeta de mes con nombre y capsula de recuento, y tarjeta de ano agrupada por ano.

## 2026-12-19 10:48 — APK de prueba entregado y cambio de flujo

- Orden de Toby (por el padre, 10:46): se acaba el bucle de capturas. Se entrega el APK de prueba y una lista corta de lo que el confirma pantalla por pantalla; el revisa directo. Lo que NO se relaja: el APK abre y no se cierra, y eso se comprueba antes de mandarlo.
- Compilacion `247678a` verde (corrida 50495043117), despues de arreglar dos errores de tipos: `recuerdos` es nullable en `LibraryScreen.kt` y `AsyncImage` de este Sketch quiere la uri como texto en `VistaMesesAnos.kt`.
- APK arm64 entregado: `https://galeria-webdav.cesarronier.workers.dev/apk/galeria-prueba-247678a-arm64.apk`, 210.844.044 bytes, sha256 `635066e6d90d2ef9e018ca7573a2e895ed5dbf34bb3f945b807030c678d05984`, firma permanente verificada con apksigner, copia en `boveda-respaldo/apk/`.
- Comprobado en emulador Android 14 (corrida de capturas 50499667031): instala, abre, recorre asistente, Biblioteca, Colecciones, Buscar, Visor y Ajustes, en claro y oscuro, sin cerrarse.
- Capturas en dos pasadas: `ci/capturas.yaml` en claro y `ci/capturas-oscuro.yaml` despues de `adb shell cmd uimode night yes`. El recogedor de ficheros ya toma tambien `01b/01c/n1b/n1c` (antes se le escapaban por el patron de `find`).
- Falta: gesto de pellizcar para Dias -> Meses -> Anos. La rejilla de Meses y Anos se confirma con la corrida 50500878713.

## Siguiente modulo despues del diseno: Limpieza dentro de la galeria

Decision de Toby (aprobada con pulgar arriba, comunicada el 2026-12-19 09:10): el motor de la app
Limpieza va DENTRO de la galeria, para no tener dos apps, con una opcion para automatizar el borrado
de capturas de pantalla.

**Cuando:** cuando el diseno de la galeria este terminado. No se toca antes ni se desvia de
Colecciones, Meses y Anos, Recuerdos y buscador.

**Que hay que traer de Limpieza 1.5 (ya probada y aprobada por Toby hoy, es traerla, no inventarla):**

- Reglas por carpeta o album (que se limpia y que no).
- Intervalo entre corridas.
- Umbral de edad (borrar lo que tenga mas de X dias).
- Papelera propia con 30 dias antes de borrar de verdad.
- Aviso de que la corrida ocurrio.
- Vigilante que avisa si una corrida no ocurre (el mismo patron del perro guardian de la copia:
  alarma exacta + receptor de arranque).

## Pendiente inmediato

- Correr `.github/workflows/avisos.yml` contra la compilacion `2fd992e` y mirar la captura
  `03-aviso-app-cerrada.png`: si el aviso no esta, el punto 1 de Toby NO cumple y hay que decirlo.
- Volver a capturar con la barra superior nueva y la barra inferior con etiquetas.

## Pendiente inmediato (anterior)

- Mirar el artefacto `capturas` de la corrida 50434128579 cuando termine y decidir la siguiente pegada de diseno con los ojos en la pantalla, no en la especificacion.
- Envio de avisos desde el Worker (FCM v1 con cuenta de servicio) y su prueba en el emulador con la app cerrada.
- Interruptor de sincronizacion: comprobar en la app que el alta de cuenta WebDAV trae su propio interruptor y que nace apagado.

## Pendiente, en orden

1. Primera compilacion verde y APK firmado descargado.
2. Brief de diseno a Gemini (capturas reales de Apple Photos + buscador estilo Google Photos) y especificacion de vuelta: pantallas, medidas, tipografia, colores.
3. Implementacion del diseno: tema, navegacion Biblioteca/Colecciones, visor, buscador, espanol, icono de la familia.
4. Interruptor de sincronizacion por cuenta, APAGADO de fabrica, y puerta de subida a R2 (WebDAV en un Worker; ReFra ya habla WebDAV).
5. Perro guardian (aviso push con la app cerrada y vigilancia de que el mecanismo sigue vivo), igual que Notas: FCM en la app + envio desde el servidor. Notas lo resuelve en `app/src/main/java/app/avisos/notas/AvisosFcm.java` (FirebaseMessagingService; si la app esta cerrada deja aviso en la barra, si esta abierta pide sincronizar) y lo prueba en `.github/workflows/avisos.yml` con el emulador y la app cerrada.
6. Capturas de todas las pantallas en claro y oscuro, revisadas antes de entregar.
7. APK al Worker (`recordatorios-api.cesarronier.workers.dev/apk/`) y a `boveda-respaldo/apk/`, con tamano y sha256 verificados.

## Reglas de la casa que aplican

- No tocar lo que ya funciona; una sola pegada por tanda.
- Revisar las capturas antes de mandar nada.
- Nada de datos personales en repos publicos (el repo es publico: no subir fotos, ni tokens, ni la llave).
- Todo lo que se construye queda en su repositorio; los borradores se borran.

### 18:14 - Arreglo del cargador del sistema
- La compilacion del commit `1dc3ee1` fallo en `:app:commonApp:compileAndroidMain`:
  `MediaUtilsProvider.kt:361 @Composable invocations can only happen from the context of a @Composable function`.
  Causa: el cargador se creaba como valor por defecto de la funcion.
- Arreglo en el commit `b350b3f`: el cargador se crea dentro de la funcion (`remember(context.applicationContext)`).
- Compilacion nueva: run 50546531430. La anterior (50544828368) cancelada.
- Siguiente: capturas + medicion ANR contra la linea base (26 bloqueos, 17 363 ms), APK 6.0.5.

### 19:02 - APK 6.0.5 publicada (cargador del sistema)
- Compilacion en verde: run 50546531430 (commit `b350b3f`, mas `e5a81fb` que solo toca este archivo).
- APK arm64: 210 729 812 bytes, sha256 `36a2dd656f06c544426ee0bc434f814e0602287229884f288e5d3d1faab7fdb6`,
  version 6.0.0 (60009), firma `ded42ea7...366a` (la de siempre).
- Publicada en `https://galeria-webdav.cesarronier.workers.dev/apk/galeria-6.0.5-arm64.apk`
  y copia en `boveda-respaldo`. Descargada del Worker y el sha256 coincide.
- Capturas de esta compilacion revisadas: Biblioteca (Dias), Meses y Anios cargan sin huecos y sin cierres.
- Pendiente: medicion de bloqueos de hilo principal (corrida anr 50551198200) contra la linea base
  de la version anterior: 26 bloqueos, 17 363 ms, peor 2022 ms.

### 19:13 - Lag: causa encontrada y espanol completo
Causa del lag, medida y no supuesta: el desenfoque de fondo (Haze) de las barras y la
captura de la rejilla en cada cuadro. En el emulador el propio sistema lo dice:
`Davey! duration=2086ms` con 1,8 s dentro de `SwapBuffers` (GPU dibujando el efecto).
En el telefono de Toby salen `RenderEffect.createBlendModeEffect`, `HardwareRenderer.nSyncAndDrawFrame`,
`Canvas.<init>` y `RecordingCanvas.recycle` en cada cuadro. Venia encendido de fabrica
(`SettingsKeys.allowBlur` por defecto true en Android 12+).

Medicion 6.0.5 en el emulador (misma prueba): 31 bloqueos, 29 031 ms, peor 2 126 ms.
Linea base 6.0.4: 26 bloqueos, 17 363 ms, peor 2 022 ms.

Cambios (commit afd7036):
- `allowBlur` por defecto false; `LocalBlurEnabled` corta el efecto de raiz cuando esta apagado.
- Fuera `hazeSource` de las rejillas (Dias y mosaico, en TimelineMediaContent y MediaScreen).
- Cache de miniaturas medida en bytes (1/8 del heap, 24-64 MB) y maximo 4 decodificaciones a la vez.
- Cache de Glide del 30 % al 15 %.
- El vigilante del diagnostico ya no copia la pila del hilo principal cada 120 ms.

Espanol: 2 955 cadenas traducidas. 0 sin traducir en los recursos de todas las pantallas
(editor 918, ayuda 1 561, carpeta privada 157, visor 180, duplicados y ajustes 139).
El archivo `values-es-rES/help_strings.xml` del modulo de ayuda se renombro a `strings.xml`.

Commit con todo: c381e41.

## Traspaso 19 dic 8:51 PM

### Que esta corriendo ahora
- Corrida `ce57dde` (Galeria - compilar APK): es la primera con cache de Gradle encendido.
  Se esperan los minutos de cada job apk (frio: arm64 29 min 20 s, x86_64 23 min 39 s).
- Falta el numero que decide la entrega: los huecos entre cuadros de la version nueva,
  medidos con `anr.yml` sobre el APK x86_64 de `ce57dde`.

### Que numero falta y como se saca
1. Bajar el run_id de la corrida de `ce57dde` (API de GitHub, repo `toby-builds/galeria`).
2. `POST /repos/toby-builds/galeria/actions/workflows/anr.yml/dispatches` con
   `{"ref":"main","inputs":{"run_id":"<run_id>"}}`.
3. Bajar el artefacto `anr` de esa corrida y contar las lineas `bloqueo de N ms en <pantalla>`
   del `logcat.txt`. El instrumento nuevo mide el hueco real entre cuadros (Choreographer).
4. Criterio de entrega: en "Biblioteca Dias" el peor hueco por debajo de 500 ms y casi ninguno
   por encima de 400. Referencia de lo malo: el telefono de Toby con la 6.0.5 dio bloqueos de
   2 017, 3 643, 5 150, 6 801, 8 332, 9 935, 11 537 y 13 038 ms.

### Donde esta cada cosa
- Repo: `toby-builds/galeria`. Token de push en `/tmp/tok.txt` (caja workspace).
- Flujos: `.github/workflows/compilar.yml` (solo compila y sube APK), `capturas.yml` y `anr.yml`
  (a mano, `workflow_dispatch`, con tope de arranque del emulador de 300 s y limpieza de
  `crashpad_handler`). Scripts: `ci/capturas.sh`, `ci/anr.sh`, flujos Maestro `ci/*.yaml`.
- Publicacion: Worker `https://galeria-webdav.cesarronier.workers.dev/apk/<nombre>`, token de
  Cloudflare en `/tmp/cf/tok_8_6`, cuenta `74d3a8c8ff9357aca6c0fd816b735b23`, con
  `npx --yes wrangler@3 r2 object put galeria/apk/<nombre> --file <ruta>` y copia en `boveda-respaldo`.
- Firma esperada del APK: SHA-256 `ded42ea79503d6662518a61ad80146d537541599ddfe2e314b10439a8c76366a`
  (`java -jar /tmp/bt/android-14/lib/apksigner.jar verify --print-certs <apk>`).
- APK arm64 de `c381e41` ya descargado y sin publicar: 211 173 526 bytes,
  sha256 `4b7789f55ae3a578b8497bf8de3efd985a84c8a953c029d001b461f9543b46ad`.

### Verificado
- El lag NO es el telefono: en el emulador el cuadro tardaba 2 086 ms y 1 800 se iban en
  `SwapBuffers` (GPU) dibujando el desenfoque. En el telefono de Toby, mismas pilas:
  `RenderEffect.createBlendModeEffect`, `HardwareRenderer.nSyncAndDrawFrame`, `Canvas.<init>`.
- Desenfoque apagado por defecto (`SettingsKeys.allowBlur = false`), `LocalBlurEnabled` corta el
  efecto de raiz, sin `hazeSource` en las rejillas, cache de miniaturas en bytes, Glide al 15 %.
- Espanol: 0 cadenas sin traducir en los recursos de todas las pantallas (2 955 nuevas).
  Revisado en capturas: Ajustes y Limpieza se ven enteros en espanol.
- La rejilla SI esta virtualizada (`LazyVerticalGrid` con claves en `MediaGrid.kt`).

### NO verificado
- Que el arreglo del lag funcione en el telefono de Toby. Falta el numero del punto 2.
- Que la 6.0.6 abra sin cerrarse en un telefono real (solo emulador).
- Compose Preview Screenshot Testing (capturas sin emulador): no empezado, va en su propia
  compilacion. Plan: plugin `com.android.compose.screenshot`, previews de las pantallas
  principales en `screenshotTest`, `./gradlew validateDebugScreenshotTest`.
- El instrumento viejo del diagnostico media mal (tiempo acumulado). Los numeros de 26 y 31
  bloqueos de las corridas viejas no son comparables con los de ahora.

## 2026-12-19 21:20 — 6.0.6 entregada y el flujo de capturas optimizado

- Compilacion `ce57dde` con cache de Gradle caliente: arm64 **16 min 55 s** (frio 29 min 20 s),
  x86_64 **12 min 14 s** (frio 23 min 39 s).
- APK arm64 publicada: `https://galeria-webdav.cesarronier.workers.dev/apk/galeria-6.0.6-arm64.apk`,
  211 173 526 bytes, sha256 `6063f801a7c1a45017fe18b30fb2a79078e9671cfbc03ed86ef804ca2f195bef`,
  version 6.0.0 (600094), firma `ded42ea7...366a` (la de siempre). Copia en
  `boveda-respaldo/galeria/apk/galeria-6.0.6-arm64.apk`. sha256 comprobado bajando del Worker.
- Medicion (corrida anr 50562924778, emulador, 3000 fotos, un nucleo, instrumento nuevo):
  **2 huecos anotados y los dos al arrancar** ("inicio"): 1233 y 1916 ms. En "Biblioteca Dias"
  **ninguno por encima de 400 ms**. Agrupar Meses 32 ms y Anos 1 ms. Referencia mala: telefono
  con 6.0.5, de 2017 a 13 038 ms.
- Capturas de la misma compilacion revisadas: Biblioteca (Dias), Meses, Colecciones, Buscar y
  Ajustes en espanol.
- Visto en las capturas y pendiente: el carrusel de Colecciones se titula "Recuerdos" pero
  muestra el album "Pictures"; el nombre de album "Pictures" no esta traducido; el arranque
  conserva un hueco de 1,9 s y el diagnostico solo deja el numero en el logcat, no la pila.
- Flujo de capturas optimizado (`ci/capturas.sh` y `.github/workflows/capturas.yml`):
  fotos de prueba en `ci/fotos` (ya no se bajan de internet), sin esperas fijas (se espera por
  condicion real: servicios de Android, idioma, 12 fotos en MediaStore, modo oscuro), Maestro
  una sola vez (el modo oscuro es el input `oscuro`), tope de shell de 300 s en cada comando de
  adb y de Maestro, adb reiniciado antes de lanzar el emulador, tope del trabajo de 60 a 30
  minutos y reintento automatico solo si el intento murio por tiempo o por "device offline".
  Antes: 13 min 30 s el trabajo completo (01:05:30 a 01:19:00). Sin cache del AVD.

## 2026-12-19 23:59 — 6.0.7 publicada (tanda de seis arreglos)

- Compilacion `e6ddd4c` en verde: arm64 19 min 59 s, x86_64 21 min 48 s.
- APK: `https://galeria-webdav.cesarronier.workers.dev/apk/galeria-6.0.7-arm64.apk`,
  211 157 142 bytes, sha256 `2bf43a2cde692c4ecd7697ecea3e2c80134ff2030c412244793b51a74979c3e8`,
  version 6.0.0 (600094), firma `ded42ea7...366a`. Copia en `boveda-respaldo/galeria/apk/`.
  sha256 comprobado bajando del Worker.
- Trae: Recuerdos abre (tarjeta al visor + "Ver todo" a la lista), reintentos de miniatura,
  carrusel sin esqueleto infinito, titulo grande animado, vigilante de fotogramas sin mantener
  el reloj vivo, y miniaturas de 8 a la vez con cache mas grande.
- Arranque en frio medido con marcas propias (12 fotos): `am start -W` 899 ms, biblioteca con
  12 fotos 958 ms, primera miniatura 1055 ms, modelos de IA listos 1209 ms.
- Huecos con 3000 fotos y un nucleo, dos corridas: Biblioteca Dias 416 ms en las dos (16 ms por
  encima del criterio de 400), una sola vez y 228 ms antes de la primera foto: es la primera
  composicion, no el tope de miniaturas. Arranque: 400 a 2449 ms, dentro de la ventana de
  "modelos de IA listos a 1606-2230 ms".
- Capturas: 7 min 15 s (antes 13 min 30 s), pero el guion se corto al salir de la app con
  "atras" tras Meses/Años; solo Biblioteca quedo revisada con los ojos (12 miniaturas, sin
  celdas grises, todo en espanol). Corregido el guion: se vuelve a Dias tocando el chip.
- El almacenamiento del emulador se comprueba escribiendo (`touch`), no con `test -d`: el
  montaje puede existir y estar muerto ("Transport endpoint is not connected").

## 2026-12-20 04:25 — 6.0.8 publicada (todo en espanol, revisada pantalla por pantalla)

- Compilacion `7b4b789` en verde (versionCode 60011). APK:
  `https://galeria-webdav.cesarronier.workers.dev/apk/galeria-6.0.8-arm64.apk`,
  211 156 042 bytes, sha256 `2f069a5d1e2f0a42bb6db68c39476e88492cf20dc79e333eb38eb8c493ae6716`,
  version 6.0.0 (600114), misma llave de firma que la 6.0.7. Copia en `boveda-respaldo/galeria/apk/`
  (subida por la API S3 de R2 con firma SigV4; el token con X-Auth-Email/X-Auth-Key no sirve para R2).
  sha256 comprobado bajando del Worker.
- Textos: se tradujeron 159 cadenas del espanol que seguian en ingles (Recuerdos y toda la
  seccion de nube: copia, enlaces compartidos, personas, avanzado). Ya no queda ninguna cadena
  del espanol igual al ingles salvo "Error", que se escribe igual. **Pendiente: la seccion Ayuda
  (563 cadenas largas, modulo `feature/help`) sigue en ingles.**
- Revision con los ojos sobre el APK publicado (corrida de capturas con 12 fotos): Biblioteca
  Dias, Meses, Anios, Colecciones (carrusel de Recuerdos + albumes), Recuerdos (ya en espanol),
  Papelera, Duplicados, Buscar y Visor (abre la foto, con su aviso de primera vez en espanol).
  No quedaron vistos: un mes abierto (el toque del recorrido no llega) y el visor con el aviso
  cerrado.
- Numeros del banco de 3000 fotos y un nucleo (peor hueco en Biblioteca Dias, una corrida cada uno):
  6.0.7 -> 416, 416, 449, 516 (mediana 432,5). 6.0.8 -> 433, 599, 416 y una sin ningun bloqueo
  (mediana 424,5). **El criterio de 400 ms sigue sin cumplirse en las dos.** El vigilante muestrea
  cada 250 ms y solo anota lo que pasa de 400, asi que 416 y 449 son el mismo numero: la
  comparacion util es la mediana, no la corrida suelta. El hueco esta en la primera composicion
  cuando la biblioteca pasa de 250 a 3000 fotos, compitiendo con la carga de los modelos de IA.
- Flujo de capturas: ahora recoge las imagenes aunque el intento muera al final (antes un tiempo
  agotado en el ultimo paso tiraba todo el recorrido), el visor va al final (el "atras" dentro
  del visor deja a Maestro esperando) y si la app no ve ninguna foto se reintenta como fallo del
  emulador. El emulador fallo 4 de 6 corridas esta noche (almacenamiento o dispositivo caidos).
- Capturas dibujadas en la computadora (`app/screenshots`, `capturas-computadora.yml`): el flujo
  no habia llegado nunca al repositorio (el `.gitignore` ignora los directorios con punto) y el
  plugin exige `testOptions.unitTests.isIncludeAndroidResources`. Ahora configura, pero la tarea
  no descubre las vistas previas ("no tests discovered"): falta averiguar el porque.

## 2026-12-20 11:30 — 6.0.10 publicada (funciones inteligentes: aviso, espera, Wi-Fi y chips)

- Compilacion `2d17729a` en verde (versionCode 60014, 32 minutos). El primer intento
  (`7421fe58`) fallo en el modulo de ajustes por dos imports que faltaban
  (`option_models_wifi_title` / `_summary`): puesto y recompilado.
- APK arm64: `https://galeria-webdav.cesarronier.workers.dev/apk/galeria-6.0.10-arm64.apk`,
  211.091.014 bytes, sha256 `e8818d9e1d1972ac1f6baab52a60425532c756808032343183027bf4c2c7f9d9`,
  version 6.0.0 (600144), misma llave de firma. sha256 comprobado bajando del Worker.
- **Regla de almacenamiento nueva (aprobada por Toby):** cada build sube el instalador UNA sola
  vez, al bucket que le toca (`galeria/apk`), y al publicar se borra la anterior en el mismo paso.
  Prohibido el mismo APK en dos buckets. Los reversos guardados a proposito llevan nombre que lo
  dice y no se borran solos. Ya no se sube copia a `boveda-respaldo`.
  Estado del bucket tras publicar: `apk/galeria-6.0.10-arm64.apk` (211.091.014) y
  `apk/galeria-6.0.9-arm64.apk` (211.205.182, reverso). Total 422 MB.
- Contenido: interruptor "Descargar modelos solo con Wi-Fi" (encendido de fabrica, constraint
  `requiresUnmeteredNetwork` en la descarga de modelos); aviso en la barra al terminar el escaneo
  (solo con la app cerrada, id 13); la tarjeta del escaneo dice "En espera" con el motivo
  (cargador, bateria baja, o el sistema aun no lo arranco) en vez de "Escaneando"; y los chips de
  carpeta se distinguen cuando el nombre corto se repite ("Camara (DCIM)" / "Camara (Pictures)",
  "WhatsApp (interno)" / "WhatsApp (SD)"), con una linea "Elegidas: ..." debajo.
- Mediciones (peor hueco en Biblioteca Dias, una cifra por corrida, mediana de dos):
  60014 -> 549 y 416 (mediana 482,5). 6.0.9 -> 449 y 499 (mediana 474). **Las dos por encima del
  criterio de 400 ms**; la diferencia de 8,5 ms es ruido y en esta tanda no se toco la biblioteca.
  Arranque: 2033 y 2216 ms contra 2066 y 2399 de la 6.0.9.
- Revision con los ojos (corrida 50641154606, en verde): 01-biblioteca, 06a/06b/06c de Limpieza
  (chips ya distinguidos, selector en espanol), 07 funciones inteligentes, 07a busqueda
  inteligente, 07b el interruptor de Wi-Fi con acentos, 07c datos del escaneo. **El texto
  "En espera" no salio en ninguna imagen**: en el emulador no hubo escaneo activo esperando. El
  aviso en la barra tampoco se pudo ver.
- Flujo de capturas: el recorrido nuevo hace que Maestro tarde 5,5 minutos y moria con el tope de
  300 s; ahora el tope de Maestro es 600 s. El emulador perdio el almacenamiento en tres corridas
  seguidas ("MediaStore no las vio", "la app ve fotos: 0"); la cuarta salio en verde. Ojo: el
  recorrido parte "Pictures/WhatsApp Images" en dos carpetas por el espacio, asi que el emulador
  nunca tuvo esa carpeta.

## 2026-12-21 — Subida de fotos (encargo de Toby)

- Paquete nuevo `com.toby.galeria.subida` (todo dentro de `app/commonApp/src/androidMain`):
  - `SubidaPrefs`: interruptor `activa` APAGADO por defecto, destino, alcance, datos del R2, marcas de tiempo.
  - `Destino.kt`: interfaz `Destino` (id, nombre, detalle, probar, subir) y `DestinoWebDav` para el R2 por WebDAV. Mega queda fuera a proposito: su API pide login con derivacion de clave y subida cifrada, y no se puede probar sin la cuenta de Toby. En el selector aparece como "Pronto — falta conectarlo".
  - `MotorSubida`: recorre MediaStore (solo imagenes), copia cada foto a cache y la sube; en "todo" no repite lo que ya esta arriba; deja marca de revision para "solo lo nuevo".
  - `SubidaEstado`: estado por foto (pendiente/subiendo/subida/fallo + motivo) en SharedPreferences.
  - `SubidaProgramada` + `ServicioSubida`: alarma cada 15 min (`setAndAllowWhileIdle`), receptor que arranca un servicio en primer plano, rearme al encender el telefono. Encender el interruptor arma la primera pasada en 1 minuto; apagarlo la desarma.
  - `SubidaPantalla`: pantalla "Subir" en Ajustes (fila propia, texto fijo en espanol), con interruptor, selector de destino, datos del R2 con "Guardar y probar", alcance nuevos/todo, contadores, "Subir ahora"/"Subir todo" y lista de fallos con su motivo.
- Manifest: servicio `dataSync`, receptores y permisos ya existentes.
- Prueba en el emulador: `.github/workflows/subida.yml` + `ci/subida.sh` + `ci/subida-parte1.yaml`/`ci/subida-parte2.yaml`. Monta wsgidav en el host, enciende el interruptor por la interfaz, mete una foto nueva y espera la pasada automatica; luego "Subir todo". Falla si el servidor no recibe los archivos.
- Primera prueba con subida real: corrida 50834232294, 3 fotos en `/galeria/` con sus bytes exactos.
- APK de prueba (no oficial): release `prueba-subida-600144`.

## Pendiente (mismo encargo)

1. Mega como destino real, cuando se pueda probar con la cuenta de Toby.
2. Cifrado encima de la subida (siguiente pasada aprobada).
3. Arreglo de la busqueda (pedido por Toby, va despues de la subida): resultados en dos secciones (Personas y Textos), la difusa solo por nombre de archivo y album con umbral alto, y el contador con las coincidencias reales. Hoy `allMedia.parseFuzzySearch(query)` compara contra `UriMedia.toString()` y por eso "hija" devuelve 120 fotos.
