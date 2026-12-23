
/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.app.presentation.albums

import android.content.ContentUris
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.unit.Dp
import androidx.core.net.toUri
import com.dot.gallery.app.presentation.main.GaleriaBarraSuperior
import com.dot.gallery.app.presentation.picker.PickerActivityContract
import com.dot.gallery.core.LocalMediaHandler
import com.dot.gallery.core.navigate
import com.dot.gallery.core.presentation.components.FilterOption
import com.dot.gallery.core.presentation.components.OptionItem
import com.dot.gallery.core.presentation.util.Screen
import com.dot.gallery.core.startup.LocalStartupWorkGate
import com.dot.gallery.core.util.SdkCompat
import com.dot.gallery.domain.model.Album
import com.dot.gallery.domain.model.AlbumGroupWithAlbums
import com.dot.gallery.domain.model.AlbumSectionWithAlbums
import com.dot.gallery.domain.model.CollectionWithCount
import com.dot.gallery.feature.albums.ui.AlbumThumbnailActions
import com.dot.gallery.feature.albums.ui.EnteAlbumsContent
import com.dot.gallery.feature.albums.ui.collections.CollectionThumbnailModel
import com.dot.gallery.generated.resources.Res
import com.dot.gallery.core.ui.util.rememberActivityResult
import com.dot.gallery.core.logging.printError
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import com.dot.gallery.generated.resources.library

/**
 * App-side shell for the album grid.
 *
 * EnteAlbumsContent handles the visual album grid.
 * Platform-specific functionality remains in this file.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AlbumsScreen(
    paddingValues: PaddingValues,
    filterOptions: SnapshotStateList<FilterOption>,
    isScrolling: MutableState<Boolean>,
    onAlbumClick: (Album) -> Unit,
    onAlbumLongClick: (Album) -> Unit,
    onMoveAlbumToTrash: (ActivityResultLauncher<IntentSenderRequest>, Album) -> Unit,
    onIgnoreAlbum: (Album) -> Unit,
    onLockAlbum: (Album) -> Unit,
    onGroupClick: (AlbumGroupWithAlbums) -> Unit = {},
    onRenameGroup: (AlbumGroupWithAlbums) -> Unit = {},
    onDeleteGroup: (AlbumGroupWithAlbums) -> Unit = {},
    onEditGroup: (AlbumGroupWithAlbums) -> Unit = {},
    onAddToGroup: ((Album) -> Unit)? = null,
    onAddToCollection: ((Album) -> Unit)? = null,
    onToggleMergeSubfolders: ((Album) -> Unit)? = null,
    onMergeParentSubfolders: ((Album) -> Unit)? = null,
    onToggleMergedSubfolderDisplayMode: ((Album) -> Unit)? = null,
    onCollectionClick: (CollectionWithCount) -> Unit = {},
    onCollectionRename: (CollectionWithCount) -> Unit = {},
    onCollectionDelete: (CollectionWithCount) -> Unit = {},
    onCollectionTogglePin: (CollectionWithCount) -> Unit = {},
    onCollectionEditAlbums: (CollectionWithCount) -> Unit = {},
    onCreateCollection: () -> Unit = {},
    onMoveToSection: ((Album) -> Unit)? = null,
    onToggleSectionExpanded: (AlbumSectionWithAlbums, Boolean) -> Unit = { _, _ -> },
    header: (@Composable () -> Unit)? = null,
    menuItems: List<OptionItem> = emptyList(),
    onContentDrawn: () -> Unit = {},
    minCellWidth: Dp? = null,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
) {
    val trashResult = rememberActivityResult()
    val startupGate = LocalStartupWorkGate.current

    // CompositionLocal is captured here, not inside menu callbacks.
    val navHandler = com.dot.gallery.core.LocalEventHandler.current

    var menuAbierto by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
        EnteAlbumsContent(
            paddingValues = paddingValues,
            onAlbumClick = onAlbumClick,
            onAlbumLongClick = onAlbumLongClick,
            headerContent = header,
            topBar = {
                // Titulo grande de Ente, sin recortar, con el menu de las cuatro
                // pantallas que antes vivian en la barra de arriba.
                androidx.compose.foundation.layout.Row(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp, top = 12.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.Text(
                        text = stringResource(Res.string.library),
                        modifier = androidx.compose.ui.Modifier.weight(1f),
                        fontSize = 28.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        maxLines = 1,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                    )
                    androidx.compose.material3.IconButton(
                        onClick = { navHandler.navigate(Screen.SearchScreen()) }
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Buscar en la galería",
                        )
                    }
                    androidx.compose.material3.IconButton(
                        onClick = { navHandler.navigate(Screen.SettingsScreen()) }
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Ajustes",
                        )
                    }
                    androidx.compose.foundation.layout.Box {
                        androidx.compose.material3.IconButton(onClick = { menuAbierto = true }) {
                            androidx.compose.material3.Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Mas",
                            )
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = menuAbierto,
                            onDismissRequest = { menuAbierto = false },
                        ) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { androidx.compose.material3.Text("Fotos poco nítidas") },
                                leadingIcon = { androidx.compose.material3.Icon(Icons.Outlined.BlurOn, null) },
                                onClick = { menuAbierto = false; navHandler.navigate(Screen.BlurryPhotosScreen()) },
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { androidx.compose.material3.Text("Papelera") },
                                leadingIcon = { androidx.compose.material3.Icon(Icons.Rounded.Delete, null) },
                                onClick = { menuAbierto = false; navHandler.navigate(Screen.TrashedScreen()) },
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { androidx.compose.material3.Text("Caja fuerte") },
                                leadingIcon = { androidx.compose.material3.Icon(Icons.Rounded.Lock, null) },
                                onClick = { menuAbierto = false; navHandler.navigate(Screen.VaultScreen()) },
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { androidx.compose.material3.Text("Ocultos") },
                                leadingIcon = { androidx.compose.material3.Icon(Icons.Rounded.VisibilityOff, null) },
                                onClick = { menuAbierto = false; navHandler.navigate(Screen.IgnoredScreen()) },
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { androidx.compose.material3.Text("Duplicados") },
                                leadingIcon = { androidx.compose.material3.Icon(Icons.Rounded.ContentCopy, null) },
                                onClick = { menuAbierto = false; navHandler.navigate(Screen.DuplicatesScreen()) },
                            )
                            // Las opciones que trae la pantalla que la aloja
                            // (personalizar la biblioteca, etc.).
                            menuItems.forEach { opcion ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { androidx.compose.material3.Text(opcion.text) },
                                    onClick = { menuAbierto = false; opcion.onClick("") },
                                )
                            }
                        }
                    }
                }
            },
        )
        // La misma barra flotante que la vista de fotos, con Albumes activo.
        com.dot.gallery.core.presentation.components.FloatingNavBar(
            selected = 1,
            onHome = { navHandler.navigate(Screen.TimelineScreen()) },
            onAlbums = { },
            onFavorites = { navHandler.navigate(Screen.FavoriteScreen()) },
            onSearch = { navHandler.navigate(Screen.SearchScreen()) },
            modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
        )
    }
}


/**
 * MediaStore files URI model for collection cover thumbnails.
 */
private val collectionThumbnailModel: CollectionThumbnailModel = { thumbnailMediaId ->
    ContentUris.withAppendedId(
        MediaStore.Files.getContentUri("external"),
        thumbnailMediaId,
    )
}

/**
 * App-side AlbumThumbnailActions.
 *
 * Connects the custom album cover flow to MediaHandler
 * and the in-app image picker.
 */
@Composable
internal fun rememberAlbumThumbnailActions(): AlbumThumbnailActions {
    val handler = LocalMediaHandler.current
    val scope = rememberCoroutineScope()

    val pendingThumbnailAlbum = remember {
        mutableStateOf<Album?>(null)
    }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = PickerActivityContract(
            allowMultiple = false,
            mediaType = "image/*",
        ),
    ) { uriList ->
        val album = pendingThumbnailAlbum.value
        pendingThumbnailAlbum.value = null

        scope.launch {
            val newThumbnailUri = uriList
                .map { it.toUri() }
                .firstOrNull()

            if (album != null && newThumbnailUri != null) {
                handler.updateAlbumThumbnail(
                    album.id,
                    newThumbnailUri,
                )
            } else if (album != null) {
                printError(
                    "No thumbnail selected for album: ${album.label}",
                )
            }
        }
    }

    return remember(handler) {
        AlbumThumbnailActions(
            hasThumbnail = { albumId ->
                handler.hasAlbumThumbnail(albumId)
            },
            onPickThumbnail = { album ->
                pendingThumbnailAlbum.value = album
                pickerLauncher.launch(Unit)
            },
            onDeleteThumbnail = { albumId ->
                scope.launch {
                    handler.deleteAlbumThumbnail(albumId)
                }
            },
        )
    }
}
