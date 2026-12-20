/*
 * Limpieza dentro de la galeria.
 *
 * Es el motor de la app Limpieza 1.5, metido aqui para no tener dos apps:
 *  - LimpiezaPrefs: que carpetas se limpian, cada cuanto, que edad minima y
 *    cuando fue la ultima corrida.
 *  - PapeleraLimpieza: la papelera propia, 30 dias antes de borrar de verdad.
 *  - MotorLimpieza: la corrida (mueve a la papelera y borra el original).
 *  - VigilanteLimpieza: alarma exacta que corre la limpieza sola y avisa si
 *    una corrida no ocurre. Se rearma al arrancar el telefono.
 *
 * Todo es local: no pasa por ningun servicio de Google ni por ningun servidor.
 */
package com.dot.gallery.limpieza

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.dot.gallery.guardian.AvisoGaleria
import com.dot.gallery.guardian.AppAbierta
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Lo que el usuario eligio para la limpieza automatica. */
object LimpiezaPrefs {

    private const val PREFS = "galeria_limpieza"
    private const val ACTIVA = "activa"
    private const val INTERVALO = "intervalo_horas"
    private const val EDAD = "edad_dias"
    private const val CARPETAS = "carpetas"
    private const val ULTIMA = "ultima_corrida"
    private const val ULTIMA_CUENTA = "ultima_cuenta"
    private const val ULTIMOS_BYTES = "ultimos_bytes"
    private const val ULTIMO_MOTIVO = "ultimo_motivo"
    private const val INCLUIR_VIDEOS = "incluir_videos"

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun activa(context: Context): Boolean = prefs(context).getBoolean(ACTIVA, false)

    fun activar(context: Context, valor: Boolean) {
        prefs(context).edit().putBoolean(ACTIVA, valor).apply()
        if (valor) VigilanteLimpieza.programar(context) else VigilanteLimpieza.cancelar(context)
    }

    fun intervaloHoras(context: Context): Int = prefs(context).getInt(INTERVALO, 24)

    fun intervalo(context: Context, horas: Int) {
        prefs(context).edit().putInt(INTERVALO, horas.coerceIn(1, 168)).apply()
        if (activa(context)) VigilanteLimpieza.programar(context)
    }

    fun edadDias(context: Context): Int = prefs(context).getInt(EDAD, 30)

    fun edad(context: Context, dias: Int) {
        prefs(context).edit().putInt(EDAD, dias.coerceIn(1, 3650)).apply()
    }

    /** Incluir videos en la limpieza. Apagado por defecto: borrar grabaciones sin querer
     *  es peor que no limpiarlas. */
    fun incluirVideos(context: Context): Boolean = prefs(context).getBoolean(INCLUIR_VIDEOS, false)

    fun incluirVideos(context: Context, valor: Boolean) {
        prefs(context).edit().putBoolean(INCLUIR_VIDEOS, valor).apply()
    }

    fun carpetas(context: Context): Set<String> =
        prefs(context).getStringSet(CARPETAS, emptySet()) ?: emptySet()

    fun carpetas(context: Context, valor: Set<String>) {
        prefs(context).edit().putStringSet(CARPETAS, valor).apply()
        if (activa(context)) VigilanteLimpieza.programar(context)
    }

    fun ultimaCorrida(context: Context): Long = prefs(context).getLong(ULTIMA, 0L)

    fun ultimaCuenta(context: Context): Int = prefs(context).getInt(ULTIMA_CUENTA, 0)

    fun ultimosBytes(context: Context): Long = prefs(context).getLong(ULTIMOS_BYTES, 0L)

    fun ultimoMotivo(context: Context): String = prefs(context).getString(ULTIMO_MOTIVO, "") ?: ""

    fun anotarCorrida(context: Context, cuenta: Int, bytes: Long, motivo: String) {
        prefs(context).edit()
            .putLong(ULTIMA, System.currentTimeMillis())
            .putInt(ULTIMA_CUENTA, cuenta)
            .putLong(ULTIMOS_BYTES, bytes)
            .putString(ULTIMO_MOTIVO, motivo)
            .apply()
    }
}

/** Una foto que la limpieza movio a su papelera. */
data class EnPapelera(
    val id: Long,
    val nombre: String,
    val rutaOriginal: String,
    val mime: String,
    val fechaOriginal: Long,
    val fechaBorrado: Long,
    val bytes: Long,
    val archivo: File,
    val esVideo: Boolean = false,
)

/**
 * La papelera propia: el archivo se copia a la carpeta privada de la app y el original se borra.
 * A los 30 dias se borra de verdad. Se puede restaurar a su carpeta original mientras tanto.
 */
object PapeleraLimpieza {

    private const val DIAS = 30

    /**
     * La papelera vive fuera de la app siempre que se pueda: en una carpeta oculta del
     * almacenamiento compartido (Pictures/.galeria-papelera). Asi lo que se mueve ahi NO se
     * pierde si se desinstala la app. Si el telefono no dio el permiso de "acceso a todos los
     * archivos", se cae a la carpeta privada de la app y la pantalla lo dice.
     */
    fun carpeta(context: Context): File {
        val externa = try {
            if (Build.VERSION.SDK_INT >= 30 && android.os.Environment.isExternalStorageManager()) {
                File(
                    android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),
                    ".galeria-papelera",
                )
            } else null
        } catch (e: Throwable) {
            null
        }
        val elegida = externa?.takeIf { it.exists() || it.mkdirs() }
        return (elegida ?: File(context.filesDir, "limpieza/papelera")).apply { mkdirs() }
    }

    /** Si la papelera esta fuera de la app (sobrevive a desinstalarla). */
    fun fueraDeLaApp(context: Context): Boolean =
        runCatching { carpeta(context).absolutePath.contains(".galeria-papelera") }.getOrDefault(false)

    private fun indice(context: Context): File = File(carpeta(context), "indice.txt")

    fun listar(context: Context): List<EnPapelera> {
        val f = indice(context)
        if (!f.exists()) return emptyList()
        return f.readLines().mapNotNull { linea ->
            val partes = linea.split('\t')
            if (partes.size < 8) return@mapNotNull null
            val archivo = File(carpeta(context), partes[7])
            if (!archivo.exists()) return@mapNotNull null
            EnPapelera(
                id = partes[0].toLongOrNull() ?: return@mapNotNull null,
                nombre = partes[1],
                rutaOriginal = partes[2],
                mime = partes[3],
                fechaOriginal = partes[4].toLongOrNull() ?: 0L,
                fechaBorrado = partes[5].toLongOrNull() ?: 0L,
                bytes = partes[6].toLongOrNull() ?: 0L,
                archivo = archivo,
                // Las entradas viejas del indice no traen el campo: son fotos.
                esVideo = partes.getOrNull(8)?.toBoolean() ?: false,
            )
        }.sortedByDescending { it.fechaBorrado }
    }

    fun totalBytes(context: Context): Long = listar(context).sumOf { it.bytes }

    /** Copia el archivo a la papelera y devuelve la entrada creada, o null si no se pudo copiar. */
    fun guardar(
        context: Context,
        id: Long,
        nombre: String,
        rutaOriginal: String,
        mime: String,
        fechaOriginal: Long,
        bytes: Long,
        uri: Uri,
        esVideo: Boolean = false,
    ): EnPapelera? {
        return try {
            val destino = File(carpeta(context), "${System.currentTimeMillis()}_${id}_$nombre")
            context.contentResolver.openInputStream(uri)?.use { entrada ->
                destino.outputStream().use { salida -> entrada.copyTo(salida) }
            } ?: return null
            val entrada = EnPapelera(
                id = id,
                nombre = nombre,
                rutaOriginal = rutaOriginal,
                mime = mime,
                fechaOriginal = fechaOriginal,
                fechaBorrado = System.currentTimeMillis(),
                bytes = if (bytes > 0) bytes else destino.length(),
                archivo = destino,
                esVideo = esVideo,
            )
            indice(context).appendText(
                listOf(
                    entrada.id.toString(),
                    entrada.nombre,
                    entrada.rutaOriginal,
                    entrada.mime,
                    entrada.fechaOriginal.toString(),
                    entrada.fechaBorrado.toString(),
                    entrada.bytes.toString(),
                    destino.name,
                    entrada.esVideo.toString(),
                ).joinToString("\t") + "\n"
            )
            entrada
        } catch (e: Throwable) {
            android.util.Log.w("Limpieza", "no se pudo guardar en la papelera", e)
            null
        }
    }

    /** Devuelve la foto a su carpeta original y la saca de la papelera. */
    fun restaurar(context: Context, entrada: EnPapelera): Boolean {
        return try {
            val valores = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, entrada.nombre)
                put(MediaStore.MediaColumns.MIME_TYPE, entrada.mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, entrada.rutaOriginal)
                if (Build.VERSION.SDK_INT >= 29) {
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val coleccion = if (entrada.esVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val uri = context.contentResolver.insert(coleccion, valores) ?: return false
            context.contentResolver.openOutputStream(uri)?.use { salida ->
                entrada.archivo.inputStream().use { it.copyTo(salida) }
            }
            if (Build.VERSION.SDK_INT >= 29) {
                val listo = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                context.contentResolver.update(uri, listo, null, null)
            }
            quitarDelIndice(context, entrada)
            true
        } catch (e: Throwable) {
            android.util.Log.w("Limpieza", "no se pudo restaurar", e)
            false
        }
    }

    fun borrarDefinitivo(context: Context, entrada: EnPapelera) {
        entrada.archivo.delete()
        quitarDelIndice(context, entrada)
    }

    /** Lo que lleva mas de 30 dias en la papelera se borra de verdad. */
    fun purgar(context: Context, dias: Int = DIAS) {
        val limite = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(dias.toLong())
        listar(context).filter { it.fechaBorrado < limite }.forEach { entrada ->
            entrada.archivo.delete()
            quitarDelIndice(context, entrada)
        }
    }

    fun vaciar(context: Context) {
        listar(context).forEach { it.archivo.delete() }
        indice(context).delete()
    }

    private fun quitarDelIndice(context: Context, entrada: EnPapelera) {
        val f = indice(context)
        if (!f.exists()) return
        val quedan = f.readLines().filterNot { linea ->
            linea.split('\t').lastOrNull() == entrada.archivo.name
        }
        f.writeText(quedan.joinToString("\n").let { if (it.isEmpty()) "" else "$it\n" })
    }
}

/** Lo que dejo una corrida, para mostrarlo en pantalla. */
data class ResultadoLimpieza(val cuenta: Int, val bytes: Long, val motivo: String)

/** El motor: mira las carpetas elegidas, mueve a la papelera y borra el original. */
object MotorLimpieza {

    private const val MAXIMO_POR_CORRIDA = 300

    /** Con "modificar fotos" la app puede borrar sin preguntar; sin eso no se toca nada. */
    fun puedeModificar(context: Context): Boolean = try {
        if (Build.VERSION.SDK_INT >= 30) MediaStore.canManageMedia(context) else true
    } catch (e: Throwable) {
        false
    }

    fun correr(context: Context): ResultadoLimpieza {
        val resultado = correrInterno(context)
        LimpiezaPrefs.anotarCorrida(context, resultado.cuenta, resultado.bytes, resultado.motivo)
        if (resultado.cuenta > 0 && !AppAbierta.estaAbierta) {
            AvisoGaleria.avisar(
                context,
                "Limpieza hecha",
                "${resultado.cuenta} elementos a la papelera (${megas(resultado.bytes)}). " +
                    "Tienes 30 dias para recuperarlas.",
                id = 11,
            )
        }
        return resultado
    }

    private fun correrInterno(context: Context): ResultadoLimpieza {
        if (!LimpiezaPrefs.activa(context)) return ResultadoLimpieza(0, 0, "apagada")
        val carpetas = LimpiezaPrefs.carpetas(context)
        if (carpetas.isEmpty()) return ResultadoLimpieza(0, 0, "sin carpetas")
        if (!puedeModificar(context)) {
            if (!AppAbierta.estaAbierta) {
                AvisoGaleria.avisar(
                    context,
                    "La limpieza necesita permiso",
                    "Dale a Galería el permiso de modificar fotos y la limpieza vuelve a correr sola.",
                    id = 12,
                )
            }
            return ResultadoLimpieza(0, 0, "falta permiso")
        }

        PapeleraLimpieza.purgar(context)

        val limite = (System.currentTimeMillis() / 1000L) - TimeUnit.DAYS.toSeconds(
            LimpiezaPrefs.edadDias(context).toLong()
        )
        var cuenta = 0
        var bytes = 0L

        // Fotos siempre; videos solo si el interruptor "Incluir videos" esta encendido.
        val colecciones = buildList {
            add(MediaStore.Images.Media.EXTERNAL_CONTENT_URI to false)
            if (LimpiezaPrefs.incluirVideos(context)) {
                add(MediaStore.Video.Media.EXTERNAL_CONTENT_URI to true)
            }
        }

        try {
            for ((coleccion, esVideo) in colecciones) {
                if (cuenta >= MAXIMO_POR_CORRIDA) break
                val columnas = arrayListOf(
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    MediaStore.MediaColumns.MIME_TYPE,
                    MediaStore.MediaColumns.DATE_ADDED,
                    MediaStore.MediaColumns.SIZE,
                )
                val seleccion = StringBuilder()
                val argumentos = mutableListOf<String>()
                seleccion.append(
                    MediaStore.MediaColumns.RELATIVE_PATH + " IN (" +
                        carpetas.joinToString(",") { "?" } + ")"
                )
                argumentos.addAll(carpetas)
                if (Build.VERSION.SDK_INT >= 29) {
                    seleccion.append(" AND " + MediaStore.MediaColumns.IS_PENDING + " = 0")
                }
                if (Build.VERSION.SDK_INT >= 30) {
                    seleccion.append(" AND " + MediaStore.MediaColumns.IS_TRASHED + " = 0")
                    seleccion.append(" AND " + MediaStore.MediaColumns.IS_FAVORITE + " = 0")
                }
                seleccion.append(" AND " + MediaStore.MediaColumns.DATE_ADDED + " < ?")
                argumentos.add(limite.toString())

                val candidatos = mutableListOf<Array<String>>()
                context.contentResolver.query(
                    coleccion,
                    columnas.toTypedArray(),
                    seleccion.toString(),
                    argumentos.toTypedArray(),
                    MediaStore.MediaColumns.DATE_ADDED + " ASC",
                )?.use { cursor ->
                    val iId = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val iNombre = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    val iRuta = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
                    val iMime = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                    val iFecha = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                    val iTam = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                    while (cursor.moveToNext() && candidatos.size + cuenta < MAXIMO_POR_CORRIDA) {
                        candidatos.add(
                            arrayOf(
                                cursor.getLong(iId).toString(),
                                cursor.getString(iNombre) ?: if (esVideo) "video" else "foto",
                                cursor.getString(iRuta) ?: "",
                                cursor.getString(iMime) ?: if (esVideo) "video/mp4" else "image/jpeg",
                                cursor.getLong(iFecha).toString(),
                                cursor.getLong(iTam).toString(),
                            )
                        )
                    }
                }

                candidatos.forEach { fila ->
                    val id = fila[0].toLong()
                    val uri = ContentUris.withAppendedId(coleccion, id)
                    val entrada = PapeleraLimpieza.guardar(
                        context = context,
                        id = id,
                        nombre = fila[1],
                        rutaOriginal = fila[2],
                        mime = fila[3],
                        fechaOriginal = fila[4].toLong(),
                        bytes = fila[5].toLong(),
                        uri = uri,
                        esVideo = esVideo,
                    )
                    if (entrada == null) return@forEach
                    val borradas = try {
                        context.contentResolver.delete(uri, null, null)
                    } catch (e: Throwable) {
                        android.util.Log.w("Limpieza", "no se pudo borrar el original", e)
                        0
                    }
                    if (borradas > 0) {
                        cuenta++
                        bytes += entrada.bytes
                    } else {
                        PapeleraLimpieza.borrarDefinitivo(context, entrada)
                    }
                }
            }
        } catch (e: Throwable) {
            android.util.Log.w("Limpieza", "fallo la corrida", e)
            return ResultadoLimpieza(cuenta, bytes, "error")
        }
        return ResultadoLimpieza(cuenta, bytes, if (cuenta == 0) "nada que limpiar" else "ok")
    }

    fun megas(bytes: Long): String = when {
        bytes <= 0 -> "0 MB"
        bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024.0))
    }

    fun fecha(ms: Long): String =
        if (ms <= 0) "nunca" else SimpleDateFormat("d MMM, HH:mm", Locale("es", "ES")).format(Date(ms))
}

/**
 * La alarma exacta que corre la limpieza cada tanto, y el vigilante que avisa si una corrida
 * no ocurre. Se rearma al arrancar el telefono o al actualizar la app.
 */
object VigilanteLimpieza {

    private const val PETICION_LIMPIEZA = 4201
    private const val PETICION_VIGILANTE = 4202

    fun programar(context: Context) {
        if (!LimpiezaPrefs.activa(context)) {
            cancelar(context)
            return
        }
        val cada = TimeUnit.HOURS.toMillis(LimpiezaPrefs.intervaloHoras(context).toLong())
        armar(context, PETICION_LIMPIEZA, ReceptorLimpieza::class.java, ReceptorLimpieza.ACCION, cada)
        armar(
            context,
            PETICION_VIGILANTE,
            ReceptorVigilanteLimpieza::class.java,
            ReceptorVigilanteLimpieza.ACCION,
            cada + TimeUnit.HOURS.toMillis(3),
        )
    }

    fun cancelar(context: Context) {
        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pendiente(context, PETICION_LIMPIEZA, ReceptorLimpieza::class.java, ReceptorLimpieza.ACCION))
            am.cancel(
                pendiente(context, PETICION_VIGILANTE, ReceptorVigilanteLimpieza::class.java, ReceptorVigilanteLimpieza.ACCION)
            )
        } catch (e: Throwable) {
            android.util.Log.w("Limpieza", "no se pudo cancelar", e)
        }
    }

    fun revisar(context: Context) {
        try {
            if (LimpiezaPrefs.activa(context) && !AppAbierta.estaAbierta) {
                val ultima = LimpiezaPrefs.ultimaCorrida(context)
                val tolerancia = TimeUnit.HOURS.toMillis(
                    LimpiezaPrefs.intervaloHoras(context).toLong() + 3
                )
                if (ultima == 0L || System.currentTimeMillis() - ultima > tolerancia) {
                    AvisoGaleria.avisar(
                        context,
                        "La limpieza dejó de correr",
                        "La ultima corrida fue ${MotorLimpieza.fecha(ultima)}. Abre Galería y revisa la limpieza.",
                        id = 13,
                    )
                }
            }
        } catch (e: Throwable) {
            android.util.Log.w("Limpieza", "fallo la revision", e)
        } finally {
            programar(context)
        }
    }

    private fun armar(context: Context, peticion: Int, clase: Class<*>, accion: String, enMs: Long) {
        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val cuando = System.currentTimeMillis() + enMs
            val pi = pendiente(context, peticion, clase, accion)
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, pi)
            }
            android.util.Log.i("Limpieza", "armado $accion para $cuando")
        } catch (e: Throwable) {
            android.util.Log.w("Limpieza", "no se pudo armar $accion", e)
        }
    }

    private fun pendiente(context: Context, peticion: Int, clase: Class<*>, accion: String): PendingIntent {
        val i = Intent(context, clase).apply { this.action = accion }
        var banderas = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= 23) banderas = banderas or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, peticion, i, banderas)
    }
}

/** Corre la limpieza cuando suena la alarma. El sistema lo llama con la app cerrada. */
class ReceptorLimpieza : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendiente = goAsync()
        Thread {
            try {
                MotorLimpieza.correr(context.applicationContext)
            } catch (e: Throwable) {
                android.util.Log.w("Limpieza", "fallo la corrida de la alarma", e)
            } finally {
                VigilanteLimpieza.programar(context.applicationContext)
                pendiente.finish()
            }
        }.start()
    }

    companion object {
        const val ACCION = "com.toby.galeria.LIMPIEZA"
    }
}

/** Avisa si la limpieza lleva demasiado tiempo sin correr. */
class ReceptorVigilanteLimpieza : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        VigilanteLimpieza.revisar(context.applicationContext)
    }

    companion object {
        const val ACCION = "com.toby.galeria.LIMPIEZA_VIGILANTE"
    }
}

/** Al encender el telefono o al actualizar la app se vuelve a armar. */
class ReceptorArranqueLimpieza : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED ||
            intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            VigilanteLimpieza.programar(context.applicationContext)
        }
    }
}
