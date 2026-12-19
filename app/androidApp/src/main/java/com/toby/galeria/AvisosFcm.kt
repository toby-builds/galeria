package com.toby.galeria

import com.dot.gallery.guardian.AvisoGaleria
import com.dot.gallery.guardian.AppAbierta
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * El perro guardian de la galeria, lado servidor.
 *
 * El servidor manda un aviso al tema "galeria" cuando una copia termina, cuando
 * una subida falla y cuando el mecanismo lleva demasiado tiempo callado. Con la
 * app cerrada el aviso queda en la barra; al abrirlo, la galeria se pone al dia
 * sola. Si la app esta abierta, no se molesta con una notificacion.
 */
class AvisosFcm : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        // El servidor no necesita el token: se envia al tema "galeria".
        android.util.Log.i("GaleriaAvisos", "token guardado: $token")
    }

    override fun onMessageReceived(mensaje: RemoteMessage) {
        val datos = mensaje.data
        val titulo = datos["titulo"] ?: mensaje.notification?.title ?: "Galería"
        val texto = datos["texto"] ?: mensaje.notification?.body ?: "Hay novedades en tu galería"
        android.util.Log.i("GaleriaAvisos", "aviso recibido: $titulo")
        if (AppAbierta.estaAbierta) return
        AvisoGaleria.avisar(this, titulo, texto, id = 4)
    }
}
