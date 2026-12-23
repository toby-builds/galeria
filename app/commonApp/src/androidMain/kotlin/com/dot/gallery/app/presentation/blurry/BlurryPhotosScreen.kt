/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.app.presentation.blurry

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.provider.MediaStore
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dot.gallery.core.LocalEventHandler
import com.dot.gallery.core.LocalMediaDistributor
import com.dot.gallery.core.navigate
import com.dot.gallery.core.presentation.components.LocalMediaImageRenderer
import com.dot.gallery.core.presentation.util.Screen
import com.dot.gallery.core.smart.BlurSharpness
import com.dot.gallery.core.util.SdkCompat
import com.dot.gallery.data.entity.BlurScoreEntity
import com.dot.gallery.data.entity.SmartScanFeature
import com.dot.gallery.domain.model.MediaState
import com.dot.gallery.injection.ComponentOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Fotos borrosas.
 *
 * Las mide el trabajador de la app (fase BLUR_INDEX del escaneo inteligente),
 * que solo trabaja con el telefono cargando y sin que nadie use la app. Esta
 * pantalla lee lo ya medido y guardado, y ofrece "Analizar ahora" para forzar
 * una pasada sin esperar al cargador: esa pasada se pide como pedido del
 * usuario, que es justo la que salta el requisito de carga.
 *
 * La medida es la misma de la app de iOS (SmartScreen.kt): 1024 px, laplaciano
 * dividido por el contraste de la foto, y por debajo de 0,08 la foto esta
 * movida. El numero se muestra multiplicado por 1000: 80 es el limite.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BlurryPhotosScreen(
    paddingValues: PaddingValues,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    // El aviso solo sale si la app puede notificar: se pide al entrar a esta pantalla, porque el
    // analisis corre en segundo plano y ahi no hay donde pedir el permiso.
    val notificationPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val distributor = LocalMediaDistributor.current
    val eventHandler = LocalEventHandler.current
    val scope = rememberCoroutineScope()

    val component = remember(context) {
        (context.applicationContext as? ComponentOwner)?.component
    }
    val mediaState by remember { distributor.timelineMediaFlow }
        .collectAsState(initial = MediaState())
    val scores by remember(component) {
        component?.database?.getBlurScoreDao()?.observeAll()
            ?: kotlinx.coroutines.flow.flowOf(emptyList<BlurScoreEntity>())
    }.collectAsState(initial = emptyList())

    var pidiendo by remember { mutableStateOf(false) }
    // Seleccion multiple: pulsacion larga para entrar, toque para marcar y desmarcar.
    var seleccion by remember { mutableStateOf(setOf<Long>()) }
    var confirmandoBorrado by remember { mutableStateOf(false) }

    val borrar = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { resultado ->
        if (resultado.resultCode == android.app.Activity.RESULT_OK) {
            val ids = seleccion
            seleccion = emptySet()
            scope.launch(Dispatchers.IO) {
                val dao = component?.database?.getBlurScoreDao()
                ids.forEach { dao?.delete(it) }
            }
        }
        confirmandoBorrado = false
    }

    val byId = remember(mediaState.media) { mediaState.media.associateBy { it.id } }
    val fotos = remember(scores, byId) {
        scores.mapNotNull { fila ->
            byId[fila.mediaId]?.let { media -> media to fila.score }
        }.sortedBy { it.second }
    }
    val movidas = remember(fotos) { fotos.filter { it.second < BlurSharpness.THRESHOLD } }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (seleccion.isEmpty()) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                    )
                }
                Text(
                    text = "Fotos poco nítidas",
                    modifier = Modifier.weight(1f),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                IconButton(onClick = { seleccion = emptySet() }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Salir de la selección",
                    )
                }
                Text(
                    text = if (seleccion.size == 1) "1 seleccionada" else "${seleccion.size} seleccionadas",
                    modifier = Modifier.weight(1f),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = { if (seleccion.isNotEmpty()) confirmandoBorrado = true },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Borrar seleccionadas",
                    )
                }
            }
            if (seleccion.isEmpty()) Button(
                onClick = {
                    if (pidiendo) return@Button
                    val scheduler = component?.smartScanScheduler
                    if (scheduler == null) return@Button
                    pidiendo = true
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                scheduler.manual(SmartScanFeature.BLUR.bit)
                            }
                        }
                        pidiendo = false
                    }
                },
            ) {
                Text(if (pidiendo) "Analizando…" else "Analizar ahora")
            }
        }

        when {
            fotos.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (pidiendo) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier
                                    .size(28.dp)
                                    .padding(bottom = 4.dp)
                            )
                        }
                        Text(
                            text = "Todavía no hay fotos medidas.\nSe miden solas con el teléfono cargando, " +
                                "o toca «Analizar ahora».",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 40.dp),
                        )
                    }
                }
            }

            movidas.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No hay fotos poco nítidas.\nSe midieron ${fotos.size} fotos.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 40.dp),
                    )
                }
            }

            else -> {
                val renderer = LocalMediaImageRenderer.current
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 4.dp,
                        bottom = paddingValues.calculateBottomPadding() + 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 6.dp, top = 4.dp, bottom = 8.dp)
                        ) {
                            Text(
                                text = if (movidas.size == 1) "1 foto poco nítida" else "${movidas.size} fotos poco nítidas",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "De ${fotos.size} medidas · el número es la nitidez (bajo 50 = poco nítida). " +
                                    "Se mide el detalle fino, no el movimiento.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    items(items = movidas, key = { it.first.id }) { fila ->
                        val media = fila.first
                        val score = fila.second
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (seleccion.isNotEmpty()) {
                                            seleccion = if (media.id in seleccion) {
                                                seleccion - media.id
                                            } else {
                                                seleccion + media.id
                                            }
                                        } else {
                                            eventHandler.navigate(
                                                Screen.MediaViewScreen.idAndAlbum(media.id, -1L)
                                            )
                                        }
                                    },
                                    onLongClick = { seleccion = seleccion + media.id },
                                )
                        ) {
                            renderer.RenderImage(
                                modifier = Modifier.fillMaxSize(),
                                model = media.uri,
                                contentScale = ContentScale.Crop,
                                contentDescription = media.label,
                                signature = media,
                            )
                            if (media.id in seleccion) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Seleccionada",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(22.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x99000000))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = (score * 1000).toInt().toString(),
                                    color = Color.White,
                                    fontSize = 9.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmandoBorrado) {
        AlertDialog(
            onDismissRequest = { confirmandoBorrado = false },
            title = {
                Text(
                    if (seleccion.size == 1) "¿Borrar 1 foto?" else "¿Borrar ${seleccion.size} fotos?"
                )
            },
            text = { Text("Se van a borrar de la galería del teléfono. El sistema va a pedir permiso.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uris = fotos.filter { it.first.id in seleccion }.map { it.first.uri }
                        confirmandoBorrado = false
                        if (uris.isEmpty()) return@TextButton
                        if (SdkCompat.supportsMediaStoreRequests) {
                            val sender = MediaStore.createDeleteRequest(
                                context.contentResolver,
                                uris,
                            ).intentSender
                            borrar.launch(
                                IntentSenderRequest.Builder(sender)
                                    .setFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION, 0)
                                    .build()
                            )
                        } else {
                            scope.launch(Dispatchers.IO) {
                                uris.forEach { uri ->
                                    runCatching { context.contentResolver.delete(uri, null, null) }
                                }
                                seleccion = emptySet()
                            }
                        }
                    }
                ) { Text("Borrar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmandoBorrado = false }) { Text("Cancelar") }
            },
        )
    }
}
