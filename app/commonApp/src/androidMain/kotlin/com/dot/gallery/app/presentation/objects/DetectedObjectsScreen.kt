/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.app.presentation.objects

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dot.gallery.core.LocalMediaDistributor
import com.dot.gallery.core.presentation.components.LocalMediaImageRenderer
import com.dot.gallery.data.dao.ObjectLabelSummary
import com.dot.gallery.domain.model.UriMedia
import com.dot.gallery.injection.ComponentOwner
import kotlinx.coroutines.flow.flowOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetectedObjectsScreen(
    paddingValues: PaddingValues,
    onNavigateBack: () -> Unit,
    onOpenMedia: (UriMedia) -> Unit,
) {
    val context = LocalContext.current
    val component = remember(context) {
        (context.applicationContext as? ComponentOwner)?.component
    }
    val distributor = LocalMediaDistributor.current
    val mediaState by distributor.timelineMediaFlow.collectAsState(initial = com.dot.gallery.domain.model.MediaState(isLoading = true))
    val mediaById = remember(mediaState.media) { mediaState.media.associateBy { it.id } }

    var selectedLabel by remember { mutableStateOf<String?>(null) }

    val summaries by remember(component) {
        component?.database?.getDetectedObjectDao()?.observeLabelSummaries()
            ?: flowOf(emptyList<ObjectLabelSummary>())
    }.collectAsState(initial = emptyList())

    val labelMediaIds by remember(component, selectedLabel) {
        val label = selectedLabel
        if (label == null || component == null) flowOf(emptyList<Long>())
        else component.database.getDetectedObjectDao().observeMediaIdsForLabel(label)
    }.collectAsState(initial = emptyList())

    val imageRenderer = LocalMediaImageRenderer.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selectedLabel ?: "Objetos detectados") },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (selectedLabel != null) selectedLabel = null else onNavigateBack()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        val activeLabel = selectedLabel
        if (activeLabel == null) {
            if (summaries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Aún no hay objetos indexados",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = paddingValues.calculateBottomPadding() + 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(summaries, key = { it.label }) { summary ->
                        val cover = mediaById[summary.coverMediaId]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedLabel = summary.label },
                        ) {
                            if (cover != null) {
                                imageRenderer.RenderImage(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(16.dp)),
                                    contentScale = ContentScale.Crop,
                                    model = cover.uri,
                                    contentDescription = summary.label,
                                    signature = cover,
                                )
                            }
                            Text(
                                text = summary.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            Text(
                                text = "${summary.photoCount} fotos",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else {
            val items = remember(labelMediaIds, mediaById) {
                labelMediaIds.mapNotNull { mediaById[it] }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(
                    start = 4.dp,
                    end = 4.dp,
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = paddingValues.calculateBottomPadding() + 24.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items, key = { it.id }) { item ->
                    imageRenderer.RenderImage(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clickable { onOpenMedia(item) },
                        contentScale = ContentScale.Crop,
                        model = item.uri,
                        contentDescription = item.label,
                        signature = item,
                    )
                }
            }
        }
    }
}

