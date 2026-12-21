/*
 * La lista de nubes que se pueden añadir.
 *
 * Cada una dice su forma de conectar. Hoy todas son WebDAV (dirección, correo y
 * contraseña), pero Mega y otras no usan dirección: piden correo y contraseña y
 * hablan por su propia API. Por eso la forma va en el dato: cuando entre Mega
 * solo se añade su conector, sin rehacer la pantalla.
 */
package com.toby.galeria.subida

/** Como se conecta una nube. */
enum class FormaDeConexion {
    /** Dirección del servidor + usuario + contraseña (WebDAV). */
    WEBDAV,

    /** Solo correo y contraseña de la cuenta; la dirección no se pide. */
    CORREO_CLAVE,
}

/** Una nube de la lista de "Añadir nube". */
data class NubeDisponible(
    val id: String,
    val nombre: String,
    val letra: String,
    val detalle: String,
    val forma: FormaDeConexion,
    val urlPorDefecto: String? = null,
    val disponible: Boolean = true,
)

/** Las nubes que la app ofrece hoy. */
fun nubesDisponibles(): List<NubeDisponible> = listOf(
    NubeDisponible(
        id = SubidaPrefs.DESTINO_KOOFR,
        nombre = "Koofr",
        letra = "K",
        detalle = "10 GB gratis, ya viene con la dirección puesta",
        forma = FormaDeConexion.WEBDAV,
    ),
    NubeDisponible(
        id = SubidaPrefs.NUBE_PCLOUD,
        nombre = "pCloud",
        letra = "p",
        detalle = "La dirección ya viene puesta; pide correo y contraseña",
        forma = FormaDeConexion.WEBDAV,
        urlPorDefecto = "https://webdav.pcloud.com",
    ),
    NubeDisponible(
        id = SubidaPrefs.NUBE_NEXTCLOUD,
        nombre = "Nextcloud",
        letra = "N",
        detalle = "Tu propio servidor; solo pones la dirección",
        forma = FormaDeConexion.WEBDAV,
    ),
    NubeDisponible(
        id = SubidaPrefs.NUBE_OTRO,
        nombre = "Otro",
        letra = "+",
        detalle = "Escribes la dirección WebDAV a mano",
        forma = FormaDeConexion.WEBDAV,
    ),
    // Mega ya está en la lista con su forma (correo y contraseña, sin dirección),
    // pero apagada: falta su conector. Así el hueco queda hecho.
    NubeDisponible(
        id = SubidaPrefs.DESTINO_MEGA,
        nombre = "Mega",
        letra = "M",
        detalle = "Correo y contraseña de la cuenta. Falta el conector.",
        forma = FormaDeConexion.CORREO_CLAVE,
        disponible = false,
    ),
)

/** La nube de la lista con ese id, si existe. */
fun nubePorId(id: String): NubeDisponible? = nubesDisponibles().firstOrNull { it.id == id }
