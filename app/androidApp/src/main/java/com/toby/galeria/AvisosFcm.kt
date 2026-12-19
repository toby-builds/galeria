package com.toby.galeria

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * El perro guardian de la galeria.
 *
 * El servidor manda un aviso cuando una copia termina, cuando una subida falla
 * y cuando el mecanismo lleva demasiado tiempo callado. Con la app cerrada el
 * aviso queda en la barra; al abrirlo, la galeria se pone al dia sola. Si la
 * app esta abierta, no se molesta con una notificacion.
 */
class AvisosFcm : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        // El servidor no necesita el token: se envia al tema "galeria".
    }

    override fun onMessageReceived(mensaje: RemoteMessage) {
        val datos = mensaje.data
        val titulo = datos["titulo"] ?: mensaje.notification?.title ?: "Galería"
        val texto = datos["texto"] ?: mensaje.notification?.body ?: "Hay novedades en tu galería"
        if (AppAbierta.estaAbierta) return
        avisar(titulo, texto)
    }

    private fun avisar(titulo: String, texto: String) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(
                    NotificationChannel(CANAL, "Galería", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
            val abrir = Intent(this, Class.forName("com.dot.gallery.app.presentation.main.MainActivity"))
            abrir.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            var banderas = PendingIntent.FLAG_UPDATE_CURRENT
            if (Build.VERSION.SDK_INT >= 23) banderas = banderas or PendingIntent.FLAG_IMMUTABLE
            val pi = PendingIntent.getActivity(this, 0, abrir, banderas)
            val builder = if (Build.VERSION.SDK_INT >= 26) {
                android.app.Notification.Builder(this, CANAL)
            } else {
                @Suppress("DEPRECATION")
                android.app.Notification.Builder(this)
            }
            builder
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle(titulo)
                .setContentText(texto)
                .setContentIntent(pi)
                .setAutoCancel(true)
            nm.notify(1, builder.build())
        } catch (e: Throwable) {
            android.util.Log.w("GaleriaAvisos", "no se pudo avisar", e)
        }
    }

    companion object {
        private const val CANAL = "galeria_avisos"
    }
}

/** Marca si la app esta en primer plano, para no avisar de lo que ya se ve. */
object AppAbierta {
    @Volatile
    var estaAbierta: Boolean = false
}
