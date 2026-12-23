/*
 * SPDX-FileCopyrightText: 2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.feature.albums.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dot.gallery.core.LocalMediaDistributor
import com.dot.gallery.core.presentation.components.LocalMediaImageRenderer
import com.dot.gallery.domain.model.Album
import com.dot.gallery.feature.albums.generated.resources.Res
import com.dot.gallery.feature.albums.generated.resources.item_count
import org.jetbrains.compose.resources.pluralStringResource

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EnteAlbumsContent(
    paddingValues: PaddingValues,
    onAlbumClick: (Album) -> Unit,
    onAlbumLongClick: (Album) -> Unit,
    selectedAlbumIds: Set<Long> = emptySet(),
    onToggleAlbumSelection: (Album) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onDeleteSelectedAlbums: (Set<Long>) -> Unit = {},
    topBar: @Composable () -> Unit = {},
    headerContent: (@Composable () -> Unit)? = null,
) {
    val distributor = LocalMediaDistributor.current
    val albumsState by distributor.albumsFlow.collectAsState()
    val selectionMode = selectedAlbumIds.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        if (selectionMode) {
            SelectionTopBar(
                count = selectedAlbumIds.size,
                onClear = onClearSelection,
                onDelete = { onDeleteSelectedAlbums(selectedAlbumIds) },
            )
        } else {
            topBar()
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
        ) {
            val columns = (
                maxWidth.value / EnteAlbumMaxThumbnailWidth
            ).toInt().coerceAtLeast(EnteAlbumMinColumns)

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = EnteAlbumSidePadding,
                    end = EnteAlbumSidePadding,
                    top = 16.dp,
                    bottom = paddingValues.calculateBottomPadding() + 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(EnteAlbumRowSpacing),
                horizontalArrangement = Arrangement.spacedBy(EnteAlbumColumnSpacing),
            ) {
                if (headerContent != null) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        headerContent()
                    }
                }
                items(
                    items = albumsState.albums,
                    key = { album -> album.id },
                ) { album ->
                    val isSelected = album.id in selectedAlbumIds
                    EnteAlbumTile(
                        album = album,
                        isSelected = isSelected,
                        selectionMode = selectionMode,
                        onClick = {
                            if (selectionMode) onToggleAlbumSelection(album) else onAlbumClick(album)
                        },
                        onLongClick = {
                            onToggleAlbumSelection(album)
                            onAlbumLongClick(album)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionTopBar(
    count: Int,
    onClear: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClear) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cancelar selección",
                )
            }
            Text(
                text = "$count seleccionados",
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Eliminar álbumes seleccionados",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EnteAlbumTile(
    album: Album,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val imageRenderer = LocalMediaImageRenderer.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(EnteAlbumCornerRadius))
                .then(
                    if (isSelected) {
                        Modifier.border(
                            width = 3.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(EnteAlbumCornerRadius),
                        )
                    } else {
                        Modifier
                    }
                ),
        ) {
            imageRenderer.RenderImage(
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                model = album.uri,
                contentDescription = album.label,
                signature = album,
            )

            if (selectionMode || isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(EnteAlbumCoverToTextSpacing))

        Text(
            text = album.label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = pluralStringResource(
                Res.plurals.item_count,
                album.count.toInt(),
                album.count,
            ),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val EnteAlbumMaxThumbnailWidth = 224f
private const val EnteAlbumMinColumns = 3

private val EnteAlbumSidePadding = 8.dp
private val EnteAlbumColumnSpacing = 8.dp
private val EnteAlbumRowSpacing = 24.dp
private val EnteAlbumCoverToTextSpacing = 8.dp
private val EnteAlbumCornerRadius = 20.dp

