/*
 * Miniaturas de la rejilla: se leen del almacen propio de la app.
 *
 * Cambio del 20 dic (orden de Toby, por el padre): las miniaturas se generan una vez y quedan
 * guardadas en el almacen local (ThumbnailStore), como hace Ente. La rejilla lee de ahi; el
 * sistema solo se usa para generar la que falta. Dos tamaños: rejilla y vista previa del visor.
 *
 * Lo que NO se hace en el hilo que dibuja: leer del disco y generar. Eso va en Dispatchers.IO,
 * cuatro a la vez como maximo.
 */
package com.dot.gallery.core.image

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import com.dot.gallery.core.presentation.components.MediaImageRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SistemaThumbnailRenderer(
    private val context: Context,
) : MediaImageRenderer {

    /**
     * Cache en memoria de miniaturas ya decodificadas, medida en BYTES, no en cantidad: una
     * miniatura de celda ocupa unos 300 KB, asi que una cache por entradas guardaba decenas de
     * megas de mas y empujaba el heap al tope.
     */
    private val cache = object : LruCache<String, Bitmap>(limiteCacheBytes()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun limiteCacheBytes(): Int {
        val max = Runtime.getRuntime().maxMemory()
        return (max / 8).coerceIn(24L * 1024 * 1024, 96L * 1024 * 1024).toInt()
    }

    private fun obtenerClaveCache(clave: String, lado: Int): String = "$clave#$lado"

    @Composable
    override fun RenderImage(
        modifier: Modifier,
        model: Any?,
        contentScale: ContentScale,
        contentDescription: String?,
        signature: Any?,
    ) {
        val clave = model?.toString()
        if (clave == null || !clave.startsWith("content://") || Build.VERSION.SDK_INT < 29) {
            RespaldoPropio.RenderImage(modifier, model, contentScale, contentDescription, signature)
            return
        }
        var ladoPx by remember(clave) { mutableStateOf(0) }
        val lado = if (ladoPx > LADO_VISOR) ThumbnailStore.TAMANO_VISOR else ThumbnailStore.TAMANO_REJILLA
        val cacheKey = remember(clave, lado) { obtenerClaveCache(clave, lado) }

        var imagen by remember(cacheKey) { mutableStateOf(cache.get(cacheKey)?.asImageBitmap()) }
        var sinMiniatura by remember(cacheKey) { mutableStateOf(false) }

        // Un solo nodo de layout: el tamaño de la celda se aprende al medirla, sin subcomposicion
        // por celda (el BoxWithConstraints de antes costaba una composicion entera por miniatura).
        Box(
            modifier = modifier.onSizeChanged { ladoPx = maxOf(it.width, it.height) },
        ) {
            val actual = imagen
            when {
                sinMiniatura -> RespaldoPropio.RenderImage(
                    Modifier.fillMaxSize(), model, contentScale, contentDescription, signature,
                )

                actual != null -> Image(
                    bitmap = actual,
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize(),
                )

                else -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
            }
            if (!sinMiniatura && actual == null && ladoPx > 0) {
                LaunchedEffect(cacheKey) {
                    val bitmap = withContext(Dispatchers.IO) {
                        // Un solo reintento corto: antes eran cuatro esperas encadenadas por celda y
                        // con cientos de celdas eso saturaba al proveedor y dejaba la rejilla a medias.
                        var b = ThumbnailStore.leer(context, clave, lado)
                        if (b == null) b = ThumbnailStore.generar(context, clave, lado)
                        if (b == null) {
                            kotlinx.coroutines.delay(400)
                            b = ThumbnailStore.generar(context, clave, lado)
                        }
                        b
                    }
                    if (bitmap != null) {
                        cache.put(cacheKey, bitmap)
                        imagen = bitmap.asImageBitmap()
                    } else {
                        sinMiniatura = true
                    }
                }
            }
        }
    }

    companion object {
        /** Por encima de este lado (px) se considera vista previa grande. */
        private const val LADO_VISOR = 640
    }
}

/** El decodificador propio de la app (Glide + los decodificadores de formatos raros). */
private object RespaldoPropio : MediaImageRenderer {
    @Composable
    override fun RenderImage(
        modifier: Modifier,
        model: Any?,
        contentScale: ContentScale,
        contentDescription: String?,
        signature: Any?,
    ) {
        com.dot.gallery.core.util.GlideMediaImageRenderer
            .RenderImage(modifier, model, contentScale, contentDescription, signature)
    }
}