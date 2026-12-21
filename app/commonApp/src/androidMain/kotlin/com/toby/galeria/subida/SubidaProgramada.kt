/*
 * Subida automatica: la alarma, el receptor y el servicio que la ejecutan.
 *
 * Con el interruptor encendido, cada 15 minutos el sistema despierta a la app y
 * sube lo nuevo, aunque la app este cerrada y el telefono bloqueado. El trabajo
 * va en un servicio en primer plano (con su aviso discreto en la barra) para que
 * Android no lo corte a la mitad cuando hay muchas fotos.
 */
package com.toby.galeria.subida

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Arma y desarma la alarma que despierta la subida. */
object SubidaProgramada {

    const val ACCION = "com.toby.galeria.SUBIDA"

    /** Cada cuanto se revisa si hay fotos nuevas. */
    private const val CADA = 15L * 60L * 1000L
    private const val PETICION = 4301

    fun armar(context: Context, enMs: Long = CADA) {
        if (!SubidaPrefs.activa(context)) {
            desarmar(context)
            return
        }
        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val cuando = System.currentTimeMillis() + enMs
            val pi = pendiente(context)
            // No hace falta exactitud al minuto: con setAndAllowWhileIdle alcanza y
            // no gasta permisos especiales.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, pi)
            android.util.Log.i("GaleriaSubida", "subida armada para dentro de ${enMs / 1000} s")
        } catch (e: Throwable) {
            android.util.Log.w("GaleriaSubida", "no se pudo armar la subida", e)
        }
    }

    fun desarmar(context: Context) {
        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pendiente(context))
        } catch (_: Throwable) {
        }
    }

    private fun pendiente(context: Context): PendingIntent {
        val i = Intent(context, ReceptorSubida::class.java).apply { action = ACCION }
        var banderas = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= 23) banderas = banderas or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, PETICION, i, banderas)
    }
}

/** El sistema llama a esto cuando suena la alarma, con la app cerrada o no. */
class ReceptorSubida : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != SubidaProgramada.ACCION) return
        if (!SubidaPrefs.activa(context)) return
        try {
            val servicio = Intent(context, ServicioSubida::class.java)
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(servicio)
            } else {
                context.startService(servicio)
            }
        } catch (e: Throwable) {
            android.util.Log.w("GaleriaSubida", "no se pudo arrancar el servicio", e)
            SubidaProgramada.armar(context)
        }
    }
}

/** Al encender el telefono se vuelve a armar: no queda muerta en silencio. */
class ReceptorArranqueSubida : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED ||
            intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            if (SubidaPrefs.activa(context)) SubidaProgramada.armar(context, 60_000L)
        }
    }
}

/** El trabajo de subir, en primer plano para que el sistema no lo corte. */
class ServicioSubida : Service() {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val CANAL = "galeria_subida"
        private const val AVISO = 4302
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        empezarEnPrimerPlano()
        alcance.launch {
            val resumen = try {
                // La pasada automatica respeta el alcance elegido: "todo" sube lo que falte
                // del telefono; "solo lo nuevo" sube lo que llego desde la ultima revision.
                MotorSubida.correr(
                    this@ServicioSubida,
                    todo = SubidaPrefs.alcance(this@ServicioSubida) == SubidaPrefs.ALCANCE_TODO,
                )
            } catch (e: Throwable) {
                MotorSubida.Resumen(0, 0, e.message ?: "Error al subir")
            }
            SubidaPrefs.ultimoMotivo(
                this@ServicioSubida,
                SubidaPrefs.destino(this@ServicioSubida),
                resumen.motivo.orEmpty(),
            )
            android.util.Log.i(
                "GaleriaSubida",
                "pasada automatica: subidas=${resumen.subidas} fallos=${resumen.fallos} motivo=${resumen.motivo}",
            )
            if (resumen.subidas > 0) {
                avisar(
                    "Subida terminada",
                    if (resumen.fallos == 0) "${resumen.subidas} fotos nuevas ya están en tu destino."
                    else "${resumen.subidas} fotos subieron; ${resumen.fallos} fallaron.",
                )
            } else if (resumen.fallos > 0) {
                avisar("La subida tuvo fallos", "${resumen.fallos} fotos no pudieron subir. Abre Galería para ver el motivo.")
            }
            SubidaProgramada.armar(this@ServicioSubida)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        alcance.cancel()
        super.onDestroy()
    }

    private fun empezarEnPrimerPlano() {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CANAL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CANAL,
                        "Subida de fotos",
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply {
                        // Discreto: sin sonido y sin vibración. No se puede quitar del todo
                        // porque Android duerme la app sin un aviso en primer plano.
                        setSound(null, null)
                        enableVibration(false)
                    }
                )
            }
            val aviso: Notification = NotificationCompat.Builder(this, CANAL)
                .setSmallIcon(com.dot.gallery.R.drawable.ic_cloud_upload)
                .setContentTitle("Subiendo fotos")
                .setContentText("Copiando lo nuevo")
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
            startForeground(AVISO, aviso)
        } catch (e: Throwable) {
            android.util.Log.w("GaleriaSubida", "no se pudo entrar en primer plano", e)
        }
    }

    private fun avisar(titulo: String, texto: String) {
        try {
            com.dot.gallery.guardian.AvisoGaleria.avisar(this, titulo, texto, id = 4303)
        } catch (_: Throwable) {
        }
    }
}
