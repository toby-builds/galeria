/*
 * Estado de la subida, foto por foto.
 *
 * Se guarda en SharedPreferences como un JSON pequeno (id -> estado). No toca la
 * base de datos de la app: si algo sale mal aqui, la galeria sigue igual.
 */
package com.toby.galeria.subida

import android.content.Context
import org.json.JSONObject

object SubidaEstado {

    const val PENDIENTE = "pendiente"
    const val SUBIENDO = "subiendo"
    const val SUBIDA = "subida"
    const val FALLO = "fallo"

    /** Tope de fotos recordadas; las mas viejas se van soltando. */
    private const val MAXIMO = 3000

    data class Foto(
        val id: Long,
        val nombre: String,
        val estado: String,
        val motivo: String?,
        val cuando: Long,
    )

    data class Contadores(
        val pendientes: Int,
        val subiendo: Int,
        val subidas: Int,
        val fallos: Int,
    ) {
        val total: Int get() = pendientes + subiendo + subidas + fallos
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("galeria_subida_estado", Context.MODE_PRIVATE)

    private fun leer(context: Context): MutableMap<Long, Foto> {
        val crudo = prefs(context).getString("fotos", null) ?: return mutableMapOf()
        val mapa = mutableMapOf<Long, Foto>()
        try {
            val json = JSONObject(crudo)
            val claves = json.keys()
            while (claves.hasNext()) {
                val clave = claves.next()
                val objeto = json.optJSONObject(clave) ?: continue
                val id = clave.toLongOrNull() ?: continue
                mapa[id] = Foto(
                    id = id,
                    nombre = objeto.optString("n", ""),
                    estado = objeto.optString("e", PENDIENTE),
                    motivo = objeto.optString("m", "").ifBlank { null },
                    cuando = objeto.optLong("t", 0L),
                )
            }
        } catch (_: Exception) {
            return mutableMapOf()
        }
        return mapa
    }

    private fun guardar(context: Context, mapa: MutableMap<Long, Foto>) {
        // Si se pasa del tope, se van primero las subidas mas viejas.
        if (mapa.size > MAXIMO) {
            val sobran = mapa.size - MAXIMO
            mapa.entries
                .filter { it.value.estado == SUBIDA }
                .sortedBy { it.value.cuando }
                .take(sobran)
                .forEach { mapa.remove(it.key) }
        }
        val json = JSONObject()
        mapa.values.forEach { foto ->
            val objeto = JSONObject()
            objeto.put("n", foto.nombre)
            objeto.put("e", foto.estado)
            objeto.put("m", foto.motivo ?: "")
            objeto.put("t", foto.cuando)
            json.put(foto.id.toString(), objeto)
        }
        prefs(context).edit().putString("fotos", json.toString()).apply()
    }

    fun anotar(
        context: Context,
        id: Long,
        nombre: String,
        estado: String,
        motivo: String? = null,
    ) {
        val mapa = leer(context)
        mapa[id] = Foto(id, nombre, estado, motivo, System.currentTimeMillis())
        guardar(context, mapa)
    }

    fun estadoDe(context: Context, id: Long): Foto? = leer(context)[id]

    fun contar(context: Context): Contadores {
        val fotos = leer(context).values
        return Contadores(
            pendientes = fotos.count { it.estado == PENDIENTE },
            subiendo = fotos.count { it.estado == SUBIENDO },
            subidas = fotos.count { it.estado == SUBIDA },
            fallos = fotos.count { it.estado == FALLO },
        )
    }

    /** Las que ya estan arriba, lo mas nuevo primero. */
    fun subidas(context: Context, limite: Int = 5000): List<Foto> = leer(context).values
        .filter { it.estado == SUBIDA }
        .sortedByDescending { it.cuando }
        .take(limite)

    /** Los fallos con su motivo, lo mas nuevo primero. */
    fun fallos(context: Context, limite: Int = 30): List<Foto> = leer(context).values
        .filter { it.estado == FALLO }
        .sortedByDescending { it.cuando }
        .take(limite)

    /**
     * Las que quedaron en cola porque el servidor pidio esperar (tienen estado pendiente
     * y motivo). Vuelven en la pasada siguiente aunque por fecha ya no entren.
     */
    fun enCola(context: Context, limite: Int = 50): List<Foto> = leer(context).values
        .filter { it.estado == PENDIENTE && it.motivo != null }
        .sortedBy { it.cuando }
        .take(limite)

    /** Marca como pendientes las que fallaron, para reintentar. */
    fun reintentarFallos(context: Context) {
        val mapa = leer(context)
        mapa.forEach { (id, foto) ->
            if (foto.estado == FALLO) {
                mapa[id] = foto.copy(estado = PENDIENTE, motivo = null, cuando = System.currentTimeMillis())
            }
        }
        guardar(context, mapa)
    }

    fun limpiar(context: Context) {
        prefs(context).edit().remove("fotos").apply()
    }
}
