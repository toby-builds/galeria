/*
 * SPDX-FileCopyrightText: 2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.feature.albums.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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

/**
 * Pantalla de Álbumes calcada de Ente (`ui/collections/collection_list_page.dart` y
 * `ui/collections/album/row_item.dart`):
 *
 * - Rejilla con tantas columnas como quepan a 224 dp de ancho, mínimo 3.
 * - 8 dp de margen lateral, 8 dp entre columnas y 24 dp entre filas.
 * - Portada cuadrada con radio 20, y debajo el nombre (14) y el número de elementos (12).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EnteAlbumsContent(
    paddingValues: PaddingValues,
    onAlbumClick: (Album) -> Unit,
    onAlbumLongClick: (Album) -> Unit,
    topBar: @Composable () -> Unit = {},
) {
    val albumsState by LocalMediaDistributor.current.albumsFlow.collectAsState()
    Column(modifier = Modifier.fillMaxSize()) {
        topBar()
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val columns = (maxWidth.value / EnteAlbumMaxThumbnailWidth).toInt()
                .coerceAtLeast(EnteAlbumMinColumns)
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
                items(albumsState.albums, key = { it.id }) { album ->
                    EnteAlbumTile(
                        album = album,
                        onClick = { onAlbumClick(album) },
                        onLongClick = { onAlbumLongClick(album) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EnteAlbumTile(
    album: Album,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        LocalMediaImageRenderer.current.RenderImage(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(EnteAlbumCornerRadius)),
            contentScale = ContentScale.Crop,
            model = album.uri,
            contentDescription = album.label,
            signature = album,
        )
        Spacer(Modifier.height(EnteAlbumCoverToTextSpacing))
        Text(
            text = album.label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = pluralStringResource(Res.plurals.item_count, album.count.toInt(), album.count),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Medidas tomadas del código de Ente. */
private const val EnteAlbumMaxThumbnailWidth = 224f
private const val EnteAlbumMinColumns = 3
private val EnteAlbumSidePadding = 8.dp
private val EnteAlbumColumnSpacing = 8.dp
private val EnteAlbumRowSpacing = 24.dp
private val EnteAlbumCoverToTextSpacing = 8.dp
private val EnteAlbumCornerRadius = 20.dp
