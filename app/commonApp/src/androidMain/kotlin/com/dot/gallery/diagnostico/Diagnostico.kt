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
        // Un hilo aparte mira al hilo principal cada 120 ms. Si lo encuentra trabajando mas de
        // medio segundo, copia SU pila: ahi sale el trabajo de verdad (Compose midiendo,
        // decodificando una miniatura, ordenando la biblioteca), no el callback que lo llamo.
        Thread({
            val principal = Looper.getMainLooper().thread
            var desde = 0L
            var ultimoAviso = 0L
            while (true) {
                try {
                    Thread.sleep(120)
                    // Mirar el estado del hilo no cuesta nada; copiar su pila SI: lo obliga a
                    // detenerse en un punto seguro y hacerlo ocho veces por segundo mete tirones
                    // propios. Por eso la pila solo se copia cuando ya lleva medio segundo
                    // ocupado y toca anotar. Un hilo esperando en la cola esta en WAITING, asi
                    // que RUNNABLE basta como senal de que hay trabajo encima.
                    if (principal.state != Thread.State.RUNNABLE) {
                        desde = 0L
                        continue
                    }
                    if (desde == 0L) desde = System.currentTimeMillis()
                    val tardanza = System.currentTimeMillis() - desde
                    val ahora = System.currentTimeMillis()
                    if (tardanza >= UMBRAL_MS && ahora - ultimoAviso > 1500) {
                        val pila = principal.stackTrace
                        if (!estaDormido(pila)) {
                            ultimoAviso = ahora
                            anotar(app, tardanza, pila)
                        }
                    }
                } catch (e: Throwable) {
                    android.util.Log.w("GaleriaDiagnostico", "vigilante", e)
                }
            }
        }, "vigilante-principal").apply { isDaemon = true }.start()
    }

    /** Dormido en la cola de mensajes: el hilo principal no esta trabajando. */
    private fun estaDormido(pila: Array<StackTraceElement>): Boolean {
        if (pila.isEmpty()) return true
        val arriba = pila.take(3).joinToString(" ") { "${it.className}.${it.methodName}" }
        return arriba.contains("MessageQueue.nativePollOnce") ||
            arriba.contains("MessageQueue.next") ||
            arriba.contains("Looper.loop")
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
            android.util.Log.w("GaleriaDiagnostico", "bloqueo de $tardanza ms en $pantalla")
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
