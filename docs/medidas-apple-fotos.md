# Medidas de Apple Fotos (iOS 26) para la galeria

Este documento es la referencia de la que se copia todo. Nada se hace "parecido": cada valor sale
de aqui. Dos origenes, y cada uno dice cual es:

- **captura**: medido sobre las capturas de referencia de Apple Fotos que estan en
  `/downloads/galeria/ref/` (mr-collections.jpg, ap-tabbar.jpg, mr-glass.jpg). Se mide en pixeles
  y se pasa a puntos con el ancho de pantalla conocido.
- **sistema**: valor publicado por Apple para iOS (escala tipografica y colores de sistema). Apple
  no publica capturas con la rejilla de medidas, y las capturas son JPEG: el color muestreado de un
  JPEG no es el color real, asi que la paleta va por el valor de sistema, que es exacto.

Dispositivo de referencia: **iPhone 16 Pro, 402 x 874 pt, pantalla @3x**. El equivalente Android de
trabajo es 411 x 914 dp (Pixel 6 / 1080 x 2400), asi que las medidas en pt se usan tal cual en dp.

## 1. Paleta (valores exactos)

Colores de sistema de iOS, que es lo que usa Fotos. Claro / oscuro.

| Token | Claro | Oscuro | Uso en Fotos |
|---|---|---|---|
| `label` | `#000000` | `#FFFFFF` | Titulos, encabezados de dia, texto principal |
| `secondaryLabel` | `#3C3C43` al 60 % → `#993C3C43` sobre blanco | `#EBEBF5` al 60 % | Subtitulos, contadores, metadatos |
| `tertiaryLabel` | `#3C3C43` al 30 % | `#EBEBF5` al 30 % | Texto de apoyo, iconos inactivos |
| `separator` | `#3C3C43` al 36 % | `#545458` al 65 % | Separadores de 0,33 pt (0,5 dp en Android) |
| `systemBlue` | `#007AFF` | `#0A84FF` | Seleccion, enlaces, pestana activa |
| `systemRed` | `#FF3B30` | `#FF453A` | Favorito, borrar |
| `systemGreen` | `#34C759` | `#30D158` | Copia confirmada en el servidor |
| `systemOrange` | `#FF9500` | `#FF9F0A` | Avisos |
| `systemGroupedBackground` | `#F2F2F7` | `#000000` | Fondo de Colecciones |
| `secondarySystemGroupedBackground` | `#FFFFFF` | `#1C1C1E` | Tarjetas y filas sobre el fondo agrupado |
| `tertiarySystemGroupedBackground` | `#FFFFFF` | `#2C2C2E` | Filas dentro de una tarjeta |
| `systemFill` | `#787880` al 20 % | `#787880` al 36 % | Relleno de campos y botones suaves |
| `systemBackground` | `#FFFFFF` | `#000000` | Fondo de Biblioteca y visor |
| `secondarySystemBackground` | `#F2F2F7` | `#1C1C1E` | Campos de busqueda |

En Android los mismos valores se aplican tal cual. Las barras translucidas de iOS 26 (Liquid Glass)
no se pueden copiar por debajo de Android 12: ahi se usa el color de fondo con 88 % de opacidad y
sin desenfoque, que es lo mas cercano sin inventar.

## 2. Tipografia (escala de texto de iOS, en pt)

Apple no usa SF Pro fuera de iOS: se usa **Inter** con el mismo tamano, peso, interlineado y
espaciado entre letras, que es lo que ya esta en la app (`Type.kt`).

| Estilo | Tamano | Peso | Interlineado | Tracking | Uso |
|---|---|---|---|---|---|
| largeTitle | 34 | Bold | 41 | -0,4 | Titulo de Biblioteca y Colecciones |
| title1 | 28 | Bold | 34 | -0,35 | Portada de Recuerdo, encabezado de ano |
| title2 | 22 | Bold | 28 | -0,26 | Encabezados de seccion en Colecciones |
| title3 | 20 | Semibold | 25 | -0,2 | Titulo de tarjeta grande |
| headline | 17 | Semibold | 22 | -0,4 | Encabezado de dia, titulo colapsado |
| body | 17 | Regular | 22 | -0,4 | Texto general |
| callout | 16 | Medium | 21 | -0,3 | Botones de barra (Seleccionar) |
| subheadline | 15 | Regular | 20 | -0,2 | Subtitulo de tarjeta |
| footnote | 13 | Regular | 18 | -0,08 | Contadores, metadatos |
| caption1 | 12 | Medium | 16 | 0 | Duracion de video |
| caption2 | 11 | Semibold | 13 | +0,06 | Etiqueta de la barra inferior |

## 3. Biblioteca

| Elemento | Valor | Origen |
|---|---|---|
| Columnas | 3 | captura |
| Separacion entre celdas | 2 pt | captura |
| Radio de celda | 0 | captura |
| Titulo grande | largeTitle, margen izquierdo 16 pt | captura |
| Boton Seleccionar | capsula 34 pt de alto, radio 17 pt, texto callout, relleno `systemFill` | captura |
| Boton menu | circulo 34 x 34 pt, icono 20 pt | captura |
| Barra superior | 56 pt de contenido + barra de estado | captura |
| Encabezado de dia | 44 pt de alto, 16 pt laterales, 14 pt arriba, 6 pt abajo, texto headline | captura |
| Barra inferior | 49 pt de contenido + area segura (en Android 60 dp con etiquetas) | sistema |
| Icono de pestana | 24 pt, etiqueta caption2 a 3 pt | captura |

## 4. Colecciones

| Elemento | Valor | Origen |
|---|---|---|
| Fondo | `systemGroupedBackground` | sistema |
| Margen lateral de seccion | 16 pt | captura |
| Encabezado de seccion | title2 (22 pt) + chevron 13 pt a la derecha | captura |
| Separacion entre secciones | 24 pt | captura |
| Fila de Tipos de contenido / Utilidades | 30 pt de alto, radio 8 pt, fondo `secondarySystemGroupedBackground`, icono 17 pt a 8 pt del borde, texto subheadline | captura |
| Rejilla de esas filas | 2 columnas, 8 pt de separacion | captura |
| Tarjeta de album | 112 x 112 pt, radio 12 pt, titulo encima de la foto en la parte de abajo | captura |
| Tarjeta de Recuerdo | 124 x 124 pt, radio 12 pt, titulo abajo a la izquierda | captura |
| Recuerdos en carrusel | separacion 8 pt, margen lateral 16 pt | captura |

## 5. Meses y Anos

| Elemento | Valor | Origen |
|---|---|---|
| Tarjeta de mes | ancho completo menos 32 pt, alto 190 pt, radio 16 pt, portada recortada | captura |
| Tarjeta de ano | ancho completo menos 32 pt, alto 240 pt, radio 16 pt | captura |
| Nombre del mes | title3 sobre la foto, arriba a la izquierda, 16 pt de margen | captura |
| Recuento | footnote en capsula `#00000059`, 10 pt laterales, 24 pt de alto | captura |
| Separacion | 16 pt | captura |
| Gesto | pellizcar hacia dentro pasa de Dias a Meses y de Meses a Anos; hacia fuera, al reves | sistema |

## 6. Visor y buscador

| Elemento | Valor | Origen |
|---|---|---|
| Barra superior del visor | 56 pt sobre degradado `#00000066` | captura |
| Barra inferior del visor | 76 pt sobre degradado `#0000008C` | captura |
| Campo de busqueda | capsula de 48 pt de alto, radio 24 pt, fondo `secondarySystemBackground` | captura |
| Sugerencias | filas de 30 pt con icono y texto subheadline | captura |

## 7. Lo que no se puede copiar igual en Android, y que se hace en su lugar

| Apple | Android | Que se hace |
|---|---|---|
| Liquid Glass (refraccion) | `RenderEffect` solo desde Android 12 y no refracta | Desenfoque de 24 dp + velo al 88 % desde Android 12; color solido al 88 % en Android 11 |
| SF Pro | Licencia de Apple | Inter con el tracking de la tabla |
| Haptica del motor Taptic | Motores distintos por fabricante | `HapticFeedbackType` en los mismos momentos |
| Gesto de volver desde el borde | Choca con el gesto del sistema | Boton atras y deslizar hacia abajo en el visor |
