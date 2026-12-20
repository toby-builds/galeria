/*
 * Barra superior de la biblioteca, con la forma de la especificacion de diseno
 * (docs/diseno-gemini.md, 1.1): titulo grande que se encoge al hacer scroll,
 * boton Seleccionar en capsula y menu a la derecha. Nada de logo ni de fila de
 * botones redondos: la especificacion pide una sola barra tranquila.
 */
package com.dot.gallery.app.presentation.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dot.gallery.core.LocalMediaSelector
import com.dot.gallery.core.presentation.components.OptionItem
import com.dot.gallery.app.presentation.timeline.components.TimelineNavActions
import com.dot.gallery.generated.resources.Res
import com.dot.gallery.generated.resources.select
import com.dot.gallery.generated.resources.cancel
import org.jetbrains.compose.resources.stringResource

/**
 * Titulo grande + Seleccionar + menu. [isScrolling] encoge el titulo de 34 sp a
 * 17 sp, como en la especificacion; [filtro] conserva el boton de filtros de
 * ReFra y [menu] el menu de siempre.
 */
@Composable
fun GaleriaBarraSuperior(
    titulo: String,
    isScrolling: Boolean,
    modifier: Modifier = Modifier,
    filtro: (@Composable () -> Unit)? = null,
    menuItems: List<OptionItem> = emptyList(),
    debajo: (@Composable () -> Unit)? = null,
    statusBarInsets: WindowInsets = WindowInsets.statusBars,
) {
    val selector = LocalMediaSelector.current
    val seleccionActiva by selector.isSelectionActive.collectAsStateWithLifecycle()
    // El titulo se encoge en cuanto la rejilla se mueve, con la misma curva suave que el resto.
    // El titulo se encoge de verdad, no a saltos: antes cambiaba de estilo de golpe al pasar
    // de la mitad y se veia raro (y parpadeaba al empezar y parar el desplazamiento).
    val encogido by animateFloatAsState(
        targetValue = if (isScrolling) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "tituloEncogido",
    )
    val tamanoTitulo = (34f + (17f - 34f) * encogido).sp
    val altoTitulo = (42f + (24f - 42f) * encogido).sp
    val estilo = MaterialTheme.typography.displayLarge.copy(
        fontSize = tamanoTitulo,
        lineHeight = altoTitulo,
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(statusBarInsets)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = titulo,
                style = estilo,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Con el titulo grande no cabe nada mas en la fila; al encogerse aparece el filtro.
                AnimatedVisibility(visible = encogido > 0.5f, enter = fadeIn(), exit = fadeOut()) {
                    filtro?.invoke()
                }
                CapsulaAccion(
                    texto = stringResource(
                        if (seleccionActiva) Res.string.cancel else Res.string.select,
                    ),
                    onClick = {
                        if (seleccionActiva) selector.clearSelection() else selector.startSelection()
                    },
                )
                TimelineNavActions(extraItems = menuItems)
            }
        }
        debajo?.let {
            Box(modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)) { it() }
        }
    }
}

@Composable
private fun CapsulaAccion(texto: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(17.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.height(34.dp),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = texto,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}
