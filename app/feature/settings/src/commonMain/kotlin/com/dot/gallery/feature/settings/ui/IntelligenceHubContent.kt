/*
 * SPDX-FileCopyrightText: 2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.feature.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.dot.gallery.core.Position
import com.dot.gallery.core.SettingsEntity
import com.dot.gallery.core.ml.ModelStatus
import com.dot.gallery.core.presentation.components.GalleryPageTopBar
import com.dot.gallery.core.presentation.components.rememberScrolledUnderTopBar
import com.dot.gallery.core.presentation.util.LocalHazeState
import com.dot.gallery.core.ui.components.SettingsHeaderDescription
import com.dot.gallery.core.ui.components.SettingsItem
import com.dot.gallery.feature.settings.generated.resources.Res
import com.dot.gallery.feature.settings.generated.resources.ai_models_manager
import com.dot.gallery.feature.settings.generated.resources.feature_cutout_title
import com.dot.gallery.feature.settings.generated.resources.feature_faces_title
import com.dot.gallery.feature.settings.generated.resources.feature_search_title
import com.dot.gallery.feature.settings.generated.resources.feature_status_downloading
import com.dot.gallery.feature.settings.generated.resources.feature_status_not_installed
import com.dot.gallery.feature.settings.generated.resources.feature_status_preparing
import com.dot.gallery.feature.settings.generated.resources.feature_status_ready
import com.dot.gallery.feature.settings.generated.resources.feature_status_unavailable
import com.dot.gallery.feature.settings.generated.resources.hub_features
import com.dot.gallery.feature.settings.generated.resources.hub_models_ready
import com.dot.gallery.feature.settings.generated.resources.hub_models_ready_label
import com.dot.gallery.feature.settings.generated.resources.hub_storage_label
import com.dot.gallery.feature.settings.generated.resources.hub_summary_body
import com.dot.gallery.feature.settings.generated.resources.hub_summary_title
import com.dot.gallery.feature.settings.generated.resources.option_blur_summary
import com.dot.gallery.feature.settings.generated.resources.option_blur_title
import dev.chrisbanes.haze.hazeSource
import org.jetbrains.compose.resources.stringResource

@Composable
fun AiModelsManagerContent(
    state: AiModelsManagerState,
    actions: AiModelsManagerActions,
    textRecognition: TextRecognitionState? = null,
) {
    val hazeState = LocalHazeState.current
    val listState = rememberLazyListState()
    Scaffold(
        topBar = {
            GalleryPageTopBar(
                title = stringResource(Res.string.ai_models_manager),
                hazeState = hazeState,
                scrolled = rememberScrolledUnderTopBar(listState),
            )
        }
    ) { padding ->
        val layoutDirection = LocalLayoutDirection.current
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(layoutDirection),
                end = padding.calculateEndPadding(layoutDirection),
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
        ) {
            intelligenceHubItems(state, actions, textRecognition)
        }
    }
}

fun LazyListScope.intelligenceHubItems(
    state: AiModelsManagerState,
    actions: AiModelsManagerActions,
    textRecognition: TextRecognitionState?,
) {
    val features = if (state.canInstallModels) IntelligenceFeature.entries else emptyList()
    val objectsRowCount = 1
    val totalRows = features.size + objectsRowCount + (if (textRecognition != null) 1 else 0)

    if (state.canInstallModels) {
        item(key = "hub_summary") {
            HubSummaryCard(state = state, modifier = Modifier.padding(bottom = 16.dp))
        }
    }
    item(key = "hub_features_label") {
        HubSectionLabel(title = stringResource(Res.string.hub_features))
    }
    features.forEachIndexed { index, feature ->
        item(key = "hub_feature_${feature.name}") {
            FeatureRow(
                feature = feature,
                state = state,
                position = positionOf(index, totalRows),
                onClick = { actions.onOpenFeature(feature) },
            )
        }
    }
    item(key = "hub_feature_objects") {
        SettingsItem(
            item = SettingsEntity.Preference(
                icon = Icons.Outlined.Category,
                title = "Objetos",
                summary = "Agrupa fotos por perros, gatos, comida, carros y más",
                screenPosition = positionOf(features.size, totalRows),
                onClick = actions.onOpenCategories,
            ),
            customTrailingContent = { Chevron() },
        )
    }
    item(key = "hub_feature_blur") {
        SettingsItem(
            item = SettingsEntity.SwitchPreference(
                icon = Icons.Outlined.BlurOn,
                title = stringResource(Res.string.option_blur_title),
                summary = stringResource(Res.string.option_blur_summary),
                isChecked = state.blurIndexEnabled,
                onCheck = actions.onBlurIndexChange,
                screenPosition = positionOf(features.size + 1, totalRows),
            )
        )
    }
    if (textRecognition != null) {
        item(key = "hub_feature_text_recognition") {
            TextRecognitionRow(
                state = textRecognition,
                position = positionOf(totalRows - 1, totalRows),
                onClick = actions.onOpenTextRecognition,
            )
        }
    }
}

internal fun Modifier.hubContentWidth(): Modifier = this
    .fillMaxWidth()
    .wrapContentWidth(Alignment.CenterHorizontally)
    .widthIn(max = 632.dp)
    .fillMaxWidth()
    .padding(horizontal = 16.dp)

@Composable
private fun HubSummaryCard(state: AiModelsManagerState, modifier: Modifier = Modifier) {
    val ready = state.groups.filter { it.status == ModelStatus.READY }
    Column(
        modifier = modifier
            .hubContentWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(Res.string.hub_summary_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = stringResource(Res.string.hub_summary_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HubStat(
                value = stringResource(Res.string.hub_models_ready, ready.size, state.groups.size),
                label = stringResource(Res.string.hub_models_ready_label),
                modifier = Modifier.weight(1f),
            )
            HubStat(
                value = formatBytes(ready.sumOf { it.installedSize }),
                label = stringResource(Res.string.hub_storage_label),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun HubStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun HubSectionLabel(title: String, modifier: Modifier = Modifier, description: String? = null) {
    Column(modifier = modifier.fillMaxWidth()) {
        SettingsItem(item = SettingsEntity.Header(title = title))
        if (description != null) {
            SettingsHeaderDescription(text = description)
        }
    }
}

internal fun IntelligenceFeature.icon(): ImageVector = when (this) {
    IntelligenceFeature.FACE_GROUPING -> Icons.Outlined.Groups
    IntelligenceFeature.SMART_SEARCH -> Icons.Outlined.ImageSearch
    IntelligenceFeature.SUBJECT_CUTOUT -> Icons.Outlined.ContentCut
}

@Composable
internal fun IntelligenceFeature.title(): String = stringResource(
    when (this) {
        IntelligenceFeature.FACE_GROUPING -> Res.string.feature_faces_title
        IntelligenceFeature.SMART_SEARCH -> Res.string.feature_search_title
        IntelligenceFeature.SUBJECT_CUTOUT -> Res.string.feature_cutout_title
    }
)

@Composable
internal fun featureStatusLine(feature: IntelligenceFeature, state: AiModelsManagerState): String {
    val summary = state.summaryOf(feature)
    return when (summary.status) {
        FeatureStatus.READY -> stringResource(Res.string.feature_status_ready, formatBytes(summary.installedBytes))
        FeatureStatus.DOWNLOADING -> stringResource(Res.string.feature_status_downloading, (summary.progress * 100).toInt())
        FeatureStatus.PREPARING -> stringResource(Res.string.feature_status_preparing)
        FeatureStatus.NOT_INSTALLED -> stringResource(Res.string.feature_status_not_installed, formatBytes(summary.missingBytes))
        FeatureStatus.UNAVAILABLE -> stringResource(Res.string.feature_status_unavailable)
    }
}

@Composable
internal fun Chevron() {
    Icon(
        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(12.dp),
    )
}

