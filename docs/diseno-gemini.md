BRIEF DE DISENO — APP DE GALERIA PERSONAL PARA ANDROID Eres el disenador de una app de fotos person…

BRIEF DE DISENO — APP DE GALERIA PERSONAL PARA ANDROID




Eres el disenador de una app de fotos personal para Android. La app se construye sobre una base open source llamada ReFra (Kotlin Multiplatform + Jetpack Compose, Material 3), pero el diseno NO puede parecer Material: el modelo visual y estructural es Apple Photos de iOS 26. El buscador sigue el estilo de Google Photos. El usuario es una sola persona, hispanohablante, que quiere una galeria propia, sin nube ajena, con su biblioteca local y, opcionalmente, copia al servidor propio.




LO QUE NECESITO DE TI

Una especificacion de diseno completa, numerada, implementable tal cual, sin codigo. Nada de "aproximadamente" ni "al estilo de": numeros concretos en dp, sp, hex, radios y espaciados. Si algo depende del contenido, define la regla.




PANTALLAS QUE HAY QUE ESPECIFICAR (una por una)

1. Biblioteca: rejilla de fotos y videos agrupada por dia, con encabezados de fecha; barra superior con titulo, boton Seleccionar y menu; barra inferior de navegacion con Biblioteca, Colecciones y Buscar; comportamiento al hacer zoom out (paso a Meses y a Anos) y al hacer scroll (barra que se esconde).

2. Colecciones: Recuerdos, Fijados, Albumes, Personas y mascotas, Lugares, Tipos de contenido, Utilidades; tarjetas con caratula, titulo y contador; reordenar y colapsar.

3. Meses y Anos: rejilla resumida por mes y por ano, con portada y recuento, y la transicion desde la Biblioteca.

4. Recuerdos: carrusel de recuerdos generados (por fecha, lugar o personas) con su tarjeta grande y su reproductor.

5. Visor: foto a pantalla completa, barra inferior de acciones (compartir, favorito, editar, informacion, borrar), informacion EXIF, zoom, video con controles.

6. Buscador: campo de busqueda, sugerencias, resultados por personas, lugares, objetos y texto dentro de la foto; estados vacio y sin resultados.




PARA CADA PANTALLA QUIERO

- Arbol de layout con jerarquia y medidas: margenes, separacion entre elementos, tamanos de celda, altura de barras, radios de esquina.

- Tipografia: familia (o equivalente Android), tamano en sp, peso, interlineado, color y uso de cada estilo.

- Colores: hex exactos para modo claro y oscuro, con nombre de token (fondo, superficie, texto primario, texto secundario, acento, separador, etc.).

- Iconografia: que iconos hacen falta, estilo (trazo, grosor) y tamano.

- Estados: vacio, cargando, error, seleccion multiple, sin permiso de fotos.

- Movimiento: transiciones entre Biblioteca, Meses y Anos; apertura y cierre del visor; aparicion de la barra.

- Reglas de adaptacion: que se hace en pantallas anchas y en apaisado.




BASE TECNICA Y LIMITES

- Android 11 o superior; movil de 1080x2400 (unos 411x914 dp).

- Compose Multiplatform sobre Material 3, pero la apariencia debe ser Apple: tipografia tipo SF Pro, esquinas generosas, translucidos, separadores finos, mucho aire.

- La app ya trae: albumes, personas, lugares, busqueda, editor, papelera, favoritos, y conexion a servidores propios (WebDAV y similares).

- Una sola barra inferior de navegacion. Nada de menus flotantes que tapen fotos.

- Textos en espanol de Espana neutro.




ENTREGA

Un solo documento, ordenado por pantallas, con una tabla de tokens al principio (colores y tipografia) y despues la especificacion de cada pantalla. Si algo del modelo de Apple no se puede hacer en Android, dilo y da la alternativa mas cercana, sin inventar.

Gemini dijo
Especificación de Diseño — Galería Personal Android (Base ReFra)

Versión: 1.0 · Referencia de dispositivo: 1080 × 2400 px (411 × 914 dp, densidad xxhdpi ≈ 2,625) · SO mínimo: Android 11 (API 30) · Stack: Kotlin Multiplatform + Compose Multiplatform (Material 3 estilizado sin tokens visuales M3) · Idioma: Español de España neutro.

0. Sistema de Tokens Globales
0.1 Colores
Token	Modo Claro (Hex)	Modo Oscuro (Hex)	Uso
bg.primary	#FFFFFF	#000000	Fondo raíz de pantallas
bg.grouped	#F2F2F7	#000000	Fondo de vistas agrupadas (Colecciones)
surface.card	#FFFFFF	#1C1C1E	Tarjetas de colección, hojas modales, paneles EXIF
surface.elevated	#F2F2F7	#2C2C2E	Chips, campos de búsqueda, botones secundarios
surface.glass	#FFFFFFB8 (72% alfa)	#1C1C1EB8 (72% alfa)	Barras superior e inferior con desenfoque
surface.glass.heavy	#FFFFFFE0 (88% alfa)	#121214E0 (88% alfa)	Fallback sin soporte de RenderEffect
text.primary	#000000	#FFFFFF	Títulos, encabezados de fecha, etiquetas activas
text.secondary	#3C3C4399 (60% alfa)	#EBEBF599 (60% alfa)	Subtítulos, contadores, metadatos EXIF
text.tertiary	#3C3C434D (30% alfa)	#EBEBF54D (30% alfa)	Placeholders, iconos inactivos
text.onMedia	#FFFFFF	#FFFFFF	Texto sobre fotos y degradados
accent.primary	#007AFF	#0A84FF	Enlaces, selección, tab activa, acciones principales
accent.favorite	#FF3B30	#FF453A	Icono de favorito activo
accent.destructive	#FF3B30	#FF453A	Borrar, vaciar papelera
accent.sync	#34C759	#30D158	Indicador de copia confirmada en servidor propio
separator.hairline	#3C3C4333 (20% alfa)	#54545899 (60% alfa)	Separadores de 0.5 dp
scrim.top	#00000066 (40% alfa)	#00000080 (50% alfa)	Degradado superior sobre foto
scrim.bottom	#0000008C (55% alfa)	#000000A6 (65% alfa)	Degradado inferior sobre foto
overlay.selection	#007AFF29 (16% alfa)	#0A84FF38 (22% alfa)	Velo sobre miniatura seleccionada
0.2 Tipografía

Familia: Inter (incluida como fuente variable en recursos) como equivalente métrico directo a SF Pro, con números tabulares (fontFeatureSettings = "tnum") en contadores, fechas numéricas y tiempos de vídeo.

Token	Tamaño (sp)	Peso	Interlineado (sp)	Tracking (sp)	Uso
type.largeTitle	34	700 (Bold)	41	-0.4	Título principal de pantalla
type.title1	28	700 (Bold)	34	-0.35	Portada de Recuerdo grande, encabezados de Año
type.title2	22	700 (Bold)	28	-0.26	Encabezados de sección en Colecciones y Meses
type.title3	20	600 (SemiBold)	25	-0.2	Títulos de tarjetas medianas
type.headline	17	600 (SemiBold)	22	-0.4	Encabezados de día, título de barra colapsada
type.body	17	400 (Regular)	22	-0.4	Cuerpo general, campo de búsqueda
type.callout	16	500 (Medium)	21	-0.3	Botones de acción en barra (Seleccionar, OK)
type.subhead	15	400 (Regular)	20	-0.2	Subtítulos de tarjetas, filas de lista
type.footnote	13	400 (Regular)	18	-0.08	Contadores de elementos, metadatos
type.caption1	12	500 (Medium)	16	0.0	Duración de vídeo, etiquetas de chips
type.caption2	11	600 (SemiBold)	13	+0.06	Etiquetas de la barra de navegación inferior
0.3 Limitaciones de Android y Alternativas Exactas
Característica de iOS 26	Limitación en Android 11+	Alternativa implementada
Liquid Glass (refracción en tiempo real tras barras)	RenderEffect.createBlurEffect solo existe desde API 31 (Android 12) y no refracta bordes.	API 31+: blur(24.dp) + capa surface.glass. API 30: fondo sólido translúcido surface.glass.heavy sin desenfoque.
Háptica Taptic Engine por ticks	Los motores ERM/LRA varían entre fabricantes.	Usar HapticFeedbackType.TextHandleMove al cruzar saltos de mes/año y LongPress al iniciar selección múltiple.
Gesto de volver deslizando desde el borde izquierdo	Colisiona con el gesto de sistema de navegación por gestos de Android.	Mantener BackHandler predictivo de Android 14+; en el Visor usar deslizamiento vertical hacia abajo (> 120 dp) para cerrar.
Tipografía SF Pro	Licencia exclusiva de Apple.	Inter variable con tracking ajustado (ver tabla 0.2).
1. Pantalla: Biblioteca
1.1 Árbol de Layout y Medidas

Contenedor raíz: Box (fillMaxSize, fondo bg.primary), contenido edge-to-edge bajo barras de sistema.

Capa 1 — Rejilla de medios (LazyVerticalGrid):

columns = 3 (por defecto). Opción de zoom por pellizco a 5 columnas (modo compacto) o paso a Meses.

horizontalArrangement = 2.dp, verticalArrangement = 2.dp.

Celda: relación de aspecto 1:1, tamaño calculado (anchoPantalla - 4.dp) / 3 = 135.6 dp en 411 dp. Radio de esquina 0.dp en rejilla de 3 y 5 columnas.

Contenido de celda: Image (ContentScale.Crop). Si es vídeo: etiqueta inferior derecha (padding 4.dp), fondo #00000080, radio 4.dp, texto type.caption1 (text.onMedia). Si es favorito: icono corazón relleno 14.dp en esquina inferior izquierda (padding 6.dp, text.onMedia). Si está sincronizado con servidor propio: punto 6.dp en accent.sync en esquina superior derecha (padding 6.dp, borde 1.dp #00000040).

contentPadding: superior 108.dp (altura barra superior + status bar 24.dp), inferior 96.dp (barra inferior + gesture bar 16.dp).

Encabezado de día (ítem span = maxLineSpan):

Altura: 44.dp. padding: horizontal 16.dp, superior 14.dp, inferior 6.dp.

Fila horizontal: fecha a la izquierda (type.headline, text.primary, ej. Hoy, Ayer, 14 de diciembre) + ubicación opcional separada por · (type.subhead, text.secondary).

Capa 2 — Barra superior (Row fija):

Altura de contenido: 56.dp (+ inset superior de barra de estado). paddingHorizontal = 16.dp.

Fondo: surface.glass con desenfoque 24.dp y borde inferior separator.hairline (0.5.dp) visible solo cuando scrollOffset > 8.dp.

Izquierda: título Biblioteca (type.largeTitle en scrollOffset == 0, colapsa a type.headline centrado/izquierda al hacer scroll).

Derecha: botón Seleccionar (cápsula height = 34.dp, paddingHorizontal = 14.dp, cornerRadius = 17.dp, fondo surface.elevated, texto type.callout text.primary) + separación 8.dp + botón menú Más (34 × 34 dp, circular, fondo surface.elevated, icono 20.dp).

Capa 3 — Barra inferior de navegación (única):

Altura de contenido: 60.dp (+ inset inferior de gestos). Fondo surface.glass con desenfoque 24.dp y línea superior separator.hairline (0.5.dp).

3 ítems repartidos equitativamente: Biblioteca, Colecciones, Buscar.

Cada ítem: icono 24.dp + espacio 3.dp + etiqueta type.caption2. Estado activo en accent.primary; inactivo en text.secondary.

Comportamiento al hacer scroll: al desplazar hacia abajo más de 48.dp, la barra inferior se traslada 100% de su altura hacia abajo (tween 220 ms, FastOutSlowInEasing). Al desplazar hacia arriba > 12.dp, reaparece.

1.2 Iconografía

Estilo lineal redondeado (stroke 1.8.dp), relleno sólido solo en estado activo:

Biblioteca: photo_stack (24.dp).

Colecciones: grid_view (24.dp).

Buscar: search (24.dp).

Menú Más: more_horiz (20.dp).

Favorito en celda: favorite relleno (14.dp).

Selección: círculo 22.dp con borde 1.5.dp #FFFFFF sin rellenar; al seleccionar, fondo accent.primary con marca check 14.dp en #FFFFFF.

1.3 Estados

Vacío: icono photo_stack (56.dp, text.tertiary), título Tu biblioteca está vacía (type.title3), subtítulo Las fotos y los vídeos que hagas o añadas a tu dispositivo aparecerán aquí. (type.subhead, text.secondary).

Cargando: rejilla de 18 celdas 3 × 6 con shimmer horizontal (1400 ms) entre surface.elevated y bg.primary.

Error de lectura: banner no bloqueante bajo la barra superior (height = 48.dp, fondo #FF3B301A, texto type.footnote accent.destructive) con botón Reintentar.

Selección múltiple: la barra superior cambia a Cancelar (izquierda), N elementos seleccionados (type.headline, centro) y botón Todo (derecha). La barra inferior de navegación se sustituye por una barra de acciones de la misma altura (60.dp) con: Compartir, Favorito, Añadir a álbum y Borrar. Las celdas seleccionadas aplican overlay.selection y muestran el círculo de verificación en esquina inferior derecha (padding 6.dp).

Sin permiso de fotos: pantalla centrada con icono lock (48.dp, accent.primary), título Permiso necesario (type.title2), descripción Autoriza el acceso a tus fotos y vídeos para mostrarlos en tu galería local. y botón cápsula Abrir ajustes (height = 50.dp, radio 25.dp, fondo accent.primary, texto #FFFFFF type.callout).

1.4 Movimiento

Zoom out (pellizco hacia dentro): escala continua vinculada al gesto. Al cruzar el umbral scale < 0.72, realiza un morph con spring(dampingRatio = 0.85, stiffness = 380) hacia Meses (y de Meses a Años si vuelve a pellizcar).

Apertura de Visor: shared element transition desde el rectángulo de la celda a pantalla completa (280 ms, spring(0.88, 420)).

1.5 Adaptación (Pantallas anchas y apaisado)

Ancho 600–839 dp (o apaisado): rejilla de 5 columnas; paddingHorizontal = 16.dp; barra inferior centrada con ancho máximo 480.dp y esquinas 28.dp (pill).

Ancho ≥ 840 dp: rejilla de 6–8 columnas (mínimo 128.dp por celda); barra inferior sustituida por NavigationRail lateral izquierdo de 80.dp.

2. Pantalla: Colecciones
2.1 Árbol de Layout y Medidas

Fondo: bg.grouped.

Contenedor: LazyColumn con contentPadding: superior 108.dp, inferior 96.dp, verticalArrangement = 28.dp.

Barra superior: idéntica a Biblioteca (56.dp, surface.glass), título Colecciones (type.largeTitle), botón derecho circular 34.dp con icono tune para Personalizar y reordenar.

Orden y estructura de secciones (cada una colapsable):

Recuerdos: carrusel horizontal (contentPaddingHorizontal = 16.dp, spacedBy = 12.dp) de tarjetas 220 × 280 dp, radio 20.dp. Degradado scrim.bottom inferior (altura 45%). Título (type.title3, text.onMedia) + fecha (type.footnote, #FFFFFFCC) en esquina inferior izquierda (padding = 14.dp).

Fijados: carrusel horizontal (spacedBy = 12.dp) de tarjetas 132 × 132 dp, radio 16.dp. Portada crop, título debajo (type.footnote text.primary, 1 línea) + contador (type.caption1 text.secondary).

Álbumes: rejilla horizontal de 2 filas (2 tarjetas apiladas verticalmente con spacedBy = 12.dp), cada tarjeta 160 × 160 dp, radio 16.dp, etiqueta título (type.subhead) + contador (type.footnote).

Personas y mascotas: carrusel horizontal (spacedBy = 16.dp). Celda 84 × 84 dp circular (cornerRadius = 42.dp) con recorte centrado en rostro + nombre opcional debajo (type.caption1, máx. 1 línea).

Lugares: tarjeta panorámica de mapa (marginHorizontal = 16.dp, altura 184.dp, radio 20.dp), con chinchetas fotográficas de 44 × 44 dp (radio 10.dp, borde 2.dp #FFFFFF). Esquina inferior izquierda: píldora translúcida con nombre del lugar principal y contador total.

Tipos de contenido: lista agrupada (marginHorizontal = 16.dp, fondo surface.card, radio 16.dp). Filas de 52.dp de altura separadas por separator.hairline (0.5.dp, paddingStart = 52.dp). Ítems: Vídeos, Selfies, Capturas de pantalla, Retratos, Favoritos. Icono 22.dp accent.primary + título (type.body) + contador alineado a la derecha (type.body, text.secondary) + chevron 16.dp (text.tertiary).

Utilidades: misma lista agrupada que Tipos de contenido. Ítems: Ocultos, Eliminados recientemente, Duplicados, Servidor propio (WebDAV).

Reordenar y colapsar:

En encabezado de cada sección (paddingHorizontal = 16.dp): título (type.title2) + chevron rotativo (0° abierto, -90° colapsado, 200 ms).

Al pulsar Personalizar y reordenar: se abre hoja modal inferior (radio superior 24.dp, fondo surface.card) con lista de secciones, tirador de arrastre (drag_indicator 20.dp) y conmutador de visibilidad (switch estilo iOS: 51 × 31 dp, pista activa accent.sync).

2.2 Iconografía

Trazo 1.8.dp, 22.dp en listas, 20.dp en botones de cabecera: tune, chevron_right, expand_more, drag_indicator, videocam, photo_camera_front, screenshot, portrait, favorite, visibility_off, delete, content_copy, cloud_sync.

2.3 Estados

Vacío por sección: las secciones sin elementos se ocultan automáticamente salvo Utilidades y Álbumes, que muestran tarjeta de estado vacío de 100.dp de altura con botón Crear álbum.

Cargando: placeholders con surface.elevated respetando las formas exactas (rectángulos de 20.dp, círculos de 84.dp).

Error de servidor propio: badge circular 8.dp en accent.destructive junto a Servidor propio (WebDAV) en Utilidades.

Sin permiso / Selección múltiple: no aplica selección múltiple en la raíz de Colecciones; sin permiso reutiliza la misma vista de Biblioteca.

2.4 Movimiento

Colapsar/expandir sección: AnimatedVisibility con expandVertically + fadeIn (240 ms, FastOutSlowInEasing).

Reordenar secciones: elevación de fila 4.dp, escala 1.02, animación de intercambio spring(0.9, 400).

2.5 Adaptación

En ancho ≥ 600 dp: Tipos de contenido y Utilidades se colocan lado a lado en 2 columnas (spacedBy = 16.dp). Los carruseles amplían su ancho de tarjeta un +15%.

3. Pantalla: Meses y Años
3.1 Árbol de Layout y Medidas

Contenedor: LazyColumn sobre bg.primary, contentPadding: superior 108.dp, inferior 96.dp.

Conmutador superior flotante (no tapa fotos: ubicado en barra superior): Segmented Control en barra superior o justo bajo el título, height = 36.dp, cornerRadius = 18.dp, fondo surface.elevated, padding = 3.dp. Segmentos: Años · Meses · Días (Biblioteca). Segmento activo: fondo surface.card, radio 15.dp, elevación 1.dp, texto type.footnote 600 text.primary.

Vista Meses:

paddingHorizontal = 16.dp, verticalArrangement = 24.dp.

Encabezado de año (type.title1, text.primary, paddingBottom = 8.dp).

Tarjeta de mes: ancho completo (379.dp), altura 260.dp, radio 20.dp, fondo de imagen destacada (ContentScale.Crop).

Degradado superior scrim.top (altura 35%). Esquina superior izquierda (padding = 16.dp): nombre del mes (type.title2, text.onMedia) + subtítulo con rango de fechas o lugar principal (type.subhead, #FFFFFFCC). Esquina superior derecha: cápsula con recuento de fotos (paddingHorizontal = 10.dp, height = 24.dp, fondo #00000059, type.caption1, text.onMedia).

Vista Años:

paddingHorizontal = 16.dp, verticalArrangement = 20.dp.

Tarjeta de año: ancho completo (379.dp), altura 320.dp, radio 24.dp, portada (ContentScale.Crop).

Degradado inferior scrim.bottom (altura 40%). Esquina inferior izquierda (padding = 20.dp): año en type.largeTitle (text.onMedia) + recuento total (type.footnote, #FFFFFFCC).

3.2 Iconografía

Sin iconos sobre tarjetas salvo indicador de vídeo si la portada es un vídeo (play_circle_filled, 28.dp, #FFFFFFCC, esquina inferior derecha padding = 16.dp).

3.3 Estados

Vacío / Sin permiso / Cargando: idénticos a Biblioteca (en carga, esqueletos con radio 20.dp / 24.dp).

Error: toast minimalista en la parte superior (marginTop = 108.dp, fondo surface.card, borde separator.hairline).

3.4 Movimiento

Transición Biblioteca ↔ Meses ↔ Años: AnimatedContent con scale + fade (280 ms, spring(0.86, 360)). Al pulsar una tarjeta de Mes se hace zoom in hacia el primer día de ese mes en Biblioteca. Al pulsar una tarjeta de Año se hace zoom in hacia el primer mes de ese año en Meses.

3.5 Adaptación

En ancho ≥ 600 dp (y apaisado): Meses y Años pasan a rejilla de 2 columnas (spacedBy = 16.dp, altura de tarjeta 220.dp en Meses y 260.dp en Años).

4. Pantalla: Recuerdos
4.1 Árbol de Layout y Medidas

Contenedor raíz (carrusel / lista): LazyColumn sobre bg.primary, contentPadding: superior 108.dp, inferior 96.dp, spacedBy = 20.dp, paddingHorizontal = 16.dp.

Tarjeta grande de Recuerdo:

Ancho completo (379.dp), altura 480.dp, radio 24.dp.

Portada con Ken Burns sutil al entrar en pantalla (scale 1.0 → 1.06 en 6000 ms, lineal).

Degradado scrim.bottom (altura 45%).

Inferior izquierda (padding = 20.dp): título (type.title1, text.onMedia) + subtítulo de lugar/fecha/personas (type.subhead, #FFFFFFCC).

Superior derecha (padding = 16.dp): botón menú 32 × 32 dp circular #00000059 (more_horiz).

Reproductor de Recuerdo (pantalla completa, fondo #000000):

Barra superior (56.dp, degradado scrim.top): botón cerrar (close, 24.dp) a la izquierda; título y fecha centrados (type.headline / type.caption1, text.onMedia); botón silencio (volume_up / volume_off, 24.dp) a la derecha.

Área central: presentación de fotos y clips con transiciones cruzadas (500 ms) y Ken Burns automático (3.5 s por foto). Tocar en pantalla muestra/oculta controles (180 ms).

Barra inferior (76.dp, degradado scrim.bottom):

Línea de progreso de 3.dp de altura (track = #FFFFFF40, activo = #FFFFFF, radio 1.5.dp) con tirador oculto salvo al arrastrar.

Fila de controles: Reproducir/Pausa (28.dp), Compartir (24.dp), Favorito (24.dp), Ritmo/Música (24.dp).

4.2 Iconografía

Estilo relleno/limpio sobre medios: play_arrow, pause, close, volume_up, volume_off, ios_share, favorite, music_note, more_horiz.

4.3 Estados

Vacío: Aún no hay recuerdos (type.title3) + Cuando tengas suficientes fotos agrupadas por fechas, lugares o personas, aparecerán aquí.

Cargando: tarjeta única esqueleto de 480.dp con radio 24.dp.

Error de audio/vídeo: texto discreto en type.caption1 (#FFFFFFCC) sobre la barra inferior sin detener la presentación de fotos.

4.4 Movimiento

Apertura del reproductor: expansión desde la tarjeta de Recuerdo (320 ms, spring(0.88, 380)).

Cierre del reproductor: deslizamiento vertical hacia abajo (> 110 dp) o toque en close.

4.5 Adaptación

En pantallas ≥ 600 dp y apaisado: la tarjeta grande reduce su altura máxima a 420.dp en rejilla de 2 columnas. El reproductor mantiene la foto centrada con bandas negras y controles de maxWidth = 640.dp.

5. Pantalla: Visor
5.1 Árbol de Layout y Medidas

Fondo: #000000 (modo inmersivo por defecto) o #FFFFFF en modo claro cuando los controles están visibles y el usuario activa la vista clara; el vídeo siempre usa #000000.

Lienzo central (HorizontalPager):

Separación entre fotos al deslizar: 16.dp.

Zoom por pellizco: rango 1.0× a 5.0×. Doble toque alterna 1.0× ↔ 2.5× centrado en el punto tocado (250 ms, FastOutSlowInEasing).

Un toque simple oculta/muestra barras superior e inferior (180 ms, fade).

Barra superior (56.dp + inset superior, scrim.top):

Izquierda: botón atrás (arrow_back_ios_new, 22.dp, text.onMedia).

Centro: fecha (type.headline, text.onMedia) y hora (type.caption1, #FFFFFFCC).

Derecha: botón more_horiz (24.dp) para acciones secundarias (presentación, ocultar, copia a servidor propio).

Barra inferior de acciones (64.dp + inset inferior, surface.glass oscuro #1C1C1EB8 con desenfoque 24.dp):

5 iconos repartidos equitativamente (24.dp, text.onMedia):

Compartir (share).

Favorito (favorite_border / favorite en accent.favorite).

Editar (tune o edit).

Información (info).

Borrar (delete, cambia a accent.destructive al pulsar confirmación).

Panel de Información EXIF (hoja modal o deslizamiento hacia arriba desde la foto):

Radio superior 24.dp, fondo surface.card, paddingHorizontal = 16.dp, paddingTop = 12.dp.

Tirador superior centrado: 36 × 5 dp, radio 2.5.dp, text.tertiary.

Bloque 1: nombre de archivo (type.headline), fecha completa y hora (type.subhead, text.secondary).

Bloque 2 (tarjeta surface.elevated, radio 14.dp, padding = 12.dp): cámara/móvil + lente + formato + resolución + tamaño en MB. Fila inferior con 4 chips tabulares: ISO, mm, f/, s.

Bloque 3 (si hay GPS): minimapa de 140.dp de altura, radio 16.dp, dirección resuelta debajo.

Bloque 4: estado de copia en servidor propio (accent.sync si está sincronizado o botón Subir ahora).

Controles de vídeo (overlay sobre barra inferior):

Botón central grande Play/Pause (56 × 56 dp, circular #00000073, icono 32.dp).

Barra inferior integrada: botón silencio (22.dp), tiempo actual (type.caption1 tabular), barra de progreso deslizable (4.dp de alto, tirador 14.dp circular blanco), tiempo total (type.caption1 tabular).

5.2 Estados

Cargando en alta resolución: muestra primero la miniatura en caché y aplica crossfade (180 ms) al completar la decodificación.

Error de archivo / vídeo no reproducible: icono broken_image (48.dp, text.secondary), mensaje No se puede abrir este archivo y botón Detalles.

Sin permiso / Selección múltiple: no aplica en el visor individual.

5.3 Movimiento

Cierre por gesto vertical hacia abajo: la imagen escala de 1.0 a 0.75 siguiendo el dedo y el fondo #000000 desvanece su alfa proporcionalmente. Al soltar con desplazamiento > 120 dp, regresa a su celda exacta en la Biblioteca.

5.4 Adaptación

En apaisado y pantallas ≥ 600 dp: el panel de Información EXIF se abre como panel lateral derecho de 340.dp de ancho (sin tapar la foto), en lugar de hoja inferior.

6. Pantalla: Buscador (Estilo Google Photos)
6.1 Árbol de Layout y Medidas

Fondo: bg.primary.

Cabecera fija (paddingHorizontal = 16.dp, paddingTop = 12.dp + status bar):

Campo de búsqueda: cápsula de 50.dp de altura, radio 25.dp, fondo surface.elevated. Icono search (22.dp, text.secondary) a la izquierda (paddingStart = 16.dp), texto type.body con placeholder Buscar fotos, lugares, personas o texto…, botón limpiar close (20.dp) a la derecha cuando hay texto.

Estado de sugerencias (sin consulta escrita):

LazyColumn con contentPadding: superior 16.dp, inferior 96.dp, verticalArrangement = 24.dp.

Personas y mascotas: carrusel horizontal de círculos 76 × 76 dp (spacedBy = 14.dp, nombre type.caption1 debajo).

Lugares: carrusel horizontal de tarjetas 132 × 92 dp, radio 14.dp, nombre en esquina inferior izquierda sobre scrim.bottom.

Objetos y escenas: FlowRow de chips (height = 36.dp, radio 18.dp, fondo surface.elevated, paddingHorizontal = 14.dp, spacedBy = 8.dp, texto type.subhead). Ej.: Comida, Playa, Documentos, Mascotas, Capturas.

Búsquedas recientes: lista de filas de 48.dp con icono history (20.dp, text.secondary), texto (type.body) y botón north_west para rellenar.

Estado de resultados (con consulta activa):

Fila superior de filtros rápidos (FlowRow horizontal desplazable): Todo, Fotos, Vídeos, Favoritos, Texto en foto.

Resultados agrupados por categoría: carrusel de Personas, Lugares y Álbumes coincidentes si existen; debajo, rejilla de 3 columnas (2.dp separación, igual que Biblioteca) con los resultados de fotos y vídeos.

Si hay coincidencia por OCR / texto dentro de la foto, se añade una etiqueta type.caption1 con fondo #00000080 y texto Texto detectado en la esquina superior izquierda de la miniatura.

6.2 Iconografía

Trazo 1.8.dp: search, close, history, north_west, location_on, person, category, text_fields.

6.3 Estados

Vacío (sin índice local todavía): icono search (52.dp, text.tertiary), Indexando tu biblioteca en el dispositivo… (type.headline), barra de progreso lineal (4.dp, accent.primary) y nota Todo el reconocimiento ocurre de forma local y privada. (type.footnote, text.secondary).

Sin resultados: icono search_off (48.dp, text.tertiary), Sin resultados para “{consulta}” (type.title3), sugerencia Prueba con un lugar, una fecha, una persona o una palabra que aparezca en la foto.

Cargando: shimmer en chips y rejilla de 3 columnas (9 celdas).

Error de búsqueda: mensaje compacto type.subhead con botón Reintentar.

6.4 Movimiento

Transición sugerencias ↔ resultados: fadeIn / fadeOut (180 ms).

El teclado se oculta automáticamente al iniciar scroll vertical sobre la rejilla de resultados.

6.5 Adaptación

En pantallas ≥ 600 dp: el campo de búsqueda se centra con maxWidth = 600.dp. La rejilla de resultados pasa a 5 columnas (6–8 en ≥ 840 dp).




Automático

