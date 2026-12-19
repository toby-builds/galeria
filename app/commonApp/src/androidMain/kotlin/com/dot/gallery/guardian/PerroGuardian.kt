/*
 * Perro guardian de la galeria.
 *
 * Tres piezas, todas locales (no dependen de que la app este abierta):
 *  - AvisoGaleria: el canal y la notificacion que se ve en la barra.
 *  - EstadoCopia: lo que la copia al servidor deja anotado (ultima vez que
 *    funciono y si la copia esta encendida).
 *  - Vigilante: alarma exacta que despierta a la app cada 6 horas y avisa si
 *    la copia lleva demasiado tiempo sin funcionar. Se rearma al arrancar el
 *    telefono, asi que no muere en silencio ni con la app cerrada.
 */
package com.dot.gallery.guardian

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.dot.gallery.R
import java.util.concurrent.TimeUnit

/** Marca si la app esta en primer plano: lo que ya se ve no se avisa. */
object AppAbierta {
    @Volatile
    var estaAbierta: Boolean = false
}

/** El canal y la notificacion de la galeria. */
object AvisoGaleria {

    const val CANAL = "galeria_avisos"

    fun avisar(context: Context, titulo: String, texto: String, id: Int = 1) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CANAL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CANAL, "Galería", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
            val abrir = Intent().apply {
                setClassName(context, "com.dot.gallery.app.presentation.main.MainActivity")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            var banderas = PendingIntent.FLAG_UPDATE_CURRENT
            if (Build.VERSION.SDK_INT >= 23) banderas = banderas or PendingIntent.FLAG_IMMUTABLE
            val pi = PendingIntent.getActivity(context, id, abrir, banderas)
            val builder = NotificationCompat.Builder(context, CANAL)
                .setSmallIcon(R.drawable.ic_cloud_upload)
                .setContentTitle(titulo)
                .setContentText(texto)
                .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
                .setContentIntent(pi)
                .setAutoCancel(true)
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (e: Throwable) {
            android.util.Log.w("GaleriaAvisos", "no se pudo avisar", e)
        }
    }
}

/** Lo que la copia deja anotado para el vigilante. */
object EstadoCopia {

    private const val PREFS = "galeria_vigilante"
    private const val ULTIMO_EXITO = "ultimo_exito"
    private const val COPIA_ACTIVA = "copia_activa"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** La copia esta encendida en al menos una cuenta con sincronizacion activa. */
    fun marcarActiva(context: Context, activa: Boolean) {
        prefs(context).edit().putBoolean(COPIA_ACTIVA, activa).apply()
    }

    fun estaActiva(context: Context): Boolean = prefs(context).getBoolean(COPIA_ACTIVA, false)

    fun ultimoExito(context: Context): Long = prefs(context).getLong(ULTIMO_EXITO, 0L)

    /** Una pasada de copia termino: se anota la hora y, si hubo algo, se avisa. */
    fun copiaTerminada(context: Context, subidos: Int, fallidos: Int) {
        val p = prefs(context)
        if (fallidos == 0) {
            p.edit().putLong(ULTIMO_EXITO, System.currentTimeMillis()).apply()
        }
        if (subidos > 0 && !AppAbierta.estaAbierta) {
            AvisoGaleria.avisar(
                context,
                "Copia terminada",
                if (fallidos == 0) {
                    "$subidos elementos ya estan en tu servidor."
                } else {
                    "$subidos elementos copiados; $fallidos fallaron."
                },
                id = 2
            )
        }
        Vigilante.armar(context)
    }

    /** Solo para la prueba del emulador: deja el estado como si la copia llevara dias caida. */
    fun simularCaida(context: Context) {
        prefs(context).edit()
            .putBoolean(COPIA_ACTIVA, true)
            .putLong(ULTIMO_EXITO, 0L)
            .apply()
    }
}

/**
 * La alarma que despierta a la app cada 6 horas. Funciona con la app cerrada
 * (el sistema arranca el receptor) y se rearma al encender el telefono.
 */
object Vigilante {

    private const val CADA = 6L * 60L * 60L * 1000L
    private const val TOLERANCIA = 48L * 60L * 60L * 1000L
    private const val PETICION = 4101

    fun armar(context: Context, enMs: Long = CADA) {
        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val cuando = System.currentTimeMillis() + enMs
            val pi = pendiente(context, PETICION)
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, pi)
                android.util.Log.i("GaleriaAvisos", "vigilante armado (sin alarma exacta)")
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, pi)
                android.util.Log.i("GaleriaAvisos", "vigilante armado exacto para $cuando")
            }
        } catch (e: Throwable) {
            android.util.Log.w("GaleriaAvisos", "no se pudo armar el vigilante", e)
        }
    }

    fun revisar(context: Context) {
        try {
            val activa = EstadoCopia.estaActiva(context)
            val ultimo = EstadoCopia.ultimoExito(context)
            android.util.Log.i("GaleriaAvisos", "vigilante revisando: activa=$activa ultimo=$ultimo")
            if (activa && !AppAbierta.estaAbierta) {
                val desde = if (ultimo == 0L) "nunca" else hace(ultimo)
                if (ultimo == 0L || System.currentTimeMillis() - ultimo > TOLERANCIA) {
                    AvisoGaleria.avisar(
                        context,
                        "La copia dejó de funcionar",
                        if (ultimo == 0L) {
                            "Tienes la copia encendida y todavia no ha subido nada a tu servidor."
                        } else {
                            "La ultima copia que funciono fue $desde. Abre Galería y revisa la conexion."
                        },
                        id = 3
                    )
                }
            }
        } catch (e: Throwable) {
            android.util.Log.w("GaleriaAvisos", "fallo la revision del vigilante", e)
        } finally {
            armar(context)
        }
    }

    private fun hace(ms: Long): String {
        val horas = TimeUnit.MILLISECONDS.toHours(System.currentTimeMillis() - ms)
        return when {
            horas < 24 -> "hace $horas horas"
            else -> "hace ${horas / 24} dias"
        }
    }

    private fun pendiente(context: Context, peticion: Int): PendingIntent {
        val i = Intent(context, ReceptorVigilante::class.java).apply {
            action = ReceptorVigilante.ACCION
        }
        var banderas = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= 23) banderas = banderas or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, peticion, i, banderas)
    }
}

/** Despierta el vigilante. El sistema lo llama aunque la app este cerrada. */
class ReceptorVigilante : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Vigilante.revisar(context)
    }

    companion object {
        const val ACCION = "com.toby.galeria.VIGILANTE"
    }
}

/** Al encender el telefono se vuelve a armar: nada queda muerto en silencio. */
class ReceptorArranque : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED ||
            intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            Vigilante.armar(context)
        }
    }
}

/**
 * Gancho de prueba, solo para el emulador. Deja el estado como si la copia
 * llevara dias caida y arma la alarma para dentro de [segundos], asi se puede
 * comprobar de verdad que el aviso llega con la app cerrada.
 */
class ReceptorPrueba : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACCION) return
        if (intent.getStringExtra("clave") != CLAVE) return
        val segundos = intent.getIntExtra("segundos", 90).coerceIn(10, 3600)
        EstadoCopia.simularCaida(context)
        Vigilante.armar(context, segundos * 1000L)
        android.util.Log.i("GaleriaAvisos", "prueba armada para $segundos segundos")
    }

    companion object {
        const val ACCION = "com.toby.galeria.PRUEBA_VIGILANTE"
        const val CLAVE = "perro-guardian"
    }
}
