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
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object MotorSubida {

    data class Resumen(
        val subidas: Int,
        val fallos: Int,
        val motivo: String? = null,
    )

    /**
     * Una carpeta del telefono, con cuantas fotos y cuantos videos tiene.
     *
     * Se miran las dos colecciones (fotos y videos): si solo se miraran las fotos,
     * una carpeta que solo tiene grabaciones de pantalla (ScreenRecord) no saldria
     * nunca en la lista, y en la pantalla de Limpieza si sale.
     */
    data class Carpeta(
        val clave: String,
        val nombre: String,
        val cuantas: Int,
        val videos: Int = 0,
    )

    /** Los videos se suben solo si no pasan de este tamano. */
    const val TOPE_VIDEO = 300L * 1024L * 1024L

    private data class FotoDelTelefono(
        val id: Long,
        val uri: Uri,
        val nombre: String,
        val mime: String,
        val tamano: Long,
        val fechaMs: Long,
        val clave: String,
        val esVideo: Boolean = false,
    ) {
        /**
         * La clave con la que se recuerda esta subida. Los videos van en negativo
         * para que su id no choque con el de una foto, y para no perder lo que ya
         * esta anotado de las fotos.
         */
        val idEstado: Long get() = if (esVideo) -id else id
    }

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
        manual: Boolean = false,
    ): Resumen = withContext(Dispatchers.IO) {
        if (!SubidaPrefs.activa(context)) {
            return@withContext Resumen(0, 0, "La subida está apagada")
        }
        // La pasada automática no gasta datos móviles: espera wifi. Los botones de
        // la pantalla son otra cosa: si Toby los toca, sube con lo que haya.
        if (!manual && SubidaPrefs.soloWifi(context) && MotorDescarga.enDatosMoviles(context)) {
            return@withContext Resumen(
                0, 0,
                "Esperando wifi: estás con datos móviles y no subo solo",
            )
        }
        val destino = destinoElegido(context)
            ?: return@withContext Resumen(0, 0, "No hay ningún destino elegido")

        // Un destino a medias no se toca. Antes, sin contraseña, el pedido salia sin
        // credenciales, el servidor contestaba 401 y la pantalla decia "el servidor no
        // me dejo crear la carpeta", que era mentira: lo que faltaba era conectarlo.
        destino.falta()?.let { falta ->
            return@withContext Resumen(
                0, 0,
                "Falta conectar el destino: falta $falta. Escríbelo en Subir y dale a Guardar y probar.",
            )
        }

        // La carpeta del destino tiene que existir antes de subir. Si no se puede
        // crear, se dice aquí y no se sube nada: nunca fallar en silencio foto por foto.
        when (val listo = destino.preparar()) {
            is ResultadoSubida.Fallo -> return@withContext Resumen(
                0, 0, "No pude preparar la carpeta en el destino: ${listo.motivo}",
            )
            else -> Unit
        }

        val idDestino = destino.id
        val arranque = System.currentTimeMillis()
        val fotos = fotosDelTelefono(context, todo, limite)
        if (fotos.isEmpty()) {
            return@withContext Resumen(
                0, 0,
                if (todo) "No hay nada que subir en las carpetas encendidas" else null,
            )
        }

        var bien = 0
        var mal = 0
        for (foto in fotos) {
            // En "subir todo" no se repite lo que ya esta arriba.
            if (todo && SubidaEstado.estadoDe(context, idDestino, foto.idEstado)?.estado == SubidaEstado.SUBIDA) continue

            // Un video de mas de 300 MB se queda fuera y se dice por que.
            if (foto.esVideo && foto.tamano > TOPE_VIDEO) {
                mal++
                SubidaEstado.anotar(
                    context, idDestino, foto.idEstado, foto.nombre, SubidaEstado.FALLO,
                    "Video de más de 300 MB: no se sube",
                )
                continue
            }

            SubidaEstado.anotar(context, idDestino, foto.idEstado, foto.nombre, SubidaEstado.SUBIENDO)
            val temporal = copiarATemporal(context, foto)
            if (temporal == null) {
                mal++
                SubidaEstado.anotar(
                    context, idDestino, foto.idEstado, foto.nombre, SubidaEstado.FALLO,
                    "No pude leer el archivo del teléfono",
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
                        SubidaEstado.anotar(context, idDestino, foto.idEstado, foto.nombre, SubidaEstado.SUBIDA)
                        SubidaPrefs.ultimaCopia(context, System.currentTimeMillis())
                    }
                    is ResultadoSubida.Fallo -> {
                        mal++
                        SubidaEstado.anotar(
                            context, idDestino, foto.idEstado, foto.nombre, SubidaEstado.FALLO, resultado.motivo,
                        )
                    }
                }
            } catch (e: Exception) {
                mal++
                SubidaEstado.anotar(
                    context, idDestino, foto.idEstado, foto.nombre, SubidaEstado.FALLO, motivoDe(e),
                )
            } finally {
                temporal.delete()
            }
        }

        if (!todo) SubidaPrefs.marcaRevision(context, arranque)
        SubidaPrefs.ultimaPasada(context, System.currentTimeMillis())
        Resumen(bien, mal, null)
    }

    /** Las colecciones que se miran: fotos y videos. */
    private fun coleccionesDelTelefono(): List<Pair<Uri, Boolean>> = listOf(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI to false,
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI to true,
    )

    /** Lo que se va a subir: fotos y videos de las carpetas encendidas, lo mas nuevo primero. */
    private fun fotosDelTelefono(context: Context, todo: Boolean, limite: Int): List<FotoDelTelefono> {
        val desde = if (todo) 0L else SubidaPrefs.marcaRevision(context)
        val columnas = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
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
            seleccion = "${MediaStore.MediaColumns.DATE_ADDED} > ?"
            argumentos = arrayOf((desde / 1000L).toString())
        } else {
            // Primera vez: no se sube todo el historico de golpe, solo lo de hoy en adelante.
            seleccion = "${MediaStore.MediaColumns.DATE_ADDED} >= ?"
            argumentos = arrayOf((System.currentTimeMillis() / 1000L).toString())
        }

        val fotos = mutableListOf<FotoDelTelefono>()
        for ((coleccion, esVideo) in coleccionesDelTelefono()) {
            if (fotos.size >= limite) break
            try {
                context.contentResolver.query(
                    coleccion, columnas, seleccion, argumentos,
                    "${MediaStore.MediaColumns.DATE_ADDED} DESC",
                )?.use { cursor ->
                    val colId = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val colNombre = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    val colMime = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                    val colTamano = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                    val colFecha = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                    val colBucket = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                    val colRuta = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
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
                                nombre = cursor.getString(colNombre)
                                    ?: if (esVideo) "video_$id.mp4" else "foto_$id.jpg",
                                mime = cursor.getString(colMime)
                                    ?: if (esVideo) "video/mp4" else "image/jpeg",
                                tamano = cursor.getLong(colTamano),
                                fechaMs = cursor.getLong(colFecha) * 1000L,
                                clave = clave,
                                esVideo = esVideo,
                            )
                        )
                    }
                }
            } catch (e: Throwable) {
                Log.w("Subida", "no pude leer la colección de archivos", e)
            }
        }
        return fotos.sortedByDescending { it.fechaMs }
    }

    /** Las carpetas del telefono (fotos y videos), con cuantas tiene cada una. */
    fun carpetasDelTelefono(context: Context): List<Carpeta> {
        val columnas = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
        )
        // Lo que la galeria no muestra no se cuenta. La papelera del telefono y los
        // archivos a medio escribir siguen en el indice de Android, y sumaban de mas:
        // una carpeta con 9 fotos llegaba a decir 19.
        val soloVisibles = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                "${MediaStore.MediaColumns.IS_TRASHED} = 0 AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                "${MediaStore.MediaColumns.IS_PENDING} = 0"
            else -> null
        }
        val fotos = LinkedHashMap<String, Pair<String, Int>>()
        val videos = LinkedHashMap<String, Int>()
        // El mismo archivo indexado dos veces (pasa al moverlo de carpeta) no cuenta doble.
        val vistos = HashSet<String>()
        for ((coleccion, esVideo) in coleccionesDelTelefono()) {
            try {
                context.contentResolver.query(coleccion, columnas, soloVisibles, null, null)?.use { cursor ->
                    val colBucket = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                    val colRuta = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                    val colNombre = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val colTamano = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    while (cursor.moveToNext()) {
                        val bucket = if (colBucket >= 0) cursor.getString(colBucket) else null
                        val ruta = if (colRuta >= 0) cursor.getString(colRuta) else null
                        val nombreArchivo = if (colNombre >= 0) cursor.getString(colNombre) else null
                        val tamano = if (colTamano >= 0) cursor.getLong(colTamano) else 0L
                        val clave = claveDeCarpeta(ruta, bucket)
                        if (!vistos.add("$clave|${nombreArchivo.orEmpty()}|$tamano")) continue
                        val nombre = nombreDeCarpeta(clave, bucket)
                        if (esVideo) {
                            videos[clave] = (videos[clave] ?: 0) + 1
                            if (clave !in fotos) fotos[clave] = nombre to 0
                        } else {
                            val previo = fotos[clave]
                            fotos[clave] = nombre to ((previo?.second ?: 0) + 1)
                        }
                    }
                }
            } catch (e: Throwable) {
                Log.w("Subida", "no pude contar las carpetas del teléfono", e)
            }
        }
        return fotos.map { (clave, par) ->
            Carpeta(clave, par.first, par.second, videos[clave] ?: 0)
        }.sortedWith(compareByDescending<Carpeta> { it.cuantas + it.videos }.thenBy { it.nombre })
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
