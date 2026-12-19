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
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

class SistemaThumbnailRenderer(
    private val context: Context,
    /** Por encima de este lado (px) se considera tamano completo y lo dibuja el decodificador propio. */
    private val ladoMaximoMiniatura: Int = 640,
) : MediaImageRenderer {

    /** Cache en memoria de miniaturas ya decodificadas; se vacia sola por tamano. */
    private val cache = object : LruCache<String, Bitmap>(160) {
        override fun sizeOf(key: String, value: Bitmap): Int = 1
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
                // Decodificar SIEMPRE fuera del hilo que dibuja.
                val bitmap = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.loadThumbnail(Uri.parse(clave), Size(pedido, pedido), null)
                    }.getOrNull()
                }
                if (bitmap != null) {
                    cache.put(clave, bitmap)
                    imagen = bitmap.asImageBitmap()
                } else {
                    sinMiniatura = true
                }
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
