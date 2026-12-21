/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.cloud.core

/**
 * Ruta fija donde se almacena el sobre de cifrado en el servidor.
 */
const val RUTA_SOBRE_CIFRADO = "llave/sobre.bin"

/**
 * Interfaz para gestionar el sobre de la llave de cifrado en la nube.
 */
interface SobreCifrado {
    suspend fun subirSobre(sobre: ByteArray): Result<Unit>
    suspend fun bajarSobre(): Result<ByteArray?>
}
