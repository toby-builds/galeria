/*
 * Meses y Anos de la biblioteca, con la forma de Apple Fotos (docs/medidas-apple-fotos.md, 5):
 * una lista de tarjetas de ancho completo con la portada recortada, el nombre encima y el
 * recuento en una capsula. En Meses cada tarjeta es un mes, agrupadas por ano; en Anos cada
 * tarjeta es un ano.
 */
package com.dot.gallery.app.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.dot.gallery.domain.model.UriMedia
import com.github.panpf.sketch.AsyncImage
import java.text.DateFormatSymbols
import java.util.Calendar

private data class Grupo(
    val anio: Int,
    val mes: Int,          // 0 en la vista de anos
    val elementos: List<UriMedia>,
) {
    val portada: UriMedia? = elementos.firstOrNull()
    val cuenta: Int = elementos.size
}

private fun agrupar(media: List<UriMedia>, porAnio: Boolean): List<Grupo> {
    val calendario = Calendar.getInstance()
    val mapa = LinkedHashMap<Pair<Int, Int>, MutableList<UriMedia>>()
    media.forEach { elemento ->
        calendario.timeInMillis = elemento.timestamp * 1000
        val anio = calendario.get(Calendar.YEAR)
        val mes = if (porAnio) 0 else calendario.get(Calendar.MONTH)
        mapa.getOrPut(anio to mes) { mutableListOf() }.add(elemento)
    }
    return mapa.entries
        .sortedWith(compareByDescending<Map.Entry<Pair<Int, Int>, MutableList<UriMedia>>> { it.key.first }
            .thenByDescending { it.key.second })
        .map { (clave, lista) ->
            Grupo(
                anio = clave.first,
                mes = clave.second,
                elementos = lista.sortedByDescending { it.timestamp },
            )
        }
}

private val Degradado = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.32f),
    0.45f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.55f),
)

@Composable
fun VistaMesesAnos(
    media: List<UriMedia>,
    porAnio: Boolean,
    paddingValues: PaddingValues,
    modifier: Modifier = Modifier,
    onAbrir: (anio: Int, mes: Int) -> Unit,
) {
    // Agrupar la biblioteca entera cuesta, y el flujo de fotos emite muchas veces mientras la
    // app indexa. Se hace fuera del hilo principal, con una espera corta que junta las rafagas,
    // para que el hilo que dibuja no se quede sin aire (bloqueo de Biblioteca > Meses).
    var grupos by remember(porAnio) { mutableStateOf<List<Grupo>>(emptyList()) }
    var calculando by remember(porAnio) { mutableStateOf(true) }
    var tope by remember(porAnio) { mutableStateOf(TOPE_TARJETAS) }
    LaunchedEffect(media, porAnio) {
        calculando = true
        kotlinx.coroutines.delay(120)
        val inicio = System.currentTimeMillis()
        val resultado = withContext(Dispatchers.Default) { agrupar(media, porAnio) }
        android.util.Log.i(
            "GaleriaVista",
            "agrupar porAnio=$porAnio fotos=${media.size} grupos=${resultado.size} " +
                "ms=${System.currentTimeMillis() - inicio}",
        )
        grupos = resultado
        calculando = false
    }
    val nombresMes = remember { DateFormatSymbols().months }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = paddingValues.calculateTopPadding() + 8.dp,
            bottom = paddingValues.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (calculando && grupos.isEmpty()) {
            item(key = "calculando") {
                Text(
                    text = "Preparando los meses…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        }
        items(grupos.take(tope), key = { "${it.anio}-${it.mes}" }) { grupo ->
            Column {
                if (!porAnio) {
                    Text(
                        text = grupo.anio.toString(),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                TarjetaGrupo(
                    grupo = grupo,
                    porAnio = porAnio,
                    nombreMes = if (porAnio) grupo.anio.toString() else nombresMes[grupo.mes].replaceFirstChar { it.uppercase() },
                    onClick = { onAbrir(grupo.anio, grupo.mes) },
                )
            }
        }
        if (grupos.size > tope) {
            item(key = "ver-mas") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Ver más",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { tope += TOPE_TARJETAS }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

/** Cuantas tarjetas se dibujan de entrada; el resto entra con "Ver mas". */
private const val TOPE_TARJETAS = 36

@Composable
private fun TarjetaGrupo(
    grupo: Grupo,
    porAnio: Boolean,
    nombreMes: String,
    onClick: () -> Unit,
) {
    val alto = if (porAnio) 240.dp else 190.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(alto)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick),
    ) {
        grupo.portada?.let { portada ->
            AsyncImage(
                uri = portada.uri.toString(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(modifier = Modifier.fillMaxSize().background(Degradado))
        Text(
            text = nombreMes,
            style = if (porAnio) MaterialTheme.typography.displayLarge else MaterialTheme.typography.headlineSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(if (porAnio) Alignment.BottomStart else Alignment.TopStart)
                .padding(if (porAnio) 20.dp else 16.dp),
        )
        Row(
            modifier = Modifier
                .align(if (porAnio) Alignment.BottomEnd else Alignment.TopEnd)
                .padding(if (porAnio) 20.dp else 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.35f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = grupo.cuenta.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
            )
        }
    }
}
