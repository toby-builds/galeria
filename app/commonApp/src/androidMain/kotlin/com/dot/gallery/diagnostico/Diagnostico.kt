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
    /**
     * Arranca la vigilancia SOLO mientras la app esta en primer plano.
     *
     * Antes el callback se volvia a registrar en cada fotograma y nunca paraba: eso mantiene
     * el reloj de fotogramas pidiendo cuadros aunque la app este quieta, y en un telefono de
     * gama media se nota en todo. Ahora se muestrea cada 250 ms (el umbral son 400 ms, asi que
     * no se pierde ningun bloqueo que importe) y se para cuando la app pasa a segundo plano.
     */
    fun arrancar(context: Context) {
        if (corriendo) return
        corriendo = true
        val app = context.applicationContext
        androidx.lifecycle.ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : androidx.lifecycle.DefaultLifecycleObserver {
                override fun onStart(owner: androidx.lifecycle.LifecycleOwner) = empezar(app)
                override fun onStop(owner: androidx.lifecycle.LifecycleOwner) = parar()
            },
        )
    }

    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private var anterior = 0L
    private var ultimoAviso = 0L
    private var activo = false
    private val callback = object : android.view.Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!activo) return
            if (anterior != 0L) {
                val hueco = (frameTimeNanos - anterior) / 1_000_000
                val ahora = System.currentTimeMillis()
                if (hueco >= UMBRAL_MS && ahora - ultimoAviso > 1500) {
                    ultimoAviso = ahora
                    anotar(appGlobal!!, hueco, Thread.currentThread().stackTrace)
                }
            }
            anterior = frameTimeNanos
            android.view.Choreographer.getInstance().postFrameCallbackDelayed(this, 250L)
        }
    }

    private var appGlobal: Context? = null

    private fun empezar(app: Context) {
        appGlobal = app
        activo = true
        anterior = 0L
        main.post { android.view.Choreographer.getInstance().postFrameCallback(callback) }
    }

    private fun parar() {
        activo = false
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
