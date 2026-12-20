/*
 * Diagnostico de bloqueos.
 *
 * El emulador no reproduce el "no responde" del telefono de Toby, asi que la app se mide a si
 * misma: un hilo aparte vigila al hilo principal y, cuando lo encuentra trabajando mas de medio
 * segundo, copia SU pila (no la del callback que lo llamo), junto con la pantalla abierta y la
 * memoria. Asi se ve el trabajo culpable en SU telefono, sin adivinar.
 */
package com.dot.gallery.diagnostico

import android.content.Context
import android.content.Intent
import android.os.Looper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Cronometro de arranque. A diferencia de StartupTracer (que solo escribe en las compilaciones
 * de prueba), este escribe SIEMPRE en el logcat con la etiqueta GaleriaArranque, para poder
 * medir en el telefono de Toby y en el emulador con el mismo numero.
 */
object Arranque {

    private val t0 = android.os.SystemClock.elapsedRealtime()
    private var primeraMiniatura = false

    fun marca(nombre: String) {
        if (nombre.startsWith("primera miniatura") && primeraMiniatura) return
        if (nombre.startsWith("primera miniatura")) primeraMiniatura = true
        android.util.Log.i("GaleriaArranque", "$nombre a ${android.os.SystemClock.elapsedRealtime() - t0} ms")
    }
}

object Diagnostico {

    private const val UMBRAL_MS = 400L
    private const val MAXIMO_LINEAS = 400

    /** Pantalla que esta abierta ahora mismo; la ponen las pantallas al dibujarse. */
    @Volatile
    var pantalla: String = "inicio"

    @Volatile
    private var corriendo = false

    private val formato = SimpleDateFormat("dd/MM HH:mm:ss.SSS", Locale.US)

    private fun archivo(context: Context): File = File(context.filesDir, "diagnostico.txt")

    fun texto(context: Context): String =
        if (archivo(context).exists()) archivo(context).readText() else ""

    fun vaciar(context: Context) {
        archivo(context).delete()
    }

    /** Se llama una vez al arrancar la app. */
    fun arrancar(context: Context) {
        if (corriendo) return
        corriendo = true
        val app = context.applicationContext
        // Se mide lo que de verdad se siente: el hueco entre cuadro y cuadro. Un callback de
        // Choreographer corre en el hilo principal, asi que si ese hilo se atasca el hueco sale
        // exacto y la pila se copia desde el propio hilo, sin obligarlo a detenerse.
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            val coreo = android.view.Choreographer.getInstance()
            var anterior = 0L
            var ultimoAviso = 0L
            val callback = object : android.view.Choreographer.FrameCallback {
                override fun doFrame(frameTimeNanos: Long) {
                    if (anterior != 0L) {
                        val hueco = (frameTimeNanos - anterior) / 1_000_000
                        val ahora = System.currentTimeMillis()
                        if (hueco >= UMBRAL_MS && ahora - ultimoAviso > 1500) {
                            ultimoAviso = ahora
                            anotar(app, hueco, Thread.currentThread().stackTrace)
                        }
                    }
                    anterior = frameTimeNanos
                    coreo.postFrameCallback(this)
                }
            }
            coreo.postFrameCallback(callback)
        }
    }

    private fun anotar(context: Context, tardanza: Long, traza: Array<StackTraceElement>) {
        try {
            // Compacto a proposito: 8 marcos con el nombre corto de la clase. Asi el informe
            // cabe en un mensaje y se puede mandar sin que se corte.
            val pila = traza
                .filterNot { it.className.startsWith("android.os.") || it.className.startsWith("java.lang.Thread") }
                .take(8)
                .joinToString("\n    ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
            val memoria = Runtime.getRuntime()
            val linea = buildString {
                append(formato.format(Date()))
                append(" · ").append(tardanza).append(" ms · ").append(pantalla)
                append(" · ").append((memoria.totalMemory() - memoria.freeMemory()) / 1048576)
                append("/").append(memoria.maxMemory() / 1048576).append(" MB\n    ")
                append(pila).append("\n")
            }
            val f = archivo(context)
            val previo = if (f.exists()) f.readText() else ""
            val lineas = (previo + linea).lines()
            f.writeText(lineas.takeLast(MAXIMO_LINEAS).joinToString("\n"))
            // La pila va tambien al logcat (recortada): asi el informe del telefono se puede
            // leer sin abrir la app, y el registro del emulador dice quien se traba.
            val pista = pila.replace("\n", " <- ").take(420)
            android.util.Log.w("GaleriaDiagnostico", "bloqueo de $tardanza ms en $pantalla | $pista")
        } catch (e: Throwable) {
            android.util.Log.w("GaleriaDiagnostico", "no se pudo anotar", e)
        }
    }

    /** Comparte el informe como texto, para mandarlo sin cables. */
    fun compartir(context: Context) {
        val cuerpo = texto(context).ifBlank { "Sin bloqueos anotados." }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Diagnóstico de Galería")
            putExtra(Intent.EXTRA_TEXT, cuerpo.takeLast(15000))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir diagnóstico").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
