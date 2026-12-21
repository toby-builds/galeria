/* SPDX-FileCopyrightText: 2026 IacobIacob01 */
/* SPDX-License-Identifier: Apache-2.0 */

package com.dot.gallery.cloud.ui.settings

import android.content.Context
import com.dot.gallery.cloud.core.ProviderRegistry
import com.dot.gallery.cloud.core.RUTA_SOBRE_CIFRADO
import com.dot.gallery.cloud.core.awaitSettledProvider
import com.dot.gallery.core.backup.CifradoFotos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object CifradoCuenta {
    private const val REC_FILE = "recuperacion.bin"

    suspend fun estaActivo(context: Context): Boolean = withContext(Dispatchers.IO) {
        CifradoFotos.leerLlaveLocal(context) != null
    }

    suspend fun activar(context: Context, registry: ProviderRegistry, configId: Long, contrasena: CharArray): Result<String> = withContext(Dispatchers.IO) {
        try {
            val provider = registry.awaitSettledProvider(configId, 5000) ?: return@withContext Result.failure(Exception("el servidor no tiene sobre de cifrado"))
            val (sobre, llave) = CifradoFotos.crearSobreContrasena(contrasena)
            val (sobreRec, texto) = CifradoFotos.crearSobreRecuperacion(llave)
            if (provider.subirSobre(sobre).isFailure) return@withContext Result.failure(Exception("no se pudo subir el sobre"))
            CifradoFotos.guardarLlaveLocal(context, llave)
            File(context.filesDir, REC_FILE).writeText(texto)
            Result.success(texto)
        } catch (e: Exception) { Result.failure(e) }
    }

    suspend fun desbloquear(context: Context, registry: ProviderRegistry, configId: Long, contrasena: CharArray): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val provider = registry.awaitSettledProvider(configId, 5000) ?: return@withContext Result.failure(Exception("el servidor no tiene sobre de cifrado"))
            val sobre = provider.bajarSobre().getOrNull() ?: return@withContext Result.failure(Exception("el servidor no tiene sobre de cifrado"))
            val llave = try { CifradoFotos.abrirSobreContrasena(sobre, contrasena) } catch (e: Exception) { return@withContext Result.failure(Exception("contrasena incorrecta")) }
            CifradoFotos.guardarLlaveLocal(context, llave)
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    suspend fun borrarDelTelefono(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        CifradoFotos.borrarLlaveLocal(context)
        File(context.filesDir, REC_FILE).delete()
        Result.success(Unit)
    }

    suspend fun leerRecuperacionGuardada(context: Context): String? = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, REC_FILE)
        if (file.exists()) file.readText() else null
    }
}

