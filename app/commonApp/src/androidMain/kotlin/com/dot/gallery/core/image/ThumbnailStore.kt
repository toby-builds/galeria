/*
 * Miniaturas propias de la app, guardadas en el almacen local.
 *
 * La idea es la de Ente: la miniatura se genera UNA vez y queda en un archivo dentro del
 * almacenamiento privado de la app. La rejilla lee de ahi, no le pregunta al sistema celda por
 * celda. Se guardan dos tamaños: uno para la rejilla y otro mas grande para abrir la foto.
 *
 * Nada de esto corre en el hilo que dibuja: leer y generar van en Dispatchers.IO y como mucho
 * cuatro a la vez, para no saturar al proveedor del sistema.
 */
package com.dot.gallery.core.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

object ThumbnailStore {

    /** Lado de la miniatura de la rejilla, en pixeles. */
    const val TAMANO_REJILLA = 320

    /** Lado de la vista previa que se abre al tocar una foto, en pixeles. */
    const val TAMANO_VISOR = 1280

    /** Cuantas miniaturas se generan a la vez. */
    private const val A_LA_VEZ = 4

    private val puerta = Semaphore(A_LA_VEZ)

    /** Progreso de la primera pasada; null cuando no hay nada que preparar. */
    data class Progreso(val hechas: Int, val total: Int)

    private val _progreso = MutableStateFlow<Progreso?>(null)
    val progreso: StateFlow<Progreso?> = _progreso.asStateFlow()

    private fun carpeta(context: Context, lado: Int): File {
        val dir = File(File(context.filesDir, "miniaturas"), lado.toString())
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun archivo(context: Context, clave: String, lado: Int): File =
        File(carpeta(context, lado), nombreDe(clave))

    private fun nombreDe(clave: String): String {
        val resumen = MessageDigest.getInstance("SHA-1").digest(clave.toByteArray())
        val texto = StringBuilder(resumen.size * 2)
        for (byte in resumen) texto.append(String.format("%02x", byte))
        return texto.toString()
    }

    /** True cuando esa miniatura ya esta guardada en el almacen. */
    fun tiene(context: Context, clave: String, lado: Int = TAMANO_REJILLA): Boolean =
        archivo(context, clave, lado).exists()

    /** Lee del almacen. Null cuando todavia no existe o el archivo esta dañado. */
    suspend fun leer(
        context: Context,
        clave: String,
        lado: Int = TAMANO_REJILLA,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val file = archivo(context, clave, lado)
        if (!file.exists() || file.length() <= 0L) return@withContext null
        runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    /**
     * Genera la miniatura una sola vez y la deja guardada. Null cuando el sistema no la da
     * (formato raro, archivo que ya no esta, Android viejo).
     */
    suspend fun generar(
        context: Context,
        clave: String,
        lado: Int = TAMANO_REJILLA,
    ): Bitmap? {
        if (Build.VERSION.SDK_INT < 29) return null
        if (!clave.startsWith("content://")) return null
        val bitmap = withContext(Dispatchers.IO) {
            puerta.withPermit {
                runCatching {
                    context.contentResolver.loadThumbnail(Uri.parse(clave), Size(lado, lado), null)
                }.getOrNull()
            }
        } ?: return null
        withContext(Dispatchers.IO) { guardar(context, clave, lado, bitmap) }
        return bitmap
    }

    private fun guardar(context: Context, clave: String, lado: Int, bitmap: Bitmap) {
        val destino = archivo(context, clave, lado)
        if (destino.exists()) return
        val temporal = File(destino.parentFile, destino.name + ".tmp")
        runCatching {
            temporal.outputStream().use { salida ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, salida)
            }
            if (destino.exists()) destino.delete()
            temporal.renameTo(destino)
        }.onFailure {
            runCatching { temporal.delete() }
        }
    }

    /** Lee del almacen y, si no esta, la genera y la guarda. */
    suspend fun obtener(
        context: Context,
        clave: String,
        lado: Int = TAMANO_REJILLA,
    ): Bitmap? = leer(context, clave, lado) ?: generar(context, clave, lado)

    /**
     * Primera pasada: genera las miniaturas que falten de la lista dada, avisando del progreso
     * en pantalla. Si se corta, la proxima vez sigue donde quedo (lo ya generado no se repite).
     */
    suspend fun preparar(
        context: Context,
        claves: List<String>,
        lado: Int = TAMANO_REJILLA,
    ) {
        val faltan = claves.filter { it.startsWith("content://") && !tiene(context, it, lado) }
        if (faltan.isEmpty()) {
            _progreso.value = null
            return
        }
        _progreso.value = Progreso(0, faltan.size)
        var hechas = 0
        var lastEmit = System.currentTimeMillis()
        for (clave in faltan) {
            generar(context, clave, lado)
            hechas += 1
            val now = System.currentTimeMillis()
            if (now - lastEmit >= 1000 || hechas == faltan.size) {
                _progreso.value = Progreso(hechas, faltan.size)
                lastEmit = now
            }
        }
        _progreso.value = null
    }
}
