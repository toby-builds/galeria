/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */
package com.dot.gallery.app.presentation.main

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * El pellizco de Apple Fotos para cambiar de vista: juntar dos dedos aleja (dias -> meses ->
 * anos) y separarlos acerca. Solo mira cuando hay dos dedos en la pantalla, asi que el
 * arrastre de un dedo sigue siendo de la rejilla y de la lista.
 */
fun Modifier.pellizcarVista(
    onAlejar: () -> Unit = {},
    onAcercar: () -> Unit = {},
    umbral: Float = 0.8f,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var zoom = 1f
        var huboDosDedos = false
        while (true) {
            val evento = awaitPointerEvent()
            if (evento.changes.count { it.pressed } >= 2) {
                huboDosDedos = true
                val paso = evento.calculateZoom()
                if (paso != 1f) {
                    zoom *= paso
                    evento.changes.forEach { it.consume() }
                }
            }
            if (evento.changes.none { it.pressed }) break
        }
        if (!huboDosDedos) return@awaitEachGesture
        when {
            zoom <= umbral -> onAlejar()
            zoom >= 1f / umbral -> onAcercar()
        }
    }
}
