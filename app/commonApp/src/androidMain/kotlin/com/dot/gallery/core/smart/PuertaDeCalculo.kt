/* SPDX-FileCopyrightText: 2026 IacobIacob01 */
/* SPDX-License-Identifier: Apache-2.0 */
package com.dot.gallery.core.smart

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.dot.gallery.guardian.AppAbierta
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicLong

data class EstadoPuerta(
    val puedeCorrer: Boolean,
    val motivo: String?,
    val bateriaPct: Int,
    val temperaturaC: Float,
    val termico: String,
    val quietoHaceMs: Long
)

object PuertaDeCalculo {
    private val ultimoToque = AtomicLong(System.currentTimeMillis())
    private val bloqueos = mutableSetOf<String>()
    private val semaforo = Semaphore(2)
    private const val QUIETUD_MS = 15_000L

    fun anotarToque() {
        ultimoToque.set(System.currentTimeMillis())
    }

    fun estaElUsuarioQuieto(): Boolean = (System.currentTimeMillis() - ultimoToque.get()) > QUIETUD_MS

    @Synchronized
    fun bloquear(motivo: String) { bloqueos.add(motivo) }

    @Synchronized
    fun desbloquear(motivo: String) { bloqueos.remove(motivo) }

    @Synchronized
    fun motivosDeBloqueo(): Set<String> = bloqueos.toSet()

    fun puedeCorrer(context: Context): Boolean = motivoDeBloqueo(context) == null

    fun motivoDeBloqueo(context: Context): String? {
        synchronized(this) { if (bloqueos.isNotEmpty()) return bloqueos.first() }
        if (AppAbierta.estaAbierta && !estaElUsuarioQuieto()) return "usuario_activo"

        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val temp = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val health = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1

        if (level == -1 || scale == -1) return "bateria_desconocida"
        val pct = (level.toFloat() / scale.toFloat()) * 100
        if (pct < 20f) return "bateria_baja"
        if (temp == -1 || (temp / 10f) > 42f) return "temperatura_alta"
        if (health != BatteryManager.BATTERY_HEALTH_GOOD) return "salud_bateria_mala"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            val status = pm.currentThermalStatus
            if (status > PowerManager.THERMAL_STATUS_MODERATE) return "termico_alto"
        }
        return null
    }

    suspend fun esperarTurno(context: Context, timeoutMs: Long): Boolean {
        val inicio = System.currentTimeMillis()
        while (System.currentTimeMillis() - inicio < timeoutMs) {
            if (puedeCorrer(context)) return true
            delay(500)
        }
        return false
    }

    suspend fun <T> conHueco(bloque: suspend () -> T): T = semaforo.withPermit { bloque() }

    fun estado(context: Context): EstadoPuerta {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: 0
        val temp = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)?.div(10f) ?: 0f
        val termico = if (Build.VERSION.SDK_INT >= 29) (context.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus.toString() else "N/A"
        val motivo = motivoDeBloqueo(context)
        return EstadoPuerta(motivo == null, motivo, level, temp, termico, System.currentTimeMillis() - ultimoToque.get())
    }
}