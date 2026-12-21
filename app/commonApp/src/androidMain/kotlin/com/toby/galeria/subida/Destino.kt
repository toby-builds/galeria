/*
 * Destinos de la subida de Galeria.
 *
 * Un destino es "a donde van las fotos". Todos los de ahora hablan WebDAV: el R2
 * de Toby (por su worker galeria-webdav) y Koofr. La interfaz es pequena a
 * proposito para que manana entren Mega o Dropbox sin tocar el motor ni la
 * pantalla.
 */
package com.toby.galeria.subida

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source

/** Una foto que va a viajar. */
data class FotoASubir(
    val nombre: String,
    val ruta: String,
    val mime: String,
    val tamano: Long,
    val fechaMs: Long,
)

/** Como termino una subida. */
sealed class ResultadoSubida {
    data object Bien : ResultadoSubida()
    data class Fallo(val motivo: String) : ResultadoSubida()
}

/** Como salio la prueba de conexion de un destino. */
sealed class ResultadoPrueba {
    data object Bien : ResultadoPrueba()
    data class Fallo(val motivo: String) : ResultadoPrueba()
}

interface Destino {
    val id: String
    val nombre: String
    val detalle: String

    /**
     * Lo que le falta para estar conectado, o null si ya esta completo.
     *
     * Sirve para no salir a la red con un destino a medias: si falta la
     * contrasena, el servidor contesta 401 y antes se contaba como si el
     * servidor no dejara crear la carpeta, que era mentira.
     */
    fun falta(): String? = null

    /** Comprueba que se puede escribir ahi, sin subir nada. */
    suspend fun probar(): ResultadoPrueba

    /** Deja listo el destino antes de subir: crea la carpeta si no existe. */
    suspend fun preparar(): ResultadoSubida = ResultadoSubida.Bien

    /** Lo que hay hoy en la carpeta del destino. null si no se pudo mirar. */
    suspend fun listar(): List<MotorDescarga.Remoto>? = null

    /** Baja un archivo del destino a un archivo del teléfono. */
    suspend fun bajar(nombre: String, archivo: java.io.File): ResultadoSubida =
        ResultadoSubida.Fallo("Este destino todavía no sabe bajar")

    /** Sube una foto. */
    suspend fun subir(foto: FotoASubir): ResultadoSubida

    /**
     * Saca del destino un archivo que subio la app: lo mueve a la papelera del
     * mismo destino (no lo borra), asi se puede deshacer.
     */
    suspend fun quitar(nombre: String): ResultadoSubida

    /** Vacia las carpetas de papelera con mas de 30 dias. */
    suspend fun limpiarPapelera()
}

internal val clienteHttp: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.MINUTES)
        .readTimeout(2, TimeUnit.MINUTES)
        .build()
}

/**
 * Un destino WebDAV generico: el R2 de Toby y Koofr usan el mismo camino.
 */
class DestinoWebDav(
    override val id: String,
    override val nombre: String,
    override val detalle: String,
    private val url: String,
    private val usuario: String,
    private val clave: String,
    private val carpeta: String,
    /** Como se llama el campo del usuario en este servicio: "usuario" o "correo". */
    private val campoUsuario: String = "usuario",
    /** Si el usuario tiene que ser un correo completo (Koofr y pCloud lo son). */
    private val correoObligatorio: Boolean = false,
) : Destino {

    private val base: String = url.trim().trimEnd('/')

    override fun falta(): String? = when {
        base.isBlank() -> "la dirección del servidor"
        usuario.isBlank() -> "el $campoUsuario"
        correoObligatorio && !usuario.trim().contains("@") ->
            "el $campoUsuario completo, con arroba: lo que hay escrito (\"${usuario.trim()}\") no es un correo"
        clave.isBlank() -> "la contraseña"
        else -> null
    }

    private fun autorizacion(): String = Credentials.basic(usuario.trim(), clave.trim())

    /** Codifica un trozo de ruta para que quepa en la URL (espacios, acentos, enie). */
    private fun codificar(trozo: String): String =
        java.net.URLEncoder.encode(trozo, "UTF-8").replace("+", "%20")

    /** Arma la URL de una ruta relativa dentro del destino. */
    private fun urlDeRuta(ruta: String): String {
        val partes = ruta.split('/').filter { it.isNotBlank() }.joinToString("/") { codificar(it) }
        return if (partes.isEmpty()) base else "$base/$partes"
    }

    private fun rutaCarpeta(): String = urlDeRuta(carpeta)

    private fun rutaPapelera(fecha: String): String = urlDeRuta("_papelera/$fecha")

    /**
     * Deja la carpeta del destino lista antes de subir.
     *
     * Antes se mandaba un MKCOL a ciegas por cada foto y no se miraba la respuesta:
     * si el servidor lo negaba, la subida fallaba despues con un 403 sin explicar.
     */
    override suspend fun preparar(): ResultadoSubida = crearRuta(carpeta)

    /** Crea una ruta dentro del destino, nivel por nivel, y dice que paso. */
    private fun crearRuta(ruta: String): ResultadoSubida {
        if (base.isBlank()) return ResultadoSubida.Fallo("Falta la dirección del servidor")
        val partes = ruta.trim().trim('/').split('/').filter { it.isNotBlank() }
        if (partes.isEmpty()) return ResultadoSubida.Bien
        var acumulada = base
        for (parte in partes) {
            acumulada = "$acumulada/${codificar(parte)}"
            try {
                val pedido = Request.Builder()
                    .url("$acumulada/")
                    .header("Authorization", autorizacion())
                    .method("MKCOL", null)
                    .build()
                clienteHttp.newCall(pedido).execute().use { respuesta ->
                    when (respuesta.code) {
                        in 200..299, 405 -> Unit // 405: ya existia
                        401 -> return ResultadoSubida.Fallo(
                            "El usuario o la contraseña no son los del servidor (401). Revisa que el correo " +
                                "esté completo y que la contraseña sea la de aplicación, no la de la cuenta."
                        )
                        403 -> return ResultadoSubida.Fallo(
                            "El servidor no deja escribir en esta cuenta (403). " +
                                "Revisa que la cuenta tenga permiso en la carpeta del destino."
                        )
                        409 -> return ResultadoSubida.Fallo(
                            "No pude crear la carpeta \"$parte\": falta la carpeta de arriba."
                        )
                        else -> return ResultadoSubida.Fallo(
                            "No pude crear la carpeta \"$parte\": el servidor contestó ${respuesta.code}"
                        )
                    }
                }
            } catch (e: Exception) {
                return ResultadoSubida.Fallo(motivoDe(e))
            }
        }
        return ResultadoSubida.Bien
    }

    private fun hoy(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    override suspend fun probar(): ResultadoPrueba {
        falta()?.let { return ResultadoPrueba.Fallo("Falta $it") }
        try {
            val pedido = Request.Builder()
                .url("$base/")
                .header("Authorization", autorizacion())
                .header("Depth", "0")
                .method("PROPFIND", null)
                .build()
            clienteHttp.newCall(pedido).execute().use { respuesta ->
                when (respuesta.code) {
                    in 200..299 -> Unit
                    401, 403 -> return ResultadoPrueba.Fallo(
                        "El usuario o la contraseña no son los del servidor (401). Revisa que el correo " +
                            "esté completo y que la contraseña sea la de aplicación, no la de la cuenta."
                    )
                    429 -> return ResultadoPrueba.Fallo(
                        "El servidor pidió esperar (429): demasiadas peticiones seguidas. " +
                            "Prueba otra vez en unos minutos."
                    )
                    else -> return ResultadoPrueba.Fallo("El servidor contestó ${respuesta.code}")
                }
            }
        } catch (e: Exception) {
            return ResultadoPrueba.Fallo(motivoDe(e))
        }
        // Entré bien. Ahora la carpeta: así "Guardar y probar" avisa si no se puede crear.
        return when (val creada = crearRuta(carpeta)) {
            is ResultadoSubida.Fallo -> ResultadoPrueba.Fallo(creada.motivo)
            else -> ResultadoPrueba.Bien
        }
    }

    override suspend fun subir(foto: FotoASubir): ResultadoSubida {
        if (base.isBlank()) return ResultadoSubida.Fallo("Falta la dirección del servidor")
        val archivo = File(foto.ruta)
        if (!archivo.exists()) return ResultadoSubida.Fallo("El archivo ya no está en el teléfono")
        return try {
            val cuerpo = object : RequestBody() {
                override fun contentType() = foto.mime.toMediaTypeOrNull()
                override fun contentLength() = archivo.length()
                override fun writeTo(sink: BufferedSink) {
                    archivo.source().use { origen -> sink.writeAll(origen) }
                }
            }
            val pedido = Request.Builder()
                .url("${rutaCarpeta()}/${nombreSeguro(foto.nombre)}")
                .header("Authorization", autorizacion())
                .put(cuerpo)
                .build()
            clienteHttp.newCall(pedido).execute().use { respuesta ->
                when (respuesta.code) {
                    in 200..299 -> ResultadoSubida.Bien
                    401, 403 -> ResultadoSubida.Fallo("El servidor rechazó el usuario o la contraseña")
                    507 -> ResultadoSubida.Fallo("No queda espacio en el destino")
                    else -> ResultadoSubida.Fallo("El servidor contestó ${respuesta.code}")
                }
            }
        } catch (e: Exception) {
            ResultadoSubida.Fallo(motivoDe(e))
        }
    }

    override suspend fun listar(): List<MotorDescarga.Remoto>? {
        if (base.isBlank()) return null
        return try {
            val pedido = Request.Builder()
                .url("${rutaCarpeta()}/")
                .header("Authorization", autorizacion())
                .header("Depth", "1")
                .method("PROPFIND", null)
                .build()
            val xml = clienteHttp.newCall(pedido).execute().use { respuesta ->
                if (respuesta.code !in 200..299) return null
                respuesta.body?.string().orEmpty()
            }
            val salida = mutableListOf<MotorDescarga.Remoto>()
            Regex("<[^>]*response[^>]*>(.*?)</[^>]*response>", RegexOption.DOT_MATCHES_ALL)
                .findAll(xml).forEach { bloque ->
                    val texto = bloque.groupValues[1]
                    val href = Regex("<[^>]*href[^>]*>([^<]+)<").find(texto)
                        ?.groupValues?.get(1) ?: return@forEach
                    if (href.trim().endsWith("/")) return@forEach // es una carpeta
                    val crudo = href.trim().substringAfterLast('/')
                    val nombre = runCatching {
                        java.net.URLDecoder.decode(crudo, "UTF-8")
                    }.getOrDefault(crudo)
                    if (nombre.isBlank()) return@forEach
                    val tamano = Regex("<[^>]*getcontentlength[^>]*>([0-9]+)<", RegexOption.IGNORE_CASE)
                        .find(texto)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                    val bajo = nombre.lowercase()
                    val esVideo = bajo.endsWith(".mp4") || bajo.endsWith(".mov") ||
                        bajo.endsWith(".webm") || bajo.endsWith(".mkv") || bajo.endsWith(".3gp")
                    salida.add(MotorDescarga.Remoto(nombre, tamano, esVideo))
                }
            salida
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun bajar(nombre: String, archivo: java.io.File): ResultadoSubida {
        if (base.isBlank()) return ResultadoSubida.Fallo("Falta la dirección del servidor")
        return try {
            val pedido = Request.Builder()
                .url("${rutaCarpeta()}/${codificar(nombre)}")
                .header("Authorization", autorizacion())
                .get()
                .build()
            clienteHttp.newCall(pedido).execute().use { respuesta ->
                if (respuesta.code !in 200..299) {
                    return ResultadoSubida.Fallo(
                        "El servidor contestó ${respuesta.code} al bajar $nombre"
                    )
                }
                val cuerpo = respuesta.body ?: return ResultadoSubida.Fallo("El servidor no mandó el archivo")
                cuerpo.byteStream().use { entrada ->
                    archivo.outputStream().use { salida -> entrada.copyTo(salida) }
                }
            }
            if (archivo.length() == 0L) ResultadoSubida.Fallo("El archivo bajó vacío")
            else ResultadoSubida.Bien
        } catch (e: Exception) {
            ResultadoSubida.Fallo(motivoDe(e))
        }
    }

    override suspend fun quitar(nombre: String): ResultadoSubida {
        val fecha = hoy()
        crearRuta("_papelera/$fecha")
        return try {
            // MOVE: el archivo pasa a la papelera del mismo destino. Nunca se borra de una.
            val pedido = Request.Builder()
                .url("${rutaCarpeta()}/${nombreSeguro(nombre)}")
                .header("Authorization", autorizacion())
                .header("Destination", "${rutaPapelera(fecha)}/${nombreSeguro(nombre)}")
                .header("Overwrite", "T")
                .method("MOVE", null)
                .build()
            clienteHttp.newCall(pedido).execute().use { respuesta ->
                when (respuesta.code) {
                    in 200..299 -> ResultadoSubida.Bien
                    404 -> ResultadoSubida.Fallo("Ese archivo ya no está en el destino")
                    else -> ResultadoSubida.Fallo("El servidor contestó ${respuesta.code} al moverlo")
                }
            }
        } catch (e: Exception) {
            ResultadoSubida.Fallo(motivoDe(e))
        }
    }

    override suspend fun limpiarPapelera() {
        try {
            val pedido = Request.Builder()
                .url("$base/_papelera/")
                .header("Authorization", autorizacion())
                .header("Depth", "1")
                .method("PROPFIND", null)
                .build()
            val xml = clienteHttp.newCall(pedido).execute().use { respuesta ->
                if (respuesta.code !in 200..299) return
                respuesta.body?.string().orEmpty()
            }
            val limite = System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
            val formato = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            Regex("<[^>]*href>([^<]+)</[^>]*href>").findAll(xml).forEach { hallado ->
                val ruta = hallado.groupValues[1].trimEnd('/')
                val nombreCarpeta = ruta.substringAfterLast('/')
                val fecha = runCatching { formato.parse(nombreCarpeta) }.getOrNull() ?: return@forEach
                if (fecha.time < limite) {
                    val borrar = Request.Builder()
                        .url(if (ruta.startsWith("http")) ruta else base + "/_papelera/" + nombreCarpeta)
                        .header("Authorization", autorizacion())
                        .header("Depth", "infinity")
                        .delete()
                        .build()
                    clienteHttp.newCall(borrar).execute().close()
                }
            }
        } catch (_: Exception) {
            // La papelera vieja no es urgente: si falla, se intenta en la proxima.
        }
    }

}

/** Un nombre que no rompa rutas ni URLs. */
internal fun nombreSeguro(nombre: String): String {
    val limpio = nombre.trim().replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
    return if (limpio.isEmpty()) "foto" else limpio
}

/** Traduce el error de red a algo que Toby pueda entender. */
internal fun motivoDe(e: Exception): String = when (e) {
    is java.net.UnknownHostException -> "Sin internet o el servidor no existe"
    is java.net.SocketTimeoutException -> "El servidor tardó demasiado"
    is javax.net.ssl.SSLException -> "Problema de seguridad con el servidor"
    else -> e.message?.take(120) ?: e::class.simpleName ?: "Error desconocido"
}

/** Como se llama la nube que Toby anadio. */
fun nombreDeNube(proveedor: String): String = when (proveedor) {
    SubidaPrefs.NUBE_PCLOUD -> "pCloud"
    SubidaPrefs.NUBE_NEXTCLOUD -> "Nextcloud"
    SubidaPrefs.NUBE_OTRO -> "Otra nube"
    else -> "Nube"
}

/**
 * La direccion que se usa de verdad para una nube.
 *
 * Nextcloud casi nunca se escribe entera: se pone el servidor y el resto lo arma
 * la app, que es donde la gente se equivoca.
 */
fun urlDeNube(proveedor: String, url: String, usuario: String): String {
    val limpia = url.trim().trimEnd('/')
    if (limpia.isEmpty()) return limpia
    if (proveedor != SubidaPrefs.NUBE_NEXTCLOUD) return limpia
    if (limpia.contains("/remote.php/dav")) return limpia
    val quien = usuario.trim()
    return if (quien.isEmpty()) "$limpia/remote.php/dav" else "$limpia/remote.php/dav/files/$quien"
}

/** Los destinos que la app sabe usar hoy. */
fun destinosDisponibles(contexto: android.content.Context): List<Destino> = listOf(
    DestinoWebDav(
        id = SubidaPrefs.DESTINO_R2,
        nombre = "Cloudflare R2",
        detalle = "Tu servidor, por WebDAV",
        url = SubidaPrefs.r2Url(contexto),
        usuario = SubidaPrefs.r2Usuario(contexto),
        clave = SubidaPrefs.r2Clave(contexto),
        carpeta = SubidaPrefs.r2Carpeta(contexto),
    ),
    DestinoWebDav(
        id = SubidaPrefs.DESTINO_KOOFR,
        nombre = "Koofr",
        detalle = "Tu Koofr, por WebDAV",
        url = SubidaPrefs.koofrUrl(contexto),
        usuario = SubidaPrefs.koofrUsuario(contexto),
        clave = SubidaPrefs.koofrClave(contexto),
        carpeta = SubidaPrefs.koofrCarpeta(contexto),
        campoUsuario = "correo",
        correoObligatorio = true,
    ),
    DestinoWebDav(
        id = SubidaPrefs.DESTINO_NUBE,
        nombre = nombreDeNube(SubidaPrefs.nubeProveedor(contexto)),
        detalle = "Añadida por ti, por WebDAV",
        url = urlDeNube(
            SubidaPrefs.nubeProveedor(contexto),
            SubidaPrefs.nubeUrl(contexto),
            SubidaPrefs.nubeUsuario(contexto),
        ),
        usuario = SubidaPrefs.nubeUsuario(contexto),
        clave = SubidaPrefs.nubeClave(contexto),
        carpeta = SubidaPrefs.nubeCarpeta(contexto),
    ),
)

/** Fabrica el destino elegido, o null si todavia no hay ninguno configurado. */
fun destinoElegido(contexto: android.content.Context): Destino? =
    destinosDisponibles(contexto).firstOrNull { it.id == SubidaPrefs.destino(contexto) }
