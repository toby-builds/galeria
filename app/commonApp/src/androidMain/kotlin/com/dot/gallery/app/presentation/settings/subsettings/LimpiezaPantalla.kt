/*
 * Pantalla de la Limpieza, dentro de Ajustes.
 *
 * Es la Limpieza 1.5 metida en la galeria: que carpetas se limpian, cada cuanto,
 * que edad minima, la papelera de 30 dias y el estado de las corridas.
 */
package com.dot.gallery.app.presentation.settings.subsettings

import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.dot.gallery.limpieza.EnPapelera
import com.dot.gallery.limpieza.LimpiezaPrefs
import com.dot.gallery.limpieza.MotorLimpieza
import com.dot.gallery.limpieza.PapeleraLimpieza
import com.dot.gallery.limpieza.VigilanteLimpieza
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LimpiezaPantalla() {
    val contexto = LocalContext.current
    val eventHandler = LocalEventHandler.current
    val scope = rememberCoroutineScope()

    var activa by remember { mutableStateOf(LimpiezaPrefs.activa(contexto)) }
    var incluirVideos by remember { mutableStateOf(LimpiezaPrefs.incluirVideos(contexto)) }
    var avisoCarpeta by remember { mutableStateOf<String?>(null) }
    var intervalo by remember { mutableStateOf(LimpiezaPrefs.intervaloHoras(contexto)) }
    var edad by remember { mutableStateOf(LimpiezaPrefs.edadDias(contexto)) }
    var carpetas by remember { mutableStateOf(LimpiezaPrefs.carpetas(contexto)) }
    var disponibles by remember { mutableStateOf<List<String>>(emptyList()) }
    var papelera by remember { mutableStateOf<List<EnPapelera>>(emptyList()) }
    var ultima by remember { mutableStateOf(LimpiezaPrefs.ultimaCorrida(contexto)) }
    var ultimaCuenta by remember { mutableStateOf(LimpiezaPrefs.ultimaCuenta(contexto)) }
    var ultimoMotivo by remember { mutableStateOf(LimpiezaPrefs.ultimoMotivo(contexto)) }
    var permiso by remember { mutableStateOf(MotorLimpieza.puedeModificar(contexto)) }
    var corriendo by remember { mutableStateOf(false) }

    // Explorador de carpetas del sistema: lo que se elige se guarda como ruta relativa,
    // que es lo que usa el motor ("DCIM/Camera/").
    val selector = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val elegida = rutaDeCarpetaElegida(uri)
        when {
            elegida == null -> avisoCarpeta = "No pude leer esa carpeta. Prueba con otra."
            elegida.second == false -> avisoCarpeta =
                "Esa carpeta está en la tarjeta SD. La limpieza solo mira el almacenamiento del teléfono, así que no la puedo usar."
            else -> {
                val ruta = elegida.first
                carpetas = carpetas + ruta
                LimpiezaPrefs.carpetas(contexto, carpetas)
                avisoCarpeta = null
            }
        }
    }

    fun refrescar() {
        papelera = PapeleraLimpieza.listar(contexto)
        ultima = LimpiezaPrefs.ultimaCorrida(contexto)
        ultimaCuenta = LimpiezaPrefs.ultimaCuenta(contexto)
        ultimoMotivo = LimpiezaPrefs.ultimoMotivo(contexto)
        permiso = MotorLimpieza.puedeModificar(contexto)
    }

    LaunchedEffect(Unit) {
        disponibles = withContext(Dispatchers.IO) { carpetasDelTelefono(contexto) }
        refrescar()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Limpieza") },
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
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Tarjeta {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Limpiar sola", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Mueve a la papelera las fotos viejas de las carpetas que elijas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = activa,
                            onCheckedChange = { valor ->
                                activa = valor
                                LimpiezaPrefs.activar(contexto, valor)
                            },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Incluir vídeos", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Además de las fotos, mueve a la papelera las grabaciones y los vídeos viejos de las carpetas elegidas. Apagado por defecto.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = incluirVideos,
                            onCheckedChange = { valor ->
                                incluirVideos = valor
                                LimpiezaPrefs.incluirVideos(contexto, valor)
                            },
                        )
                    }
                    Text(
                        if (activa) "Limpieza automática: encendida" else "Limpieza automática: apagada",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }

            if (!permiso) {
                item {
                    Tarjeta {
                        Text("Falta un permiso", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Para limpiar sola, Galería necesita el permiso de modificar fotos. " +
                                "Sin eso no toca nada y avisa por la barra.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                try {
                                    contexto.startActivity(
                                        Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                } catch (e: Throwable) {
                                    contexto.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = android.net.Uri.fromParts("package", contexto.packageName, null)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.padding(top = 8.dp),
                        ) { Text("Dar permiso") }
                    }
                }
            }

            item {
                Tarjeta {
                    Text("Cada cuánto", style = MaterialTheme.typography.titleMedium)
                    FilaChips(
                        opciones = listOf(3 to "3 h", 4 to "4 h", 6 to "6 h", 12 to "12 h", 24 to "Cada día"),
                        seleccionado = intervalo,
                        onElegir = { valor ->
                            intervalo = valor
                            LimpiezaPrefs.intervalo(contexto, valor)
                        },
                    )
                    Text(
                        "Qué tan viejas",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    FilaChips(
                        opciones = listOf(7 to "7 días", 30 to "30 días", 60 to "60 días", 90 to "90 días"),
                        seleccionado = edad,
                        onElegir = { valor ->
                            edad = valor
                            LimpiezaPrefs.edad(contexto, valor)
                        },
                    )
                }
            }

            item {
                Tarjeta {
                    Text("Qué carpetas se limpian", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (carpetas.isEmpty()) "Ninguna todavía. Elige al menos una."
                        else "Elegidas: ${carpetas.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val todasLasCarpetas = remember(disponibles, carpetas) {
                        (disponibles + carpetas.toList()).distinct().sorted()
                    }
                    val etiquetas = remember(todasLasCarpetas) { etiquetasDeCarpetas(todasLasCarpetas) }
                    ChipsCarpetas(
                        opciones = todasLasCarpetas,
                        etiquetas = etiquetas,
                        elegidas = carpetas,
                        onAlternar = { ruta ->
                            carpetas = if (ruta in carpetas) carpetas - ruta else carpetas + ruta
                            LimpiezaPrefs.carpetas(contexto, carpetas)
                        },
                    )
                    if (carpetas.isNotEmpty()) {
                        Text(
                            "Elegidas: " + carpetas.sorted().joinToString(", ") { it.trimEnd('/') },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    OutlinedButton(
                        onClick = { selector.launch(null) },
                        modifier = Modifier.padding(top = 10.dp),
                    ) { Text("Elegir otra carpeta…") }
                    avisoCarpeta?.let { aviso ->
                        Text(
                            aviso,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }

            item {
                Tarjeta {
                    Text("Papelera de la limpieza", style = MaterialTheme.typography.titleMedium)
                    val fotosEnPapelera = papelera.count { !it.esVideo }
                    val videosEnPapelera = papelera.count { it.esVideo }
                    val cuentaTexto = buildString {
                        append("$fotosEnPapelera ")
                        append(if (fotosEnPapelera == 1) "foto" else "fotos")
                        if (videosEnPapelera > 0) {
                            append(" y $videosEnPapelera ")
                            append(if (videosEnPapelera == 1) "vídeo" else "vídeos")
                        }
                    }
                    Text(
                        "$cuentaTexto · ${MotorLimpieza.megas(papelera.sumOf { it.bytes })} · " +
                            "se borran solas a los 30 días",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        if (PapeleraLimpieza.fueraDeLaApp(contexto)) {
                            "Está en la carpeta .galeria-papelera del teléfono, fuera de la app: no se pierde si desinstalas Galería."
                        } else {
                            "Está dentro de la app: si desinstalas Galería antes de los 30 días, se pierde. Dale a Galería el permiso de acceso a todos los archivos y pasará a guardarse fuera de la app."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    if (papelera.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                PapeleraLimpieza.vaciar(contexto)
                                refrescar()
                            },
                        ) { Text("Vaciar ahora") }
                    }
                }
            }

            items(papelera.take(20), key = { it.archivo.name }) { entrada ->
                Tarjeta {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(entrada.nombre, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${MotorLimpieza.fecha(entrada.fechaBorrado)} · ${MotorLimpieza.megas(entrada.bytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = {
                                PapeleraLimpieza.restaurar(contexto, entrada)
                                refrescar()
                            },
                        ) { Text("Recuperar") }
                    }
                }
            }

            item {
                Tarjeta {
                    Text("Última corrida", style = MaterialTheme.typography.titleMedium)
                    Text(
                        fraseUltimaCorrida(ultima, ultimaCuenta, ultimoMotivo, LimpiezaPrefs.edadDias(contexto)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        enabled = !corriendo,
                        onClick = {
                            corriendo = true
                            scope.launch {
                                withContext(Dispatchers.IO) { MotorLimpieza.correr(contexto) }
                                refrescar()
                                corriendo = false
                            }
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    ) { Text(if (corriendo) "Limpiando…" else "Probar ahora") }
                }
            }

            item {
                Text(
                    "Todo se hace en este teléfono. La limpieza corre con una alarma del sistema, " +
                        "aunque la app esté cerrada, y avisa por la barra cuando termina o si deja de correr.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilaChips(
    opciones: List<Pair<Int, String>>,
    seleccionado: Int,
    onElegir: (Int) -> Unit,
) {
    // FlowRow y no filas fijas: si no caben, bajan a la linea siguiente en vez de
    // encogerse y partir las etiquetas letra a letra.
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipsCarpetas(
    opciones: List<String>,
    etiquetas: Map<String, String>,
    elegidas: Set<String>,
    onAlternar: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (opciones.isEmpty()) {
            Text(
                "Todavía no hay carpetas con fotos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Los nombres de carpeta pueden ser largos ("WhatsApp Images", "Capturas de
        // pantalla"). Con filas fijas de tres, Compose encogia cada chip y partia el
        // texto letra a letra. Con FlowRow bajan a la linea siguiente, y cada etiqueta
        // se queda en una sola linea con puntos suspensivos si hiciera falta.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            opciones.forEach { ruta ->
                FilterChip(
                    selected = ruta in elegidas,
                    onClick = { onAlternar(ruta) },
                    modifier = Modifier.widthIn(max = 220.dp),
                    label = {
                        Text(
                            etiquetas[ruta] ?: nombreBonito(ruta),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingIcon = if (ruta in elegidas) {
                        {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Quitar ${etiquetas[ruta] ?: nombreBonito(ruta)}",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else null,
                )
            }
        }
    }
}

/**
 * Traduce la carpeta que el usuario elige en el explorador a la ruta relativa que usa el
 * motor. Devuelve null si no se puede leer, y el segundo valor dice si esta en el
 * almacenamiento del telefono (true) o en una tarjeta SD (false).
 */
private fun rutaDeCarpetaElegida(uri: android.net.Uri): Pair<String, Boolean>? = runCatching {
    val documento = DocumentsContract.getTreeDocumentId(uri)
    val volumen = documento.substringBefore(':', "")
    val ruta = documento.substringAfter(':', "").trim('/')
    if (ruta.isEmpty()) return@runCatching null
    // "primary" es la memoria del telefono; cualquier otra cosa es una SD o una unidad USB.
    val enElTelefono = volumen.isEmpty() || volumen.equals("primary", ignoreCase = true)
    ("$ruta/" to enElTelefono)
}.getOrNull()

/** La ultima corrida explicada en una frase, en vez de enseñar el codigo interno. */
private fun fraseUltimaCorrida(ultima: Long, cuenta: Int, motivo: String, edadDias: Int): String {
    if (ultima <= 0L) {
        return if (motivo.isBlank()) {
            "Todavía no ha corrido."
        } else {
            when (motivo) {
                "apagada" -> "No ha corrido: la limpieza automática está apagada. Enciéndela arriba."
                "sin carpetas" -> "No ha corrido: no hay ninguna carpeta elegida."
                "falta permiso" -> "No ha corrido: falta el permiso para modificar fotos."
                else -> "Todavía no ha corrido."
            }
        }
    }
    val cuando = MotorLimpieza.fecha(ultima)
    return when (motivo) {
        "apagada" -> "No corrió el $cuando: la limpieza automática está apagada. Enciéndela arriba."
        "sin carpetas" -> "No corrió el $cuando: no había ninguna carpeta elegida."
        "falta permiso" -> "No corrió el $cuando: faltaba el permiso para modificar fotos."
        "nada que limpiar" -> "Corrió el $cuando y no movió nada: no había nada con más de $edadDias días."
        "error" -> "Corrió el $cuando y no se pudo completar. Vuelve a intentarlo."
        else -> if (cuenta == 0) {
            "Corrió el $cuando y no movió nada."
        } else {
            "Corrió el $cuando y movió $cuenta ${if (cuenta == 1) "elemento" else "elementos"} a la papelera."
        }
    }
}

/**
 * Nombre visible de cada carpeta. Si dos rutas distintas acaban en el mismo nombre corto
 * ("DCIM/" y "DCIM/Camera/" son las dos "Cámara"), se les añade de donde salen para que el
 * usuario pueda distinguirlas: "Cámara (interno)" y "Cámara (DCIM)". Si el nombre no se
 * repite, se queda corto como siempre.
 */
private fun etiquetasDeCarpetas(rutas: List<String>): Map<String, String> {
    val cortos = rutas.associateWith { nombreBonito(it) }
    val repetidos = cortos.values.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
    val resultado = mutableMapOf<String, String>()
    for (ruta in rutas) {
        val corto = cortos.getValue(ruta)
        if (corto !in repetidos) {
            resultado[ruta] = corto
            continue
        }
        val (volumen, resto) = volumenYResto(ruta)
        val padre = resto.split('/').filter { it.isNotBlank() }.dropLast(1).joinToString("/")
        var etiqueta = "$corto (${padre.ifBlank { volumen }})"
        if (resultado.values.any { it == etiqueta }) {
            etiqueta = "$corto (${padre.ifBlank { "raíz" }}, $volumen)"
        }
        resultado[ruta] = etiqueta
    }
    return resultado
}

/** En que almacenamiento vive la ruta ("interno" o "SD") y el camino que queda dentro de el. */
private fun volumenYResto(ruta: String): Pair<String, String> {
    val limpia = ruta.trimEnd('/')
    for (prefijo in listOf("/storage/emulated/0", "/storage/self/primary", "/sdcard")) {
        if (limpia == prefijo) return "interno" to ""
        if (limpia.startsWith("$prefijo/")) return "interno" to limpia.removePrefix("$prefijo/")
    }
    if (limpia.startsWith("/storage/")) {
        val resto = limpia.removePrefix("/storage/")
        val dentro = if (resto.contains('/')) resto.substringAfter('/') else ""
        return "SD" to dentro
    }
    return "interno" to limpia.trim('/')
}

/** Las carpetas que tienen fotos o vídeos en este telefono, con su nombre corto. */
private fun carpetasDelTelefono(contexto: Context): List<String> {
    val rutas = linkedSetOf<String>()
    // Fotos y videos: si solo se miraran las fotos, una carpeta que solo tiene
    // grabaciones de pantalla no aparecería nunca en la lista.
    listOf(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
    ).forEach { coleccion ->
        try {
            contexto.contentResolver.query(
                coleccion,
                arrayOf(MediaStore.MediaColumns.RELATIVE_PATH),
                null,
                null,
                null,
            )?.use { cursor ->
                val indice = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
                while (cursor.moveToNext()) {
                    val ruta = cursor.getString(indice)
                    if (!ruta.isNullOrBlank()) rutas.add(ruta)
                }
            }
        } catch (e: Throwable) {
            android.util.Log.w("Limpieza", "no se pudieron leer las carpetas", e)
        }
    }
    return rutas.sorted()
}

private fun nombreBonito(ruta: String): String {
    val limpia = ruta.trimEnd('/')
    val corto = limpia.substringAfterLast('/')
    return when (corto.lowercase()) {
        "screenshots" -> "Capturas"
        "camera", "dcim" -> "Cámara"
        "screen recordings" -> "Grabaciones"
        "downloads", "download" -> "Descargas"
        "pictures" -> "Imágenes"
        else -> corto.ifBlank { limpia }
    }
}
