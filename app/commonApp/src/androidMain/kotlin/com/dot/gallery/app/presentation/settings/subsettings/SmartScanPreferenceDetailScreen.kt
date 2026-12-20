/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.app.presentation.settings.subsettings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dot.gallery.core.ml.ModelGroup
import com.dot.gallery.core.ml.ModelStatus
import com.dot.gallery.feature.settings.ui.SmartScanDetailActions
import com.dot.gallery.feature.settings.ui.SmartScanDetailContent
import com.dot.gallery.feature.settings.ui.SmartScanDetailState
import com.dot.gallery.feature.settings.ui.SmartScanWaitReason
import com.dot.gallery.handover.HandoverConfig
import com.dot.gallery.injection.injectViewModel
import com.dot.gallery.feature.settings.subsettings.SmartFeaturesViewModel

@Composable
fun SmartScanPreferenceDetailScreen(
    viewModel: SmartFeaturesViewModel = injectViewModel { smartFeaturesViewModel }
) {
    val searchStatus by viewModel.activeSearchModelStatus().collectAsStateWithLifecycle()
    val activeFaceModel by viewModel.activeFaceModel.collectAsStateWithLifecycle()
    val faceStatuses = listOf(
        ModelGroup.FACE_DETECT,
        ModelGroup.FACE_RECOGNITION,
        ModelGroup.FACE_RECOGNITION_ACCURATE,
    ).associateWith { group ->
        val status by viewModel.modelStatus(group).collectAsStateWithLifecycle()
        status
    }
    val activeScan by viewModel.activeSmartScan.collectAsStateWithLifecycle()
    val activePhases by viewModel.activeSmartScanPhases.collectAsStateWithLifecycle()
    val latestScan by viewModel.latestSmartScan.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val handoverReady by remember {
        HandoverConfig.configuredFlow(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val soloConCargador by viewModel.scanOnlyWhileCharging.collectAsStateWithLifecycle()
    // Si el trabajo esta activo pero ninguna etapa esta trabajando, la pantalla dice por que
    // espera en vez de "Escaneando".
    val esperandoPor = remember(activeScan, activePhases, soloConCargador) {
        motivoDeEspera(activeScan, activePhases, soloConCargador, context)
    }

    SmartScanDetailContent(
        state = SmartScanDetailState(
            activeScan = activeScan,
            activePhases = activePhases,
            latestScan = latestScan,
            searchReady = searchStatus == ModelStatus.READY || handoverReady,
            personsReady = activeFaceModel.groups.all { faceStatuses[it] == ModelStatus.READY },
            waitingFor = esperandoPor,
        ),
        actions = SmartScanDetailActions(
            onMetadata = viewModel::refreshMetadata,
            onEmbeddings = viewModel::refreshEmbeddings,
            onCategories = viewModel::refreshCategories,
            onPersons = viewModel::refreshPersons,
            onText = viewModel::refreshText,
            onAll = viewModel::refreshAll,
            onFullRefresh = viewModel::fullRefresh,
            onCancel = viewModel::cancelActiveScan,
            onRetry = viewModel::retryLatestScan,
        ),
    )
}


/**
 * Por que el escaneo no avanza: cargador, bateria baja o el sistema aun no lo ha arrancado.
 * Devuelve null cuando de verdad hay una etapa trabajando ahora mismo.
 */
private fun motivoDeEspera(
    run: com.dot.gallery.data.entity.SmartScanRunEntity?,
    phases: List<com.dot.gallery.data.entity.SmartScanPhaseEntity>,
    soloConCargador: Boolean,
    context: android.content.Context,
): SmartScanWaitReason? {
    if (run == null) return null
    val estado = run.status
    if (estado != com.dot.gallery.data.entity.SmartScanStatus.RUNNING &&
        estado != com.dot.gallery.data.entity.SmartScanStatus.QUEUED
    ) {
        return null
    }
    if (phases.any { it.status == com.dot.gallery.data.entity.SmartScanStatus.RUNNING }) return null
    val bateria = estadoDeBateria(context)
    return when {
        soloConCargador && !bateria.enchufado -> SmartScanWaitReason.CHARGER
        bateria.baja -> SmartScanWaitReason.BATTERY
        else -> SmartScanWaitReason.DEFERRED
    }
}

private data class Bateria(val enchufado: Boolean, val baja: Boolean)

private fun estadoDeBateria(context: android.content.Context): Bateria {
    val intent = context.registerReceiver(
        null,
        android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED),
    )
    if (intent == null) return Bateria(enchufado = false, baja = false)
    val status = intent.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1)
    val enchufado = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
        status == android.os.BatteryManager.BATTERY_STATUS_FULL
    val nivel = intent.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
    val escala = intent.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1)
    val porcentaje = if (nivel >= 0 && escala > 0) nivel * 100 / escala else 100
    return Bateria(enchufado = enchufado, baja = porcentaje <= 15)
}
