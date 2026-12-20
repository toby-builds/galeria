/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.app.presentation.settings.subsettings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dot.gallery.core.Settings
import kotlinx.coroutines.launch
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

    val scope = rememberCoroutineScope()
    val ventana by remember { Settings.SmartFeatures.nightWindow(context) }
        .collectAsStateWithLifecycle(initialValue = 2 to 5)

    SmartScanDetailContent(
        extraTopContent = {
            TarjetaVentanaNocturna(
                desde = ventana.first,
                hasta = ventana.second,
                onCambiar = { nuevoDesde, nuevoHasta ->
                    scope.launch { Settings.SmartFeatures.setNightWindow(context, nuevoDesde, nuevoHasta) }
                },
            )
        },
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

/**
 * La ventana nocturna: a que hora corre la indexacion de la IA. Toby pidio verla en Ajustes para
 * saber cuando trabaja; se ajusta tocando la hora (suma una hora cada toque).
 */
@Composable
private fun TarjetaVentanaNocturna(
    desde: Int,
    hasta: Int,
    onCambiar: (Int, Int) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Ventana nocturna",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "La busqueda inteligente trabaja de noche, con el telefono quieto y " +
                    "cargando, y nunca con la app abierta. Si una noche no termina, sigue la " +
                    "siguiente donde quedo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(modifier = Modifier.padding(top = 12.dp)) {
                HoraChip(
                    etiqueta = "Empieza",
                    hora = desde,
                    onTocar = { onCambiar((desde + 1) % 24, hasta) },
                )
                HoraChip(
                    etiqueta = "Termina",
                    hora = hasta,
                    onTocar = { onCambiar(desde, (hasta + 1) % 24) },
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun HoraChip(
    etiqueta: String,
    hora: Int,
    onTocar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable { onTocar() },
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(
                text = etiqueta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = String.format("%02d:00", hora),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}
