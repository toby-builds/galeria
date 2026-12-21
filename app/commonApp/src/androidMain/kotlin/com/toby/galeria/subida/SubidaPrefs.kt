/*
 * Preferencias de la subida de fotos de Galeria.
 *
 * Todo vive en SharedPreferences para no tocar la base de datos ni el sistema de
 * cuentas de nube que ya funciona. La subida nace APAGADA: mientras "activa" sea
 * false no sale ni un byte del telefono.
 */
package com.toby.galeria.subida

import android.content.Context
import android.content.SharedPreferences

object SubidaPrefs {

    private const val ARCHIVO = "galeria_subida"

    // Destinos conocidos. El identificador se guarda tal cual.
    const val DESTINO_R2 = "r2"
    const val DESTINO_KOOFR = "koofr"
    const val DESTINO_MEGA = "mega"
    const val DESTINO_DROPBOX = "dropbox"
    // Una nube añadida por Toby desde "Añadir nube" (pCloud, Nextcloud u otra).
    const val DESTINO_NUBE = "nube"

    // Proveedores que hablan WebDAV. Los que no (Dropbox, Drive, OneDrive, Box)
    // necesitarian su propio codigo y no entran aqui.
    const val NUBE_PCLOUD = "pcloud"
    const val NUBE_NEXTCLOUD = "nextcloud"
    const val NUBE_OTRO = "otro"

    // Alcance: solo lo nuevo desde que se encendio, o todo lo que hay.
    const val ALCANCE_NUEVOS = "nuevos"
    const val ALCANCE_TODO = "todo"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    // --- Interruptor general -------------------------------------------------

    fun activa(context: Context): Boolean = prefs(context).getBoolean("activa", false)

    fun activar(context: Context, valor: Boolean) {
        prefs(context).edit().putBoolean("activa", valor).apply()
    }

    // --- Destino -------------------------------------------------------------

    fun destino(context: Context): String = prefs(context).getString("destino", "") ?: ""

    fun elegirDestino(context: Context, id: String) {
        prefs(context).edit().putString("destino", id).apply()
    }

    // --- Alcance -------------------------------------------------------------

    fun alcance(context: Context): String =
        prefs(context).getString("alcance", ALCANCE_NUEVOS) ?: ALCANCE_NUEVOS

    fun elegirAlcance(context: Context, valor: String) {
        prefs(context).edit().putString("alcance", valor).apply()
    }

    // --- R2 (servidor WebDAV propio) ----------------------------------------

    fun r2Url(context: Context): String =
        prefs(context).getString("r2_url", "https://galeria-webdav.cesarronier.workers.dev/dav") ?: ""

    fun r2Url(context: Context, valor: String) {
        prefs(context).edit().putString("r2_url", valor.trim()).apply()
    }

    fun r2Usuario(context: Context): String = prefs(context).getString("r2_usuario", "toby") ?: ""

    fun r2Usuario(context: Context, valor: String) {
        prefs(context).edit().putString("r2_usuario", valor.trim()).apply()
    }

    fun r2Clave(context: Context): String = prefs(context).getString("r2_clave", "") ?: ""

    fun r2Clave(context: Context, valor: String) {
        // Se recorta: al pegar desde el enlace de la boveda se cuela un espacio o un
        // salto de linea y el servidor contesta 401 como si la clave estuviera mal.
        prefs(context).edit().putString("r2_clave", valor.trim()).apply()
    }

    fun r2Carpeta(context: Context): String =
        prefs(context).getString("r2_carpeta", "galeria") ?: "galeria"

    fun r2Carpeta(context: Context, valor: String) {
        prefs(context).edit().putString("r2_carpeta", valor.trim().trim('/')).apply()
    }

    // --- Koofr (tambien WebDAV) ---------------------------------------------

    fun koofrUrl(context: Context): String =
        prefs(context).getString("koofr_url", "https://app.koofr.net/dav/Koofr") ?: ""

    fun koofrUrl(context: Context, valor: String) {
        prefs(context).edit().putString("koofr_url", valor.trim()).apply()
    }

    fun koofrUsuario(context: Context): String = prefs(context).getString("koofr_usuario", "") ?: ""

    fun koofrUsuario(context: Context, valor: String) {
        prefs(context).edit().putString("koofr_usuario", valor.trim()).apply()
    }

    fun koofrClave(context: Context): String = prefs(context).getString("koofr_clave", "") ?: ""

    fun koofrClave(context: Context, valor: String) {
        prefs(context).edit().putString("koofr_clave", valor.trim()).apply()
    }

    fun koofrCarpeta(context: Context): String =
        prefs(context).getString("koofr_carpeta", "Galeria") ?: "Galeria"

    fun koofrCarpeta(context: Context, valor: String) {
        prefs(context).edit().putString("koofr_carpeta", valor.trim().trim('/')).apply()
    }

    // --- Mega ---------------------------------------------------------------

    fun megaEmail(context: Context): String = prefs(context).getString("mega_email", "") ?: ""

    fun megaEmail(context: Context, valor: String) {
        prefs(context).edit().putString("mega_email", valor.trim()).apply()
    }

    fun megaClave(context: Context): String = prefs(context).getString("mega_clave", "") ?: ""

    fun megaClave(context: Context, valor: String) {
        prefs(context).edit().putString("mega_clave", valor).apply()
    }

    fun megaCarpeta(context: Context): String =
        prefs(context).getString("mega_carpeta", "Galería") ?: "Galería"

    fun megaCarpeta(context: Context, valor: String) {
        prefs(context).edit().putString("mega_carpeta", valor.trim()).apply()
    }


    // --- Datos móviles -------------------------------------------------------

    /**
     * true = la pasada automática no sube con datos móviles; espera wifi.
     * La subida a mano (los botones de la pantalla) siempre sube.
     */
    fun soloWifi(context: Context): Boolean = prefs(context).getBoolean("solo_wifi", true)

    fun soloWifi(context: Context, valor: Boolean) {
        prefs(context).edit().putBoolean("solo_wifi", valor).apply()
    }

    /**
     * Lo que dijo la última pasada automática, para enseñarlo en la pantalla.
     * Va por destino: lo que dijo Koofr no es lo que dijo el R2.
     */
    fun ultimoMotivo(context: Context, destinoId: String): String =
        prefs(context).getString("ultimo_motivo_${destinoId.ifBlank { "sin-destino" }}", "") ?: ""

    fun ultimoMotivo(context: Context, destinoId: String, valor: String) {
        prefs(context).edit()
            .putString("ultimo_motivo_${destinoId.ifBlank { "sin-destino" }}", valor)
            .apply()
    }

    // --- Nube añadida por Toby (pCloud, Nextcloud, otra) ---------------------

    fun nubeProveedor(context: Context): String =
        prefs(context).getString("nube_proveedor", "") ?: ""

    fun nubeProveedor(context: Context, valor: String) {
        prefs(context).edit().putString("nube_proveedor", valor).apply()
    }

    fun nubeUrl(context: Context): String =
        prefs(context).getString("nube_url", "") ?: ""

    fun nubeUrl(context: Context, valor: String) {
        prefs(context).edit().putString("nube_url", valor.trim()).apply()
    }

    fun nubeUsuario(context: Context): String =
        prefs(context).getString("nube_usuario", "") ?: ""

    fun nubeUsuario(context: Context, valor: String) {
        prefs(context).edit().putString("nube_usuario", valor.trim()).apply()
    }

    fun nubeClave(context: Context): String =
        prefs(context).getString("nube_clave", "") ?: ""

    fun nubeClave(context: Context, valor: String) {
        prefs(context).edit().putString("nube_clave", valor.trim()).apply()
    }

    fun nubeCarpeta(context: Context): String =
        prefs(context).getString("nube_carpeta", "Galeria") ?: "Galeria"

    fun nubeCarpeta(context: Context, valor: String) {
        prefs(context).edit().putString("nube_carpeta", valor.trim().trim('/')).apply()
    }

    // --- Carpetas elegidas ---------------------------------------------------

    /** Carpetas del telefono que si se suben. Vacio = ninguna (no se sube nada). */
    fun carpetas(context: Context): Set<String> =
        prefs(context).getStringSet("carpetas", emptySet())?.toSet() ?: emptySet()

    fun elegirCarpetas(context: Context, claves: Set<String>) {
        prefs(context).edit().putStringSet("carpetas", claves).apply()
    }

    fun carpetaEncendida(context: Context, clave: String): Boolean =
        carpetas(context).contains(clave)

    fun encenderCarpeta(context: Context, clave: String, encendida: Boolean) {
        val actual = carpetas(context).toMutableSet()
        if (encendida) actual.add(clave) else actual.remove(clave)
        elegirCarpetas(context, actual)
    }

    // --- Marcas de tiempo ----------------------------------------------------

    /** Momento (ms) hasta el que ya se reviso la galeria del telefono. */
    fun marcaRevision(context: Context): Long = prefs(context).getLong("marca_revision", 0L)

    fun marcaRevision(context: Context, valor: Long) {
        prefs(context).edit().putLong("marca_revision", valor).apply()
    }

    /** Momento (ms) de la ultima pasada de la subida (alarma, boton o al abrir). */
    fun ultimaPasada(context: Context): Long = prefs(context).getLong("ultima_pasada", 0L)

    fun ultimaPasada(context: Context, valor: Long) {
        prefs(context).edit().putLong("ultima_pasada", valor).apply()
    }

    /** Momento (ms) de la ultima copia buena. Lo lee el perro guardian. */
    fun ultimaCopia(context: Context): Long = prefs(context).getLong("ultima_copia", 0L)

    fun ultimaCopia(context: Context, valor: Long) {
        prefs(context).edit().putLong("ultima_copia", valor).apply()
    }
}
