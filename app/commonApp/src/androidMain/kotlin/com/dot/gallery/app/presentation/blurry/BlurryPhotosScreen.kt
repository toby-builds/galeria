/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.app.presentation.blurry

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.dot.gallery.domain.model.MediaState
import com.dot.gallery.domain.model.UriMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Medida de nitidez de una foto: se achica a 1024 px de lado mayor, se pasa a
 * gris y se mira cuanto salta cada pixel respecto a sus vecinos (laplaciano).
 * Una foto nitida salta mucho; una movida o desenfocada apenas cambia.
 *
 * Es la misma medida que la app de iOS (SmartScreen.kt): a 256 px no sirve,
 * porque al achicar tanto se pierde justo el detalle que distingue una foto
 * movida. A 1024 px separa.
 */
private const val ANALYSIS_PX = 1024

/**
 * Por debajo de este numero la foto se considera movida. Es la nitidez dividida
 * por el contraste de la foto, asi el numero sirve para fotos de cualquier tema.
 * En pantalla se muestra multiplicado por 1000: 0,08 se lee como 80.
 */
private const val BLUR_THRESHOLD = 0.08

private suspend fun sharpnessOf(context: Context, uri: Uri): Double? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sample = 1
        while (bounds.outWidth / sample > ANALYSIS_PX || bounds.outHeight / sample > ANALYSIS_PX) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return@runCatching null

        val w = bmp.width
        val h = bmp.height
        if (w < 8 || h < 8) return@runCatching null
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        bmp.recycle()

        val gray = FloatArray(w * h)
        for (i in pixels.indices) {
            val p = pixels[i]
            gray[i] = 0.299f * ((p shr 16) and 0xFF) + 0.587f * ((p shr 8) and 0xFF) + 0.114f * (p and 0xFF)
        }
        var sum = 0.0
        var sumSq = 0.0
        var count = 0
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                val lap = 4f * gray[i] - gray[i - 1] - gray[i + 1] - gray[i - w] - gray[i + w]
                sum += lap
                sumSq += lap.toDouble() * lap
                count++
            }
        }
        if (count == 0) return@runCatching null
        val mean = sum / count
        val lapVar = sumSq / count - mean * mean

        // El salto del laplaciano depende del contraste de la foto: una pared
        // lisa salta poco aunque este nitida. Se divide por el contraste y queda
        // un numero comparable entre fotos distintas.
        var grayMean = 0.0
        for (v in gray) grayMean += v
        grayMean /= gray.size
        var grayVar = 0.0
        for (v in gray) {
            val d = v - grayMean
            grayVar += d * d
        }
        grayVar /= gray.size
        lapVar / maxOf(grayVar, 1e-6)
    }.getOrNull()
}

/**
 * Fotos movidas: revisa las fotos de la galeria con la medida de nitidez y
 * muestra las que quedan por debajo del umbral, con su numero debajo.
 */
@Composable
fun BlurryPhotosScreen(
    paddingValues: PaddingValues,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val distributor = LocalMediaDistributor.current
    val eventHandler = LocalEventHandler.current
    val mediaState by remember { distributor.timelineMediaFlow }
        .collectAsState(initial = MediaState())
    val photos = remember(mediaState.media) {
        mediaState.media.filter { it.mimeType.startsWith("image/") }
    }

    var result by remember(photos) { mutableStateOf<List<Pair<UriMedia, Double>>?>(null) }
    var unreadable by remember(photos) { mutableStateOf(0) }
    var done by remember(photos) { mutableStateOf(0) }

    LaunchedEffect(photos) {
        if (photos.isEmpty()) return@LaunchedEffect
        val found = mutableListOf<Pair<UriMedia, Double>>()
        var i = 0
        var bad = 0
        for (photo in photos) {
            val score = sharpnessOf(context, photo.uri)
            if (score == null) {
                bad++
            } else if (score < BLUR_THRESHOLD) {
                found.add(photo to score)
            }
            i++
            if (i % 4 == 0) {
                done = i
                unreadable = bad
            }
        }
        done = photos.size
        unreadable = bad
        result = found.sortedBy { it.second }
    }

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
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        val list = result
        if (list == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .size(28.dp)
                            .padding(bottom = 4.dp)
                    )
                    Text(
                        text = "Revisando $done de ${photos.size}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                    )
                }
            }
        } else if (list.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No hay fotos movidas.\nSe revisaron ${photos.size} fotos." +
                        if (unreadable > 0) "\n$unreadable no se pudieron leer." else "",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 40.dp)
                )
            }
        } else {
            val shown = list.map { it.first }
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
                modifier = Modifier.fillMaxSize()
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, top = 4.dp, bottom = 8.dp)
                    ) {
                        Text(
                            text = if (list.size == 1) "1 foto movida" else "${list.size} fotos movidas",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "De ${photos.size} revisadas · el número es la nitidez (bajo 80 = movida)" +
                                if (unreadable > 0) " · $unreadable sin leer" else "",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }
                items(items = shown, key = { it.id }) { item ->
                    val index = shown.indexOf(item)
                    val score = list.getOrNull(index)?.second ?: 0.0
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                eventHandler.navigate(
                                    Screen.MediaViewScreen.idAndAlbum(item.id, -1L)
                                )
                            }
                    ) {
                        renderer.RenderImage(
                            modifier = Modifier.fillMaxSize(),
                            model = item.uri,
                            contentScale = ContentScale.Crop,
                            contentDescription = item.label,
                            signature = item,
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
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
