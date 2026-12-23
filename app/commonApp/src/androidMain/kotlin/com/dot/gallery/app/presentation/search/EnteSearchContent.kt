/*
 * SPDX-FileCopyrightText: 2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.app.presentation.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dot.gallery.core.LocalMediaDistributor
import com.dot.gallery.core.presentation.components.LocalMediaImageRenderer
import com.dot.gallery.data.entity.PersonEntity
import com.dot.gallery.domain.model.UriMedia
import com.dot.gallery.injection.ComponentOwner

@Composable
fun EnteSearchContent(
    paddingValues: PaddingValues,
    onOpenMedia: (UriMedia) -> Unit,
) {
    val context = LocalContext.current
    val component = remember(context) {
        (context.applicationContext as? ComponentOwner)?.component
    }
    val distributor = LocalMediaDistributor.current

    var media by remember { mutableStateOf<List<UriMedia>>(emptyList()) }
    var query by remember { mutableStateOf("") }

    val people by remember(component) {
        component?.database?.getPersonDao()?.observeAll()
            ?: kotlinx.coroutines.flow.flowOf(emptyList<PersonEntity>())
    }.collectAsState(initial = emptyList())

    val clusters by remember(component) {
        component?.database?.getDetectedFaceDao()?.observeClusters()
            ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    LaunchedEffect(distributor) {
        distributor.timelineMediaFlow.collect { state ->
            media = state.media
        }
    }

    val trimmed = query.trim()
    val mediaById = remember(media) { media.associateBy { it.id } }

    val matchingPeopleMedia = remember(trimmed, people, clusters, mediaById) {
        if (trimmed.isEmpty()) emptyList()
        else {
            val matchedPersonIds = people
                .asSequence()
                .filter { person ->
                    !person.hidden &&
                        !person.name.isNullOrBlank() &&
                        person.name!!.contains(trimmed, ignoreCase = true)
                }
                .map { it.id }
                .toSet()
            clusters
                .asSequence()
                .filter { it.personId in matchedPersonIds }
                .mapNotNull { mediaById[it.mediaId] }
                .distinctBy { it.id }
                .toList()
        }
    }

    val matchingTextMedia = remember(trimmed, media) {
        if (trimmed.isEmpty()) media.filter { it.mimeType.startsWith("image/") }
        else media.filter { item ->
            item.label.contains(trimmed, ignoreCase = true) ||
                item.relativePath.contains(trimmed, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = paddingValues.calculateTopPadding()),
    ) {
        EnteSearchField(
            query = query,
            onQueryChange = { query = it },
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (trimmed.isNotEmpty()) {
            EnteSearchSection(
                title = "Personas",
                items = matchingPeopleMedia,
                onOpenMedia = onOpenMedia,
            )

            EnteSearchSection(
                title = "Textos",
                items = matchingTextMedia,
                onOpenMedia = onOpenMedia,
            )
        } else {
            EnteSearchSection(
                title = "Fotos",
                items = media.filter { it.mimeType.startsWith("image/") },
                onOpenMedia = onOpenMedia,
            )
            EnteSearchSection(
                title = "Vídeos",
                items = media.filter { it.mimeType.startsWith("video/") },
                onOpenMedia = onOpenMedia,
            )
            EnteSearchSection(
                title = "Favoritos",
                items = media.filter { it.favorite == 1 },
                onOpenMedia = onOpenMedia,
            )
        }

        Spacer(modifier = Modifier.height(124.dp))
    }
}

@Composable
private fun EnteSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EnteSearchHorizontalPadding),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.size(12.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { innerTextField ->
                    if (query.isEmpty()) {
                        Text(
                            text = "Buscar",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    innerTextField()
                },
            )
        }
    }
}

@Composable
private fun EnteSearchSection(
    title: String,
    items: List<UriMedia>,
    onOpenMedia: (UriMedia) -> Unit,
) {
    if (items.isEmpty()) return

    val imageRenderer = LocalMediaImageRenderer.current

    Column(modifier = Modifier.padding(top = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = EnteSearchHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = EnteSearchHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 8.dp),
        ) {
            items(
                items = items.take(24),
                key = { item -> item.id },
            ) { item ->
                imageRenderer.RenderImage(
                    modifier = Modifier
                        .size(112.dp)
                        .clip(RoundedCornerShape(12.dp))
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

private val EnteSearchHorizontalPadding = 16.dp

