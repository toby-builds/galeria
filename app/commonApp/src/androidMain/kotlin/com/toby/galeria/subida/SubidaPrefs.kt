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
    const val DESTINO_MEGA = "mega"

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
        prefs(context).edit().putString("r2_clave", valor).apply()
    }

    fun r2Carpeta(context: Context): String =
        prefs(context).getString("r2_carpeta", "galeria") ?: "galeria"

    fun r2Carpeta(context: Context, valor: String) {
        prefs(context).edit().putString("r2_carpeta", valor.trim().trim('/')).apply()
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

    // --- Marcas de tiempo ----------------------------------------------------

    /** Momento (ms) hasta el que ya se reviso la galeria del telefono. */
    fun marcaRevision(context: Context): Long = prefs(context).getLong("marca_revision", 0L)

    fun marcaRevision(context: Context, valor: Long) {
        prefs(context).edit().putLong("marca_revision", valor).apply()
    }

    /** Momento (ms) de la ultima copia buena. Lo lee el perro guardian. */
    fun ultimaCopia(context: Context): Long = prefs(context).getLong("ultima_copia", 0L)

    fun ultimaCopia(context: Context, valor: Long) {
        prefs(context).edit().putLong("ultima_copia", valor).apply()
    }
}
