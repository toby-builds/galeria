/*
 * Pantalla "Subir", dentro de Ajustes de Galeria.
 *
 * Es el unico sitio donde se enciende la subida. Nace apagada: mientras el
 * interruptor este apagado no sale ni una foto del telefono. Aqui se elige a
 * donde van, que se sube y se ve como va, con el motivo de cada fallo.
 */
package com.toby.galeria.subida

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dot.gallery.core.LocalEventHandler
import com.dot.gallery.core.navigateUp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubidaPantalla() {
    val contexto = LocalContext.current
    val eventHandler = LocalEventHandler.current
    val scope = rememberCoroutineScope()

    var activa by remember { mutableStateOf(SubidaPrefs.activa(contexto)) }
    var destino by remember { mutableStateOf(SubidaPrefs.destino(contexto)) }
    var alcance by remember { mutableStateOf(SubidaPrefs.alcance(contexto)) }

    var urlR2 by remember { mutableStateOf(SubidaPrefs.r2Url(contexto)) }
    var usuarioR2 by remember { mutableStateOf(SubidaPrefs.r2Usuario(contexto)) }
    var claveR2 by remember { mutableStateOf(SubidaPrefs.r2Clave(contexto)) }
    var carpetaR2 by remember { mutableStateOf(SubidaPrefs.r2Carpeta(contexto)) }

    var contadores by remember { mutableStateOf(SubidaEstado.contar(contexto)) }
    var fallos by remember { mutableStateOf(SubidaEstado.fallos(contexto)) }
    var trabajando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var probando by remember { mutableStateOf(false) }

    fun refrescar() {
        contadores = SubidaEstado.contar(contexto)
        fallos = SubidaEstado.fallos(contexto)
    }

    LaunchedEffect(Unit) { refrescar() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Subir") },
                navigationIcon = {
                    IconButton(onClick = { eventHandler.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                },
            )
        },
    ) { relleno ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(relleno),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Interruptor general
            item {
                Tarjeta {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val valor = !activa
                                activa = valor
                                SubidaPrefs.activar(contexto, valor)
                                if (!valor) aviso = null
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Subir fotos", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (activa) "Encendida. Lo nuevo se copia al destino elegido."
                                else "Apagada. Nada sale del teléfono hasta que la enciendas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = activa,
                            onCheckedChange = { valor ->
                                activa = valor
                                SubidaPrefs.activar(contexto, valor)
                                if (!valor) aviso = null
                            },
                        )
                    }
                    if (activa && destino.isBlank()) {
                        Text(
                            "Falta elegir a dónde van las fotos. Mientras no elijas, no se sube nada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }

            // 2. Destino
            item {
                Tarjeta {
                    Text("A dónde van", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Un destino a la vez. Se puede cambiar cuando quieras.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilaDestino(
                        titulo = "Cloudflare R2",
                        detalle = "Tu bucket, por WebDAV",
                        elegido = destino == SubidaPrefs.DESTINO_R2,
                        disponible = true,
                        onElegir = {
                            destino = SubidaPrefs.DESTINO_R2
                            SubidaPrefs.elegirDestino(contexto, SubidaPrefs.DESTINO_R2)
                        },
                    )
                    FilaDestino(
                        titulo = "Mega",
                        detalle = "Falta conectarlo. Todavía no sube nada.",
                        elegido = destino == SubidaPrefs.DESTINO_MEGA,
                        disponible = false,
                        onElegir = {},
                    )
                }
            }

            // 3. Datos del R2
            if (destino == SubidaPrefs.DESTINO_R2) {
                item {
                    Tarjeta {
                        Text("Tu R2", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = urlR2,
                            onValueChange = { urlR2 = it },
                            label = { Text("Dirección del servidor") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                        OutlinedTextField(
                            value = usuarioR2,
                            onValueChange = { usuarioR2 = it },
                            label = { Text("Usuario") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                        OutlinedTextField(
                            value = claveR2,
                            onValueChange = { claveR2 = it },
                            label = { Text("Contraseña") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                        OutlinedTextField(
                            value = carpetaR2,
                            onValueChange = { carpetaR2 = it },
                            label = { Text("Carpeta dentro del bucket") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    SubidaPrefs.r2Url(contexto, urlR2)
                                    SubidaPrefs.r2Usuario(contexto, usuarioR2)
                                    SubidaPrefs.r2Clave(contexto, claveR2)
                                    SubidaPrefs.r2Carpeta(contexto, carpetaR2)
                                    probando = true
                                    aviso = null
                                    scope.launch {
                                        val destinoReal = DestinoWebDav(
                                            url = urlR2,
                                            usuario = usuarioR2,
                                            clave = claveR2,
                                            carpeta = carpetaR2,
                                        )
                                        val resultado = withContext(Dispatchers.IO) { destinoReal.probar() }
                                        probando = false
                                        aviso = when (resultado) {
                                            is ResultadoPrueba.Bien -> "El destino contestó bien."
                                            is ResultadoPrueba.Fallo -> "No pude entrar: ${resultado.motivo}"
                                        }
                                    }
                                },
                                enabled = !probando,
                            ) { Text(if (probando) "Probando…" else "Guardar y probar") }
                        }
                    }
                }
            }

            // 4. Qué se sube
            item {
                Tarjeta {
                    Text("Qué se sube", style = MaterialTheme.typography.titleMedium)
                    FilaChips(
                        opciones = listOf(
                            SubidaPrefs.ALCANCE_NUEVOS to "Solo lo nuevo",
                            SubidaPrefs.ALCANCE_TODO to "Todo",
                        ),
                        seleccionado = alcance,
                        onElegir = { valor ->
                            alcance = valor
                            SubidaPrefs.elegirAlcance(contexto, valor)
                        },
                    )
                    Text(
                        if (alcance == SubidaPrefs.ALCANCE_NUEVOS)
                            "Desde que la enciendas, cada foto nueva que llegue a la galería."
                        else "Todo lo que hay en la galería del teléfono.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            // 5. Estado y acciones
            item {
                Tarjeta {
                    Text("Cómo va", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${contadores.subidas} subidas · ${contadores.pendientes} pendientes · " +
                            "${contadores.subiendo} subiendo · ${contadores.fallos} con fallo",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    if (trabajando) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            enabled = activa && destino.isNotBlank() && !trabajando,
                            onClick = {
                                trabajando = true
                                aviso = null
                                scope.launch {
                                    val resumen = MotorSubida.correr(contexto, todo = false)
                                    trabajando = false
                                    aviso = when {
                                        resumen.motivo != null -> resumen.motivo
                                        resumen.subidas == 0 && resumen.fallos == 0 -> "No había nada nuevo."
                                        else -> "${resumen.subidas} subidas, ${resumen.fallos} con fallo."
                                    }
                                    refrescar()
                                }
                            },
                        ) { Text("Subir ahora") }
                        OutlinedButton(
                            enabled = activa && destino.isNotBlank() && !trabajando,
                            onClick = {
                                trabajando = true
                                aviso = null
                                scope.launch {
                                    val resumen = MotorSubida.correr(contexto, todo = true)
                                    trabajando = false
                                    aviso = when {
                                        resumen.motivo != null -> resumen.motivo
                                        resumen.subidas == 0 && resumen.fallos == 0 -> "Ya estaba todo arriba."
                                        else -> "${resumen.subidas} subidas, ${resumen.fallos} con fallo."
                                    }
                                    refrescar()
                                }
                            },
                        ) { Text("Subir todo") }
                    }
                    aviso?.let { texto ->
                        Text(
                            texto,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }
            }

            // 6. Fallos con su motivo
            if (fallos.isNotEmpty()) {
                item {
                    Tarjeta {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("No pudieron subir", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(
                                onClick = {
                                    SubidaEstado.reintentarFallos(contexto)
                                    refrescar()
                                    aviso = "Quedaron en cola para el próximo intento."
                                },
                            ) { Text("Reintentar") }
                        }
                    }
                }
                items(fallos) { fallo ->
                    Tarjeta {
                        Text(
                            fallo.nombre,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            fallo.motivo ?: "Sin motivo registrado",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Tarjeta(contenido: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { contenido() }
}

@Composable
private fun FilaDestino(
    titulo: String,
    detalle: String,
    elegido: Boolean,
    disponible: Boolean,
    onElegir: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                titulo,
                style = MaterialTheme.typography.bodyLarge,
                color = if (disponible) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                detalle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (disponible) {
            FilterChip(
                selected = elegido,
                onClick = onElegir,
                label = { Text(if (elegido) "Elegido" else "Elegir") },
            )
        } else {
            Text(
                "Pronto",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilaChips(
    opciones: List<Pair<String, String>>,
    seleccionado: String,
    onElegir: (String) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        opciones.forEach { (valor, etiqueta) ->
            FilterChip(
                selected = valor == seleccionado,
                onClick = { onElegir(valor) },
                label = { Text(etiqueta, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}
