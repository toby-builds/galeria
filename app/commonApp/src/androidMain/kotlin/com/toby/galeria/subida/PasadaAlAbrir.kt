/*
 * La pasada al abrir la Galería.
 *
 * Si la app estuvo días sin abrirse (o el teléfono apagado), al abrirla se revisa
 * y se sube lo que quedó atrás, sin esperar a la alarma de los 15 minutos.
 *
 * Respeta el interruptor de "solo por wifi / wifi y datos": va con manual = false,
 * así que con datos móviles y "solo wifi" no sube nada.
 */
package com.toby.galeria.subida

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object PasadaAlAbrir {

    /** Si la última pasada fue hace menos de esto, abrir no dispara otra. */
    private const val ESPERA_MINIMA = 10L * 60L * 1000L

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun lanzar(context: Context) {
        val app = context.applicationContext
        if (!SubidaPrefs.activa(app)) return
        val ahora = System.currentTimeMillis()
        val ultima = SubidaPrefs.ultimaPasada(app)
        if (ultima > 0L && ahora - ultima < ESPERA_MINIMA) return
        // Se anota antes de arrancar: si abre la app dos veces seguidas no se repite.
        SubidaPrefs.ultimaPasada(app, ahora)
        alcance.launch {
            runCatching {
                MotorSubida.correr(
                    app,
                    todo = SubidaPrefs.alcance(app) == SubidaPrefs.ALCANCE_TODO,
                    manual = false,
                )
            }
        }
    }
}
