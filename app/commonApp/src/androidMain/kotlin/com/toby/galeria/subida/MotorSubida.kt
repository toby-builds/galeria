/*
 * El motor de la subida: mira la galeria del telefono y manda lo que falte.
 *
 * Corre solo cuando el interruptor esta encendido. Mientras este apagado no se
 * abre ni una foto. Cada foto se copia a un archivo temporal para poder subirla
 * aunque el sistema no deje leerla por ruta, y se borra al terminar.
 */
package com.toby.galeria.subida

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object MotorSubida {

    data class Resumen(
        val subidas: Int,
        val fallos: Int,
        val motivo: String? = null,
    )

    /** Una carpeta del telefono, con cuantas fotos tiene. */
    data class Carpeta(
        val clave: String,
        val nombre: String,
        val cuantas: Int,
    )

    private data class FotoDelTelefono(
        val id: Long,
        val uri: Uri,
        val nombre: String,
        val mime: String,
        val tamano: Long,
        val fechaMs: Long,
        val clave: String,
    )

    /**
     * Sube lo que falte.
     *
     * @param todo true para "subir todo" (recorre la galeria entera), false para
     *   solo lo nuevo desde la ultima revision.
     */
    suspend fun correr(
        context: Context,
        todo: Boolean = false,
        limite: Int = 300,
    ): Resumen = withContext(Dispatchers.IO) {
        if (!SubidaPrefs.activa(context)) {
            return@withContext Resumen(0, 0, "La subida está apagada")
        }
        val destino = destinoElegido(context)
            ?: return@withContext Resumen(0, 0, "No hay ningún destino elegido")

        val arranque = System.currentTimeMillis()
        val fotos = fotosDelTelefono(context, todo, limite)
        if (fotos.isEmpty()) {
            return@withContext Resumen(
                0, 0,
                if (todo) "No hay fotos en la galería del teléfono" else null,
            )
        }

        var bien = 0
        var mal = 0
        for (foto in fotos) {
            // En "subir todo" no se repite lo que ya esta arriba.
            if (todo && SubidaEstado.estadoDe(context, foto.id)?.estado == SubidaEstado.SUBIDA) continue

            SubidaEstado.anotar(context, foto.id, foto.nombre, SubidaEstado.SUBIENDO)
            val temporal = copiarATemporal(context, foto)
            if (temporal == null) {
                mal++
                SubidaEstado.anotar(
                    context, foto.id, foto.nombre, SubidaEstado.FALLO,
                    "No pude leer la foto del teléfono",
                )
                continue
            }
            try {
                val resultado = destino.subir(
                    FotoASubir(
                        nombre = foto.nombre,
                        ruta = temporal.absolutePath,
                        mime = foto.mime,
                        tamano = foto.tamano,
                        fechaMs = foto.fechaMs,
                    )
                )
                when (resultado) {
                    is ResultadoSubida.Bien -> {
                        bien++
                        SubidaEstado.anotar(context, foto.id, foto.nombre, SubidaEstado.SUBIDA)
                        SubidaPrefs.ultimaCopia(context, System.currentTimeMillis())
                    }
                    is ResultadoSubida.Fallo -> {
                        mal++
                        SubidaEstado.anotar(
                            context, foto.id, foto.nombre, SubidaEstado.FALLO, resultado.motivo,
                        )
                    }
                }
            } catch (e: Exception) {
                mal++
                SubidaEstado.anotar(
                    context, foto.id, foto.nombre, SubidaEstado.FALLO, motivoDe(e),
                )
            } finally {
                temporal.delete()
            }
        }

        if (!todo) SubidaPrefs.marcaRevision(context, arranque)
        Resumen(bien, mal, null)
    }

    /** Las fotos del telefono, de la mas nueva a la mas vieja. */
    private fun fotosDelTelefono(context: Context, todo: Boolean, limite: Int): List<FotoDelTelefono> {
        val desde = if (todo) 0L else SubidaPrefs.marcaRevision(context)
        val coleccion = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val columnas = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.RELATIVE_PATH,
        )
        // Solo las carpetas que Toby encendio. Sin ninguna encendida no se sube nada.
        val elegidas = SubidaPrefs.carpetas(context)
        if (elegidas.isEmpty()) return emptyList()
        val seleccion: String?
        val argumentos: Array<String>?
        if (todo) {
            seleccion = null
            argumentos = null
        } else if (desde > 0L) {
            seleccion = "${MediaStore.Images.Media.DATE_ADDED} > ?"
            argumentos = arrayOf((desde / 1000L).toString())
        } else {
            // Primera vez: no se sube todo el historico de golpe, solo lo de hoy en adelante.
            seleccion = "${MediaStore.Images.Media.DATE_ADDED} >= ?"
            argumentos = arrayOf((System.currentTimeMillis() / 1000L).toString())
        }

        val fotos = mutableListOf<FotoDelTelefono>()
        context.contentResolver.query(
            coleccion, columnas, seleccion, argumentos,
            "${MediaStore.Images.Media.DATE_ADDED} DESC",
        )?.use { cursor ->
            val colId = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val colNombre = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val colMime = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
            val colTamano = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val colFecha = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val colBucket = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val colRuta = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            while (cursor.moveToNext() && fotos.size < limite) {
                val id = cursor.getLong(colId)
                val bucket = if (colBucket >= 0) cursor.getString(colBucket) else null
                val ruta = if (colRuta >= 0) cursor.getString(colRuta) else null
                val clave = claveDeCarpeta(ruta, bucket)
                if (clave !in elegidas) continue
                fotos.add(
                    FotoDelTelefono(
                        id = id,
                        uri = ContentUris.withAppendedId(coleccion, id),
                        nombre = cursor.getString(colNombre) ?: "foto_$id.jpg",
                        mime = cursor.getString(colMime) ?: "image/jpeg",
                        tamano = cursor.getLong(colTamano),
                        fechaMs = cursor.getLong(colFecha) * 1000L,
                        clave = clave,
                    )
                )
            }
        }
        return fotos
    }

    /** Las carpetas de fotos del telefono, con cuantas tiene cada una. */
    fun carpetasDelTelefono(context: Context): List<Carpeta> {
        val coleccion = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val columnas = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.RELATIVE_PATH,
        )
        val cuenta = LinkedHashMap<String, Pair<String, Int>>()
        context.contentResolver.query(coleccion, columnas, null, null, null)?.use { cursor ->
            val colBucket = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val colRuta = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            while (cursor.moveToNext()) {
                val bucket = if (colBucket >= 0) cursor.getString(colBucket) else null
                val ruta = if (colRuta >= 0) cursor.getString(colRuta) else null
                val clave = claveDeCarpeta(ruta, bucket)
                val nombre = nombreDeCarpeta(clave, bucket)
                val previo = cuenta[clave]
                cuenta[clave] = nombre to ((previo?.second ?: 0) + 1)
            }
        }
        return cuenta.map { (clave, par) -> Carpeta(clave, par.first, par.second) }
            .sortedWith(compareByDescending<Carpeta> { it.cuantas }.thenBy { it.nombre })
    }

    /** Clave estable de una carpeta: su ruta relativa, o su nombre si no hay ruta. */
    fun claveDeCarpeta(rutaRelativa: String?, bucket: String?): String {
        val ruta = rutaRelativa?.trim()?.trim('/').orEmpty()
        if (ruta.isNotEmpty()) return ruta
        val nombre = bucket?.trim().orEmpty()
        return if (nombre.isEmpty()) "(sin carpeta)" else nombre
    }

    private fun nombreDeCarpeta(clave: String, bucket: String?): String {
        val ultimo = clave.split('/').lastOrNull().orEmpty()
        return when {
            ultimo.isNotBlank() -> ultimo
            !bucket.isNullOrBlank() -> bucket
            else -> clave
        }
    }

    /** Copia la foto a la cache para poder subirla por partes. */
    private fun copiarATemporal(context: Context, foto: FotoDelTelefono): File? = try {
        val carpeta = File(context.cacheDir, "subida").apply { mkdirs() }
        val destino = File(carpeta, nombreSeguro(foto.nombre))
        context.contentResolver.openInputStream(foto.uri)?.use { entrada ->
            destino.outputStream().use { salida -> entrada.copyTo(salida) }
        } ?: return null
        destino
    } catch (_: Exception) {
        null
    }
}
