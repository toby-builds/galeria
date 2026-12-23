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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.dot.gallery.app.presentation.picker.PickerActivityContract
import com.dot.gallery.core.LocalEventHandler
import com.dot.gallery.core.LocalMediaDistributor
import com.dot.gallery.core.LocalMediaHandler
import com.dot.gallery.core.logging.printError
import com.dot.gallery.core.navigate
import com.dot.gallery.core.presentation.components.FilterOption
import com.dot.gallery.core.presentation.components.FloatingNavBar
import com.dot.gallery.core.presentation.components.OptionItem
import com.dot.gallery.core.presentation.util.Screen
import com.dot.gallery.core.ui.util.rememberActivityResult
import com.dot.gallery.domain.model.Album
import com.dot.gallery.domain.model.AlbumGroupWithAlbums
import com.dot.gallery.domain.model.AlbumSectionWithAlbums
import com.dot.gallery.domain.model.CollectionWithCount
import com.dot.gallery.feature.albums.ui.AlbumThumbnailActions
import com.dot.gallery.feature.albums.ui.EnteAlbumsContent
import com.dot.gallery.feature.albums.ui.collections.CollectionThumbnailModel
import com.dot.gallery.generated.resources.Res
import com.dot.gallery.generated.resources.library
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AlbumsScreen(
    paddingValues: PaddingValues,
    filterOptions: SnapshotStateList<FilterOption>,
    isScrolling: MutableState<Boolean>,
    onAlbumClick: (Album) -> Unit,
    onAlbumLongClick: (Album) -> Unit,
    onMoveAlbumToTrash: (ActivityResultLauncher<IntentSenderRequest>, Album) -> Unit,
    onMoveAlbumsToTrash: ((ActivityResultLauncher<IntentSenderRequest>, List<Album>) -> Unit)? = null,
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
    val navHandler = LocalEventHandler.current
    val distributor = LocalMediaDistributor.current
    val albumsState by distributor.albumsFlow.collectAsState()
    val scope = rememberCoroutineScope()

    var selectedAlbumIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var pendingBulkTrashAlbums by remember { mutableStateOf<List<Album>>(emptyList()) }
    var menuAbierto by remember { mutableStateOf(false) }

    fun toggleSelection(album: Album) {
        selectedAlbumIds = if (album.id in selectedAlbumIds) {
            selectedAlbumIds - album.id
        } else {
            selectedAlbumIds + album.id
        }
    }

    if (pendingBulkTrashAlbums.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { pendingBulkTrashAlbums = emptyList() },
            title = { Text("Mover a la papelera") },
            text = {
                Text(
                    "Se moverán ${pendingBulkTrashAlbums.size} álbumes seleccionados a la papelera."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targets = pendingBulkTrashAlbums
                        pendingBulkTrashAlbums = emptyList()
                        if (onMoveAlbumsToTrash != null) {
                            onMoveAlbumsToTrash(trashResult, targets)
                        } else {
                            targets.forEach { album -> onMoveAlbumToTrash(trashResult, album) }
                        }
                        selectedAlbumIds = emptySet()
                    }
                ) {
                    Text("Mover", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBulkTrashAlbums = emptyList() }) {
                    Text("Cancelar")
                }
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        EnteAlbumsContent(
            paddingValues = paddingValues,
            onAlbumClick = onAlbumClick,
            onAlbumLongClick = onAlbumLongClick,
            selectedAlbumIds = selectedAlbumIds,
            onToggleAlbumSelection = ::toggleSelection,
            onClearSelection = { selectedAlbumIds = emptySet() },
            onDeleteSelectedAlbums = { ids ->
                pendingBulkTrashAlbums = albumsState.albums.filter { it.id in ids }
            },
            headerContent = header,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.library),
                        modifier = Modifier.weight(1f),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(onClick = { navHandler.navigate(Screen.SearchScreen()) }) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Buscar en la galería",
                        )
                    }
                    IconButton(onClick = { navHandler.navigate(Screen.SettingsScreen()) }) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Ajustes",
                        )
                    }
                    Box {
                        IconButton(onClick = { menuAbierto = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Mas",
                            )
                        }
                        DropdownMenu(
                            expanded = menuAbierto,
                            onDismissRequest = { menuAbierto = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Fotos poco nítidas") },
                                leadingIcon = { Icon(Icons.Outlined.BlurOn, null) },
                                onClick = {
                                    menuAbierto = false
                                    navHandler.navigate(Screen.BlurryPhotosScreen())
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Objetos detectados") },
                                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                onClick = {
                                    menuAbierto = false
                                    navHandler.navigate(Screen.DetectedObjectsScreen())
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Papelera") },
                                leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                onClick = {
                                    menuAbierto = false
                                    navHandler.navigate(Screen.TrashedScreen())
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Caja fuerte") },
                                leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                                onClick = {
                                    menuAbierto = false
                                    navHandler.navigate(Screen.VaultScreen())
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Ocultos") },
                                leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                                onClick = {
                                    menuAbierto = false
                                    navHandler.navigate(Screen.IgnoredScreen())
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Duplicados") },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                onClick = {
                                    menuAbierto = false
                                    navHandler.navigate(Screen.DuplicatesScreen())
                                },
                            )
                            menuItems.forEach { opcion ->
                                DropdownMenuItem(
                                    text = { Text(opcion.text) },
                                    onClick = {
                                        menuAbierto = false
                                        opcion.onClick("")
                                    },
                                )
                            }
                        }
                    }
                }
            },
        )
        FloatingNavBar(
            selected = 1,
            onHome = { navHandler.navigate(Screen.TimelineScreen()) },
            onAlbums = { },
            onFavorites = { navHandler.navigate(Screen.FavoriteScreen()) },
            onSearch = { navHandler.navigate(Screen.SearchScreen()) },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

private val collectionThumbnailModel: CollectionThumbnailModel = { thumbnailMediaId ->
    ContentUris.withAppendedId(
        MediaStore.Files.getContentUri("external"),
        thumbnailMediaId,
    )
}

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

