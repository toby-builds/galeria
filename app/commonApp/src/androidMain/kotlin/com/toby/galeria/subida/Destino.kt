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

    /**
     * El servidor no dijo que no: dijo "ahora no". Es el 429 (demasiadas peticiones)
     * y el 503 (servicio ocupado). No es un fallo de la foto: se reintenta solo.
     */
    data class Esperando(val motivo: String, val segundos: Long? = null) : ResultadoSubida()
}

/** Intentos por foto cuando el servidor pide esperar, y cuanto se espera entre uno y otro. */
private const val INTENTOS_ESPERA = 4
private val ESPERAS_MS = longArrayOf(3_000L, 8_000L, 20_000L)

/** El "Retry-After" del servidor, sin pasarse: como mucho un minuto por espera. */
private fun segundosDeEspera(respuesta: okhttp3.Response): Long? =
    respuesta.header("Retry-After")?.trim()?.toLongOrNull()?.coerceIn(1L, 60L)

/** Como salio la prueba de conexion de un destino. */
sealed class ResultadoPrueba {
    data object Bien : ResultadoPrueba()
    data class Fallo(val motivo: String) : ResultadoPrueba()
}

interface Destino {
    val id: String
    val nombre: String
    val detalle: String

    /** Comprueba que se puede escribir ahi, sin subir nada. */
    suspend fun probar(): ResultadoPrueba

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
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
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
) : Destino {

    private val base: String = url.trim().trimEnd('/')

    private fun autorizacion(): String = Credentials.basic(usuario.trim(), clave.trim())

    private fun rutaCarpeta(): String {
        val limpia = carpeta.trim().trim('/')
        return if (limpia.isEmpty()) base else "$base/$limpia"
    }

    private fun rutaPapelera(fecha: String): String = "$base/_papelera/$fecha"

    private fun hoy(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    override suspend fun probar(): ResultadoPrueba {
        if (url.isBlank()) return ResultadoPrueba.Fallo("Falta la dirección del servidor")
        if (clave.isBlank()) return ResultadoPrueba.Fallo("Falta la contraseña")
        return try {
            val pedido = Request.Builder()
                .url("$base/")
                .header("Authorization", autorizacion())
                .header("Depth", "0")
                .method("PROPFIND", null)
                .build()
            clienteHttp.newCall(pedido).execute().use { respuesta ->
                when (respuesta.code) {
                    in 200..299 -> ResultadoPrueba.Bien
                    401, 403 -> ResultadoPrueba.Fallo(
                        "El servidor rechazó el usuario o la contraseña (401). " +
                            "Revisa que la contraseña no traiga un espacio al final."
                    )
                    429, 503 -> ResultadoPrueba.Fallo(
                        "El servidor pidió esperar (${respuesta.code}). " +
                            "No es la contraseña: está frenando por muchas peticiones seguidas."
                    )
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
        asegurarCarpeta(rutaCarpeta())
        // 429 y 503 no son un fallo de la foto: se espera y se vuelve a intentar, con
        // espera creciente y respetando lo que pida el servidor en Retry-After.
        var ultimo: ResultadoSubida = ResultadoSubida.Fallo("Sin intentos")
        for (intento in 0 until INTENTOS_ESPERA) {
            ultimo = subirUnaVez(foto, archivo)
            if (ultimo !is ResultadoSubida.Esperando) return ultimo
            if (intento == INTENTOS_ESPERA - 1) break
            val espera = ultimo.segundos?.times(1000L) ?: ESPERAS_MS[intento.coerceAtMost(ESPERAS_MS.size - 1)]
            kotlinx.coroutines.delay(espera)
        }
        return ultimo
    }

    private suspend fun subirUnaVez(foto: FotoASubir, archivo: File): ResultadoSubida {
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
                    429 -> ResultadoSubida.Esperando(
                        "El servidor pidió esperar (429)", segundosDeEspera(respuesta),
                    )
                    503 -> ResultadoSubida.Esperando(
                        "El servidor está ocupado (503)", segundosDeEspera(respuesta),
                    )
                    507 -> ResultadoSubida.Fallo("No queda espacio en el destino")
                    else -> ResultadoSubida.Fallo("El servidor contestó ${respuesta.code}")
                }
            }
        } catch (e: Exception) {
            ResultadoSubida.Fallo(motivoDe(e))
        }
    }

    override suspend fun quitar(nombre: String): ResultadoSubida {
        val fecha = hoy()
        asegurarCarpeta(rutaPapelera(fecha))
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

    private fun asegurarCarpeta(ruta: String) {
        try {
            val pedido = Request.Builder()
                .url("$ruta/")
                .header("Authorization", autorizacion())
                .method("MKCOL", null)
                .build()
            clienteHttp.newCall(pedido).execute().close()
        } catch (_: Exception) {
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
    ),
)

/** Fabrica el destino elegido, o null si todavia no hay ninguno configurado. */
fun destinoElegido(contexto: android.content.Context): Destino? =
    destinosDisponibles(contexto).firstOrNull { it.id == SubidaPrefs.destino(contexto) }
