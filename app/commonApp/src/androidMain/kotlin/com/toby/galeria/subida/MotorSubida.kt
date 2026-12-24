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
        /** Fotos que quedaron esperando turno porque el servidor pidio esperar. */
        val esperando: Int = 0,
    )

    /** Pausa entre una foto y la siguiente: el destino frena si le llegan de golpe. */
    private const val PAUSA_ENTRE_FOTOS_MS = 700L

    /** Solo una pasada a la vez: la automatica y el boton no deben subir en paralelo. */
    private val enCurso = java.util.concurrent.atomic.AtomicBoolean(false)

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
        // Si ya hay una pasada corriendo (la automatica, o un boton pulsado dos veces),
        // esta se va: dos pasadas a la vez son justo lo que provoca los 429.
        if (!enCurso.compareAndSet(false, true)) {
            return@withContext Resumen(0, 0, "Ya hay una subida en curso")
        }
        try {
            correrDeVerdad(context, todo, limite)
        } finally {
            enCurso.set(false)
        }
    }

    private suspend fun correrDeVerdad(context: Context, todo: Boolean, limite: Int): Resumen {
        val destino = destinoElegido(context)
            ?: return Resumen(0, 0, "No hay ningún destino elegido")

        val arranque = System.currentTimeMillis()
        val fotos = fotosDelTelefono(context, todo, limite).toMutableList()
        // Las que quedaron en cola porque el servidor pidio esperar vuelven ahora, aunque
        // por fecha ya no entren en "solo lo nuevo".
        val enCola = SubidaEstado.enCola(context).map { it.id }
            .filter { id -> fotos.none { it.id == id } }
        if (enCola.isNotEmpty()) fotos.addAll(fotosPorId(context, enCola))
        if (fotos.isEmpty()) {
            return Resumen(0, 0, if (todo) "No hay fotos en la galería del teléfono" else null)
        }

        var bien = 0
        var mal = 0
        var esperando = 0
        var cortar = false
        for (foto in fotos) {
            if (cortar) break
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
                    is ResultadoSubida.Esperando -> {
                        // No es un fallo de la foto: queda pendiente y se reintenta en la
                        // pasada siguiente. Y se corta esta pasada, para no seguir
                        // insistiendole a un servidor que ya pidio esperar.
                        esperando++
                        SubidaEstado.anotar(
                            context, foto.id, foto.nombre, SubidaEstado.PENDIENTE, resultado.motivo,
                        )
                        cortar = true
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
            // Un respiro entre archivos: Koofr frena las rafagas con 429.
            if (!cortar) kotlinx.coroutines.delay(PAUSA_ENTRE_FOTOS_MS)
        }

        // La marca de "hasta aqui ya subi" solo avanza si la pasada salio limpia. Si algo
        // fallo o quedo esperando, se deja donde estaba para que la proxima vuelva a verlo.
        if (!todo && mal == 0 && esperando == 0) SubidaPrefs.marcaRevision(context, arranque)
        return Resumen(bien, mal, null, esperando)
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

    /** Las fotos del telefono por su identificador (para volver a intentar las encoladas). */
    private fun fotosPorId(context: Context, ids: List<Long>): List<FotoDelTelefono> {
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
        val salida = mutableListOf<FotoDelTelefono>()
        for (id in ids) {
            try {
                context.contentResolver.query(
                    coleccion, columnas,
                    "${MediaStore.Images.Media._ID} = ?", arrayOf(id.toString()), null,
                )?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use
                    val bucket = cursor.getString(
                        cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                    )
                    val ruta = cursor.getString(
                        cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)
                    )
                    salida.add(
                        FotoDelTelefono(
                            id = id,
                            uri = ContentUris.withAppendedId(coleccion, id),
                            nombre = cursor.getString(
                                cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                            ) ?: "foto_$id.jpg",
                            mime = cursor.getString(
                                cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                            ) ?: "image/jpeg",
                            tamano = cursor.getLong(
                                cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                            ),
                            fechaMs = cursor.getLong(
                                cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                            ) * 1000L,
                            clave = claveDeCarpeta(ruta, bucket),
                        )
                    )
                }
            } catch (_: Exception) {
                // Si esa foto ya no esta en el telefono, se salta.
            }
        }
        return salida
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
