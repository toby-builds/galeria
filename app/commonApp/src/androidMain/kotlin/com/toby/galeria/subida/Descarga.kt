/*
 * La bajada: traer del destino las fotos que no están en el teléfono.
 *
 * Sirve para el teléfono nuevo: se entra la contraseña y la app se trae lo que
 * falta. Nunca borra nada del teléfono y no repite lo que ya está.
 *
 * Con wifi baja sola. Con datos móviles pregunta primero, porque la línea de
 * Toby son 4 GB.
 */
package com.toby.galeria.subida

import android.content.ContentValues
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object MotorDescarga {

    /** Un archivo que está en el destino. */
    data class Remoto(
        val nombre: String,
        val tamano: Long,
        val esVideo: Boolean,
    )

    /** Lo que falta en el teléfono. */
    data class Pendientes(
        val archivos: List<Remoto>,
        val bytes: Long,
        val error: String? = null,
    ) {
        val cuantos: Int get() = archivos.size

        val megas: Long get() = bytes / (1024L * 1024L)
    }

    data class Resumen(
        val bajadas: Int,
        val fallos: Int,
        val motivo: String? = null,
    )

    /** true si ahora mismo la conexión es de datos móviles. */
    fun enDatosMoviles(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val red = cm.activeNetwork ?: return false
        val capacidades = cm.getNetworkCapabilities(red) ?: return false
        return capacidades.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    }

    /** Lo que está en el destino y no está en el teléfono. */
    suspend fun pendientes(context: Context, destino: Destino): Pendientes =
        withContext(Dispatchers.IO) {
            val remotos = destino.listar()
                ?: return@withContext Pendientes(
                    emptyList(), 0L,
                    "No pude leer el destino. Revisa la dirección y la contraseña.",
                )
            if (remotos.isEmpty()) return@withContext Pendientes(emptyList(), 0L)
            val enElTelefono = nombresEnElTelefono(context)
            val faltan = remotos.filter { it.nombre.isNotBlank() && it.nombre !in enElTelefono }
            Pendientes(faltan, faltan.sumOf { it.tamano })
        }

    /** Baja la lista y las deja en la galería del teléfono. */
    suspend fun bajar(
        context: Context,
        destino: Destino,
        lista: List<Remoto>,
    ): Resumen = withContext(Dispatchers.IO) {
        if (lista.isEmpty()) return@withContext Resumen(0, 0, "No falta nada")
        var bien = 0
        var mal = 0
        var ultimoMotivo: String? = null
        for (archivo in lista) {
            val temporal = File(context.cacheDir, "bajada_${System.nanoTime()}.tmp")
            try {
                when (val traido = destino.bajar(archivo.nombre, temporal)) {
                    is ResultadoSubida.Bien -> {
                        if (guardarEnGaleria(context, temporal, archivo)) bien++
                        else {
                            mal++
                            ultimoMotivo = "No pude guardar ${archivo.nombre} en la galería"
                        }
                    }
                    is ResultadoSubida.Fallo -> {
                        mal++
                        ultimoMotivo = traido.motivo
                    }
                }
            } catch (e: Exception) {
                mal++
                ultimoMotivo = motivoDe(e)
            } finally {
                temporal.delete()
            }
        }
        Resumen(bien, mal, ultimoMotivo)
    }

    /** Los nombres de archivo que ya están en el teléfono (fotos y videos). */
    private fun nombresEnElTelefono(context: Context): Set<String> {
        val nombres = mutableSetOf<String>()
        listOf(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        ).forEach { coleccion ->
            try {
                context.contentResolver.query(
                    coleccion,
                    arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                    null, null, null,
                )?.use { cursor ->
                    val columna = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    if (columna >= 0) {
                        while (cursor.moveToNext()) {
                            cursor.getString(columna)?.let { nombres.add(it) }
                        }
                    }
                }
            } catch (_: Throwable) {
                // Si una colección falla, se sigue con la otra.
            }
        }
        return nombres
    }

    /** Mete el archivo bajado en la galería, en su carpeta de siempre. */
    private fun guardarEnGaleria(context: Context, archivo: File, remoto: Remoto): Boolean {
        if (!archivo.exists() || archivo.length() == 0L) return false
        val coleccion = if (remoto.esVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val carpeta = if (remoto.esVideo) {
            Environment.DIRECTORY_MOVIES + "/Galeria"
        } else {
            Environment.DIRECTORY_PICTURES + "/Galeria"
        }
        val valores = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, remoto.nombre)
            put(MediaStore.MediaColumns.MIME_TYPE, tipoDe(remoto))
            put(MediaStore.MediaColumns.RELATIVE_PATH, carpeta)
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        return try {
            val uri = context.contentResolver.insert(coleccion, valores) ?: return false
            val copiado = context.contentResolver.openOutputStream(uri)?.use { salida ->
                archivo.inputStream().use { entrada -> entrada.copyTo(salida) }
                true
            } ?: false
            if (copiado && Build.VERSION.SDK_INT >= 29) {
                val listo = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                context.contentResolver.update(uri, listo, null, null)
            }
            copiado
        } catch (_: Exception) {
            false
        }
    }

    private fun tipoDe(remoto: Remoto): String {
        val nombre = remoto.nombre.lowercase()
        return when {
            nombre.endsWith(".png") -> "image/png"
            nombre.endsWith(".webp") -> "image/webp"
            nombre.endsWith(".heic") -> "image/heic"
            nombre.endsWith(".gif") -> "image/gif"
            remoto.esVideo && nombre.endsWith(".mov") -> "video/quicktime"
            remoto.esVideo && nombre.endsWith(".webm") -> "video/webm"
            remoto.esVideo -> "video/mp4"
            else -> "image/jpeg"
        }
    }
}
