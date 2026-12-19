/*
 * Diagnostico de bloqueos.
 *
 * El emulador no reproduce el "no responde" del telefono de Toby, asi que la app se mide a si
 * misma: un vigilante de fotogramas anota cada vez que el hilo principal se queda mas de medio
 * segundo, con la pantalla que estaba abierta, la memoria y la pila del hilo principal en ese
 * momento. Con eso se sabe donde se traba en SU telefono, sin adivinar.
 */
package com.dot.gallery.diagnostico

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Diagnostico {

    private const val UMBRAL_MS = 500L
    private const val MAXIMO_LINEAS = 400

    /** Pantalla que esta abierta ahora mismo; la ponen las pantallas al dibujarse. */
    @Volatile
    var pantalla: String = "inicio"

    @Volatile
    private var corriendo = false

    private var ultimoFotograma = 0L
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
        val handler = Handler(Looper.getMainLooper())
        val bucle = object : Runnable {
            override fun run() {
                Choreographer.getInstance().postFrameCallback { ahora ->
                    val anterior = ultimoFotograma
                    ultimoFotograma = ahora
                    if (anterior != 0L) {
                        val tardanza = (ahora - anterior) / 1_000_000L
                        if (tardanza >= UMBRAL_MS) anotar(app, tardanza)
                    }
                    handler.post(this)
                }
            }
        }
        handler.post(bucle)
    }

    private fun anotar(context: Context, tardanza: Long) {
        try {
            val pila = Looper.getMainLooper().thread.stackTrace
                .take(18)
                .joinToString("\n    ") { "${it.className}.${it.methodName}(${it.fileName}:${it.lineNumber})" }
            val memoria = Runtime.getRuntime()
            val linea = buildString {
                append(formato.format(Date()))
                append("  bloqueo de ").append(tardanza).append(" ms")
                append("  pantalla=").append(pantalla)
                append("  memoria=").append((memoria.totalMemory() - memoria.freeMemory()) / 1048576).append(" MB de ")
                append(memoria.maxMemory() / 1048576).append(" MB")
                append("\n    hilo principal:\n    ").append(pila).append("\n")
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
