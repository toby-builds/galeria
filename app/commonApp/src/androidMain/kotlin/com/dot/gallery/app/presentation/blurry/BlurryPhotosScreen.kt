/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.app.presentation.blurry

import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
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
@Composable
fun BlurryPhotosScreen(
    paddingValues: PaddingValues,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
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
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                )
            }
            Text(
                text = "Fotos borrosas",
                modifier = Modifier.weight(1f),
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Button(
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
                        text = "No hay fotos movidas.\nSe midieron ${fotos.size} fotos.",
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
                                text = if (movidas.size == 1) "1 foto movida" else "${movidas.size} fotos movidas",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "De ${fotos.size} medidas · el número es la nitidez (bajo 80 = movida)",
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
                                .clickable {
                                    eventHandler.navigate(
                                        Screen.MediaViewScreen.idAndAlbum(media.id, -1L)
                                    )
                                }
                        ) {
                            renderer.RenderImage(
                                modifier = Modifier.fillMaxSize(),
                                model = media.uri,
                                contentScale = ContentScale.Crop,
                                contentDescription = media.label,
                                signature = media,
                            )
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
}
