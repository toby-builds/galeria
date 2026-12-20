/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.feature.settings.ui

import androidx.compose.runtime.Stable
import com.dot.gallery.data.entity.SmartScanPhaseEntity
import com.dot.gallery.data.entity.SmartScanRunEntity

/**
 * Por qué el escaneo no avanza aunque la app lo marque como activo. La pantalla lo enseña
 * en claro en vez de decir "Escaneando" cuando en realidad está esperando.
 */
enum class SmartScanWaitReason {
    /** "Escanear solo con el cargador" está encendido y el teléfono no está enchufado. */
    CHARGER,

    /** El sistema no deja trabajar con la batería baja. */
    BATTERY,

    /** El trabajo está en cola y el sistema todavía no lo ha arrancado. */
    DEFERRED,
}

@Stable
data class SmartScanDetailState(
    val activeScan: SmartScanRunEntity? = null,
    val activePhases: List<SmartScanPhaseEntity> = emptyList(),
    val latestScan: SmartScanRunEntity? = null,
    val searchReady: Boolean = false,
    val personsReady: Boolean = false,
    val waitingFor: SmartScanWaitReason? = null,
)
