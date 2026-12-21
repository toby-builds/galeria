/*
 * Destinos de la subida de Galeria.
 *
 * Un destino es "a donde van las fotos". Hoy hay dos: el R2 de Toby (servido por
 * su propio WebDAV) y Mega. La interfaz es a proposito pequena para que manana se
 * pueda anadir otro sin tocar el motor ni la pantalla.
 */
package com.toby.galeria.subida

import java.io.File
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import java.util.concurrent.TimeUnit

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
    /** Identificador estable; es lo que se guarda en las preferencias. */
    val id: String

    /** Nombre que ve Toby. */
    val nombre: String

    /** Texto corto para la fila del selector. */
    val detalle: String

    /** Comprueba que se puede escribir ahi, sin subir nada. */
    suspend fun probar(): ResultadoPrueba

    /** Sube una foto. Devuelve Bien o el motivo exacto del fallo. */
    suspend fun subir(foto: FotoASubir): ResultadoSubida
}

internal val clienteHttp: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
}

/**
 * R2 de Toby, hablado por WebDAV. El servidor es el worker propio
 * (galeria-webdav) y guarda en el bucket "galeria".
 */
class DestinoWebDav(
    private val url: String,
    private val usuario: String,
    private val clave: String,
    private val carpeta: String,
) : Destino {

    override val id: String = SubidaPrefs.DESTINO_R2
    override val nombre: String = "Cloudflare R2"
    override val detalle: String = "Tu bucket, por WebDAV"

    private val base: String = url.trimEnd('/')

    private fun autorizacion(): String = Credentials.basic(usuario, clave)

    private fun rutaDeCarpeta(): String {
        val limpia = carpeta.trim().trim('/')
        return if (limpia.isEmpty()) base else "$base/$limpia"
    }

    override suspend fun probar(): ResultadoPrueba {
        if (url.isBlank()) return ResultadoPrueba.Fallo("Falta la dirección del servidor")
        if (clave.isBlank()) return ResultadoPrueba.Fallo("Falta la contraseña")
        return try {
            val pedido = Request.Builder()
                .url(base + "/")
                .header("Authorization", autorizacion())
                .header("Depth", "0")
                .method("PROPFIND", null)
                .build()
            clienteHttp.newCall(pedido).execute().use { respuesta ->
                when (respuesta.code) {
                    in 200..299 -> ResultadoPrueba.Bien
                    401, 403 -> ResultadoPrueba.Fallo("El servidor rechazó el usuario o la contraseña")
                    else -> ResultadoPrueba.Fallo("El servidor contestó ${respuesta.code}")
                }
            }
        } catch (e: Exception) {
            ResultadoPrueba.Fallo(motivoDe(e))
        }
    }

    override suspend fun subir(foto: FotoASubir): ResultadoSubida {
        val archivo = File(foto.ruta)
        if (!archivo.exists()) return ResultadoSubida.Fallo("La foto ya no está en el teléfono")
        asegurarCarpeta()
        return try {
            val cuerpo = object : RequestBody() {
                override fun contentType() = foto.mime.toMediaTypeOrNull()
                override fun contentLength() = archivo.length()
                override fun writeTo(sink: BufferedSink) {
                    archivo.source().use { origen -> sink.writeAll(origen) }
                }
            }
            val pedido = Request.Builder()
                .url("${rutaDeCarpeta()}/${nombreSeguro(foto.nombre)}")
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

    /** Crea la carpeta si falta; si ya existe el servidor contesta 405 y da igual. */
    private fun asegurarCarpeta() {
        if (carpeta.isBlank()) return
        try {
            val pedido = Request.Builder()
                .url(rutaDeCarpeta() + "/")
                .header("Authorization", autorizacion())
                .method("MKCOL", null)
                .build()
            clienteHttp.newCall(pedido).execute().close()
        } catch (_: Exception) {
            // Si no se puede crear, el PUT dirá por qué.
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

/** Fabrica el destino elegido, o null si todavia no hay ninguno configurado. */
fun destinoElegido(contexto: android.content.Context): Destino? = when (SubidaPrefs.destino(contexto)) {
    SubidaPrefs.DESTINO_R2 -> DestinoWebDav(
        url = SubidaPrefs.r2Url(contexto),
        usuario = SubidaPrefs.r2Usuario(contexto),
        clave = SubidaPrefs.r2Clave(contexto),
        carpeta = SubidaPrefs.r2Carpeta(contexto),
    )
    // Mega todavia no tiene cliente: su API pide el inicio de sesion con derivacion de
    // clave y la subida cifrada. Hasta que exista y se pruebe con la cuenta de Toby, no
    // se ofrece como destino para no mandar fotos a un sitio que no funciona.
    else -> null
}
