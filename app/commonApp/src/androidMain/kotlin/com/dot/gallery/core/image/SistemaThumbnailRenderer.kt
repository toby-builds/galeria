/*
 * Miniaturas por el sistema, no por la app.
 *
 * La galeria del telefono no se traba porque no decodifica nada: le pide al sistema la
 * miniatura ya hecha. Aqui se hace lo mismo para las celdas de la rejilla: se pide
 * MediaStore.loadThumbnail al tamano de la celda, se decodifica en un hilo aparte y se
 * guarda en una cache pequena en memoria. El decodificador propio de la app solo entra
 * cuando el sistema no tiene miniatura (RAW, JPEG2000, algun HEIF) o cuando se pide
 * tamano completo (el visor), para no perder calidad ni formatos.
 */
package com.dot.gallery.core.image

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import com.dot.gallery.core.presentation.components.MediaImageRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

class SistemaThumbnailRenderer(
    private val context: Context,
    /** Por encima de este lado (px) se considera tamano completo y lo dibuja el decodificador propio. */
    private val ladoMaximoMiniatura: Int = 640,
) : MediaImageRenderer {

    /**
     * Cache en memoria de miniaturas ya decodificadas, medida en BYTES, no en cantidad: una
     * miniatura de celda ocupa unos 500 KB, asi que una cache de 160 entradas guardaba hasta
     * 80 MB y empujaba el heap al tope. Con 1/8 del heap maximo (entre 24 y 64 MB) alcanza para
     * varias pantallas y la memoria deja de crecer al desplazarse.
     */
    /** Ocho decodificaciones a la vez como maximo: con cuatro las celdas hacian cola. */
    private val puerta = kotlinx.coroutines.sync.Semaphore(8)
    private val pintadas = java.util.concurrent.atomic.AtomicInteger(0)

    private val cache = object : LruCache<String, Bitmap>(limiteCacheBytes()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun limiteCacheBytes(): Int {
        val max = Runtime.getRuntime().maxMemory()
        return (max / 6).coerceIn(32L * 1024 * 1024, 96L * 1024 * 1024).toInt()
    }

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
        var imagen by remember(clave) { mutableStateOf(cache.get(clave)?.asImageBitmap()) }
        var sinMiniatura by remember(clave) { mutableStateOf(false) }

        BoxWithConstraints(modifier = modifier) {
            val ladoDp = min(maxWidth.value, maxHeight.value)
            val ladoPx = with(LocalDensity.current) { (ladoDp * density).roundToInt() }
            if (ladoPx > ladoMaximoMiniatura) {
                // Tamano completo (visor): que lo haga el decodificador propio.
                RespaldoPropio.RenderImage(modifier, model, contentScale, contentDescription, signature)
                return@BoxWithConstraints
            }
            if (sinMiniatura) {
                RespaldoPropio.RenderImage(modifier, model, contentScale, contentDescription, signature)
                return@BoxWithConstraints
            }
            val pedido = ladoPx.coerceIn(96, ladoMaximoMiniatura)
            LaunchedEffect(clave, pedido) {
                if (imagen != null) return@LaunchedEffect
                // Reintentos con espera creciente. MediaProvider genera la miniatura la primera
                // vez que se la piden y a veces tarda o falla; antes, un solo fallo dejaba la
                // celda en gris para siempre. Cuatro intentos cubren unos tres segundos.
                for (espera in longArrayOf(0L, 250L, 800L, 2000L)) {
                    if (espera > 0L) kotlinx.coroutines.delay(espera)
                    // Decodificar SIEMPRE fuera del hilo que dibuja, y como mucho cuatro a la vez:
                    // pedir cientos de miniaturas de golpe satura al proveedor del sistema.
                    val bitmap = withContext(Dispatchers.IO) {
                        puerta.withPermit {
                            runCatching {
                                context.contentResolver.loadThumbnail(Uri.parse(clave), Size(pedido, pedido), null)
                            }.getOrNull()
                        }
                    }
                    if (bitmap != null) {
                        cache.put(clave, bitmap)
                        imagen = bitmap.asImageBitmap()
                        val n = pintadas.incrementAndGet()
                        if (n == 1) com.dot.gallery.diagnostico.Arranque.marca("primera miniatura dibujada")
                        if (n == 20) com.dot.gallery.diagnostico.Arranque.marca("veinte miniaturas dibujadas")
                        return@LaunchedEffect
                    }
                }
                sinMiniatura = true
            }
            val actual = imagen
            if (actual != null) {
                Image(
                    bitmap = actual,
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
            }
        }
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
