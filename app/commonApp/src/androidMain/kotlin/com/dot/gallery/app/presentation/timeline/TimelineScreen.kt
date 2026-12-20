/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.app.presentation.timeline

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dot.gallery.core.work.WorkSignals
import dev.brewkits.kmpworkmanager.background.domain.TaskState
import com.dot.gallery.core.LocalEventHandler
import com.dot.gallery.core.LocalMediaDistributor
import com.dot.gallery.core.Settings.Misc.rememberGridSize
import com.dot.gallery.core.Settings.Misc.rememberMosaicGridSize
import com.dot.gallery.core.navigate
import com.dot.gallery.core.presentation.components.SelectionSheet
import com.dot.gallery.core.startup.LocalStartupWorkGate
import com.dot.gallery.core.startup.StartupContentEffect
import com.dot.gallery.data.model.MediaMetadataState
import com.dot.gallery.domain.model.MediaState
import com.dot.gallery.domain.model.UriMedia
import com.dot.gallery.feature.timeline.TimelineContent
import com.dot.gallery.feature.timeline.storycards.StoryCardsViewModel
import com.dot.gallery.app.presentation.storycards.components.StoryCardsRow
import com.dot.gallery.app.presentation.main.MainScreenTopBar
import com.dot.gallery.app.presentation.main.pellizcarVista
import com.dot.gallery.generated.resources.nav_timeline
import com.dot.gallery.core.presentation.util.Screen
import com.dot.gallery.core.presentation.util.rememberBottomBarInset
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import com.dot.gallery.core.workers.CAPTURE_TIME_INDEX_PROGRESS
import com.dot.gallery.core.workers.CAPTURE_TIME_INDEX_WORK
import com.dot.gallery.core.workers.CaptureTimeIndexWorker

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
    paddingValues: PaddingValues,
    isScrolling: MutableState<Boolean>,
    mediaState: State<MediaState<UriMedia>>,
    metadataState: State<MediaMetadataState>,
    storyCardsViewModel: StoryCardsViewModel? = null,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
) {
    val eventHandler = LocalEventHandler.current
    val distributor = LocalMediaDistributor.current
    val isRefreshing by distributor.isRefreshing.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val captureTimeWork = remember {
        WorkSignals.observe(CAPTURE_TIME_INDEX_WORK, CaptureTimeIndexWorker.WORKER_NAME)
    }.collectAsStateWithLifecycle(initialValue = null)
    val captureTimeIndexProgress = captureTimeWork.value
        ?.takeIf { it.state is TaskState.Enqueued || it.state is TaskState.Running }
        ?.progress?.getInt(CAPTURE_TIME_INDEX_PROGRESS, 0)

    val startupGate = LocalStartupWorkGate.current
    val filterAlbumsFlow = remember(startupGate, distributor) {
        if (startupGate == null) distributor.albumsFlow
        else flow {
            startupGate.awaitFirstContent()
            emitAll(distributor.albumsFlow)
        }
    }
    val albumsState = filterAlbumsFlow.collectAsStateWithLifecycle(initialValue = com.dot.gallery.domain.model.AlbumState())
    val dateFormats by distributor.dateFormatsFlow.collectAsStateWithLifecycle()
    val timelineSettings by distributor.settingsFlow.collectAsStateWithLifecycle()
    val groupSimilarMedia by distributor.groupSimilarMedia.collectAsStateWithLifecycle()
    val enabledGroupTypes by distributor.enabledGroupTypes.collectAsStateWithLifecycle()

    StartupContentEffect(
        route = Screen.TimelineScreen(),
        ready = !mediaState.value.isLoading
    )
    val storyCards = if (storyCardsViewModel != null) {
        storyCardsViewModel.allCards.collectAsStateWithLifecycle().value
    } else {
        emptyList()
    }

    // La especificacion de diseno (docs/diseno-gemini.md, 1.1) no pone tarjetas encima de
    // la rejilla: la biblioteca empieza en el primer dia. Los recuerdos viven en Colecciones.
    // Lo unico que va arriba es el aviso de la primera pasada de miniaturas.
    val progresoMiniaturas by com.dot.gallery.core.image.ThumbnailStore.progreso
        .collectAsStateWithLifecycle(initialValue = null)
    val progresoActual = progresoMiniaturas
    val aboveGridContent: @Composable (() -> Unit)? = if (progresoActual == null) {
        null
    } else {
        @Composable {
            BannerMiniaturas(hechas = progresoActual.hechas, total = progresoActual.total)
        }
    }

    val refreshScope = rememberCoroutineScope()
    // Vista de la biblioteca: dias, meses o anos (docs/medidas-apple-fotos.md, 5).
    var porMes by com.dot.gallery.core.Settings.Misc.rememberTimelineGroupByMonth()
    var porAnio by com.dot.gallery.core.Settings.Misc.rememberTimelineGroupByYear()
    val lastCellIndex = rememberGridSize()
    val lastMosaicCellIndex = rememberMosaicGridSize()

    // Primera pasada de miniaturas: se generan una vez y quedan en el almacen de la app, asi la
    // rejilla no le pide nada al sistema cada vez que se entra. Arranca unos segundos despues de
    // que la biblioteca se dibuja, para no competir con el primer dibujo.
    androidx.compose.runtime.LaunchedEffect(mediaState.value.media.size) {
        val medios = mediaState.value.media
        if (medios.isEmpty()) return@LaunchedEffect
        kotlinx.coroutines.delay(3000)
        com.dot.gallery.core.image.ThumbnailStore.preparar(
            context = context,
            claves = medios.map { it.getUri().toString() },
        )
    }

    androidx.compose.runtime.LaunchedEffect(mediaState.value.media.size) {
        val n = mediaState.value.media.size
        if (n > 0) com.dot.gallery.diagnostico.Arranque.marca("biblioteca con $n fotos")
    }

    androidx.compose.runtime.LaunchedEffect(porMes, porAnio) {
        com.dot.gallery.diagnostico.Diagnostico.pantalla =
            if (porAnio) "Biblioteca Anos" else if (porMes) "Biblioteca Meses" else "Biblioteca Dias"
        android.util.Log.i(
            "GaleriaVista",
            "vista porMes=$porMes porAnio=$porAnio fotos=${mediaState.value.media.size} " +
                "t=${System.currentTimeMillis()}",
        )
    }

    // La rejilla de Dias se queda compuesta aunque se muestre Meses o Anos: reconstruirla en
    // cada cambio de vista era lo que dejaba el telefono sin aire (miniaturas encimadas y
    // "no responde" al volver a Dias, grabacion de Toby del 19 dic 14:05).
    val enMesesOAnos = porMes || porAnio
    // Mientras Meses o Anos estan encima, la rejilla invisible no recibe fotos nuevas: asi no
    // vuelve a agrupar ni a recomponer nada mientras no se ve. Al volver a Dias se pone al dia.
    val rejillaMedia = androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(mediaState.value)
    }
    androidx.compose.runtime.LaunchedEffect(enMesesOAnos, mediaState.value) {
        if (!enMesesOAnos) rejillaMedia.value = mediaState.value
    }
    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
    androidx.compose.foundation.layout.Box(
        modifier = androidx.compose.ui.Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (enMesesOAnos) 0f else 1f }
            .pointerInput(enMesesOAnos) {
                if (enMesesOAnos) {
                    // Invisible pero compuesta: se traga sus propios toques para que no se abra
                    // una foto que no se esta viendo.
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent().changes.forEach { it.consume() }
                        }
                    }
                }
            }
            .pellizcarVista(onAlejar = { porMes = true }),
    ) {
    androidx.compose.runtime.SideEffect {
        android.util.Log.i("GaleriaVista", "rejilla de dias compuesta t=${System.currentTimeMillis()}")
    }
    TimelineContent(
        paddingValues = paddingValues,
        isScrolling = isScrolling,
        mediaState = rejillaMedia,
        metadataState = metadataState,
        albums = albumsState.value.albums,
        albumsLoaded = !albumsState.value.isLoading,
        dateFormats = dateFormats,
        groupByMonth = timelineSettings?.groupTimelineByMonth == true,
        groupByYear = timelineSettings?.groupTimelineByYear == true,
        groupSimilarMedia = groupSimilarMedia,
        enabledGroupTypes = enabledGroupTypes,
        isRefreshing = isRefreshing,
        onRefresh = { refreshScope.launch { distributor.invalidate() } },
        aboveGridContent = aboveGridContent,
        bottomBarInset = rememberBottomBarInset(paddingValues),
        lastCellIndex = lastCellIndex,
        lastMosaicCellIndex = lastMosaicCellIndex,
        indexProgress = captureTimeIndexProgress,
        scrollToTopRoute = Screen.TimelineScreen.route,
        sharedTransitionScope = sharedTransitionScope,
        animatedContentScope = animatedContentScope,
        onMediaClick = {
            eventHandler.navigate(Screen.MediaViewScreen.idAndAlbum(it.id, -1L))
        },
        onOpenPlace = { place ->
            eventHandler.navigate(
                Screen.LocationTimelineScreen.location(
                    gpsLocationNameCity = place.city,
                    gpsLocationNameCountry = place.country,
                )
            )
        },
        onOpenMonth = { month ->
            eventHandler.navigate(Screen.MonthHighlightsScreen.month(month.key))
        },
        selectionOverlay = { allMedia, selectedMediaList ->
            SelectionSheet(
                modifier = Modifier.align(Alignment.BottomEnd),
                allMedia = allMedia,
                selectedMedia = selectedMediaList
            )
        },
        topBar = { trailingIcon ->
            val vista = when {
                porAnio -> com.dot.gallery.app.presentation.main.VistaBiblioteca.ANIOS
                porMes -> com.dot.gallery.app.presentation.main.VistaBiblioteca.MESES
                else -> com.dot.gallery.app.presentation.main.VistaBiblioteca.DIAS
            }
            com.dot.gallery.app.presentation.main.GaleriaBarraSuperior(
                titulo = org.jetbrains.compose.resources.stringResource(
                    com.dot.gallery.generated.resources.Res.string.nav_timeline,
                ),
                isScrolling = isScrolling.value,
                filtro = trailingIcon,
                debajo = {
                    com.dot.gallery.app.presentation.main.SelectorVista(
                        vista = vista,
                        onVista = { nueva ->
                            porMes = nueva != com.dot.gallery.app.presentation.main.VistaBiblioteca.DIAS
                            porAnio = nueva == com.dot.gallery.app.presentation.main.VistaBiblioteca.ANIOS
                        },
                    )
                },
            )
        },
    )
    }
    if (enMesesOAnos) {
        androidx.compose.foundation.layout.Box(
            modifier = androidx.compose.ui.Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
        val vista = if (porAnio) {
            com.dot.gallery.app.presentation.main.VistaBiblioteca.ANIOS
        } else {
            com.dot.gallery.app.presentation.main.VistaBiblioteca.MESES
        }
        Column(modifier = Modifier.fillMaxSize()) {
            com.dot.gallery.app.presentation.main.GaleriaBarraSuperior(
                titulo = org.jetbrains.compose.resources.stringResource(
                    com.dot.gallery.generated.resources.Res.string.nav_timeline,
                ),
                isScrolling = false,
                debajo = {
                    com.dot.gallery.app.presentation.main.SelectorVista(
                        vista = vista,
                        onVista = { nueva ->
                            porMes = nueva != com.dot.gallery.app.presentation.main.VistaBiblioteca.DIAS
                            porAnio = nueva == com.dot.gallery.app.presentation.main.VistaBiblioteca.ANIOS
                        },
                    )
                },
            )
            com.dot.gallery.app.presentation.main.VistaMesesAnos(
                media = mediaState.value.media,
                porAnio = porAnio,
                modifier = androidx.compose.ui.Modifier.pellizcarVista(
                    onAlejar = { if (!porAnio) porAnio = true },
                    onAcercar = {
                        if (porAnio) porAnio = false else porMes = false
                    },
                ),
                paddingValues = androidx.compose.foundation.layout.PaddingValues(
                    bottom = paddingValues.calculateBottomPadding(),
                ),
                onAbrir = { _, _ ->
                    // Tocar una tarjeta vuelve a la rejilla por dias.
                    porMes = false
                    porAnio = false
                },
            )
        }
        }
    }
    }
}

/**
 * Aviso de la primera pasada de miniaturas, encima de la rejilla: cuantas van y cuantas faltan.
 * Sin esto, la primera vez la rejilla se ve gris y parece que la app no hace nada.
 */
@Composable
private fun BannerMiniaturas(hechas: Int, total: Int) {
    val fraccion = if (total > 0) (hechas.toFloat() / total).coerceIn(0f, 1f) else 0f
    androidx.compose.foundation.layout.Column(
        modifier = androidx.compose.ui.Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        androidx.compose.material3.Text(
            text = "Preparando miniaturas $hechas de $total",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.foundation.layout.Box(
            modifier = androidx.compose.ui.Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .height(3.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth(fraccion)
                    .height(3.dp)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}
