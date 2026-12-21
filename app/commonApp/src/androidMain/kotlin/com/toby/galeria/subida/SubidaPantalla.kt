/*
 * Pantalla "Subir", dentro de Ajustes de Galeria.
 *
 * Es el unico sitio donde se enciende la subida. Nace apagada: mientras el
 * interruptor este apagado no sale ni una foto del telefono. Aqui se elige a
 * donde van, que carpetas se suben, se ve como va, se sube a mano y se quita
 * del destino lo que ya subio (siempre a la papelera, nunca borrado directo).
 */
package com.toby.galeria.subida

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dot.gallery.core.Settings.Misc.rememberForceTheme
import com.dot.gallery.core.Settings.Misc.rememberIsDarkMode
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
    var soloWifi by remember { mutableStateOf(SubidaPrefs.soloWifi(contexto)) }

    var urlR2 by remember { mutableStateOf(SubidaPrefs.r2Url(contexto)) }
    var usuarioR2 by remember { mutableStateOf(SubidaPrefs.r2Usuario(contexto)) }
    var claveR2 by remember { mutableStateOf(SubidaPrefs.r2Clave(contexto)) }
    var carpetaR2 by remember { mutableStateOf(SubidaPrefs.r2Carpeta(contexto)) }

    var usuarioKoofr by remember { mutableStateOf(SubidaPrefs.koofrUsuario(contexto)) }
    var claveKoofr by remember { mutableStateOf(SubidaPrefs.koofrClave(contexto)) }
    var carpetaKoofr by remember { mutableStateOf(SubidaPrefs.koofrCarpeta(contexto)) }

    var proveedorNube by remember { mutableStateOf(SubidaPrefs.nubeProveedor(contexto)) }
    var urlNube by remember { mutableStateOf(SubidaPrefs.nubeUrl(contexto)) }
    var usuarioNube by remember { mutableStateOf(SubidaPrefs.nubeUsuario(contexto)) }
    var claveNube by remember { mutableStateOf(SubidaPrefs.nubeClave(contexto)) }
    var carpetaNube by remember { mutableStateOf(SubidaPrefs.nubeCarpeta(contexto)) }
    var verNubes by remember { mutableStateOf(false) }
    var bajando by remember { mutableStateOf(false) }
    var avisoBajada by remember { mutableStateOf<String?>(null) }
    var preguntarDatos by remember { mutableStateOf(false) }
    var pendientesDatos by remember { mutableStateOf<MotorDescarga.Pendientes?>(null) }

    var carpetas by remember { mutableStateOf<List<MotorSubida.Carpeta>>(emptyList()) }
    var elegidas by remember { mutableStateOf(SubidaPrefs.carpetas(contexto)) }
    var contadores by remember { mutableStateOf(SubidaEstado.contar(contexto, destino)) }
    var fallos by remember { mutableStateOf(SubidaEstado.fallos(contexto, destino)) }
    var trabajando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var probando by remember { mutableStateOf(false) }
    var confirmarQuitar by remember { mutableStateOf(false) }
    var verTodas by remember { mutableStateOf(false) }

    fun refrescar() {
        contadores = SubidaEstado.contar(contexto, destino)
        fallos = SubidaEstado.fallos(contexto, destino)
    }

    // Al cambiar de destino, lo que se ve es el estado de ese destino: antes el
    // contador, el boton de quitar y el ultimo aviso eran los mismos para todos.
    LaunchedEffect(destino) { refrescar() }

    // Encender arma la alarma (primera pasada en un minuto); apagar la desarma.
    fun cambiarActiva(valor: Boolean) {
        if (valor) {
            // Sin el destino completo no se enciende. Antes se encendia, la subida
            // salia sin credenciales y el servidor contestaba 401: la pantalla decia
            // "no me dejo crear la carpeta" cuando lo que faltaba era conectarlo.
            val destinoReal = destinoElegido(contexto)
            val falta = if (destinoReal == null) "elegir el destino" else destinoReal.falta()
            if (falta != null) {
                aviso = "No la enciendo todavía: falta $falta. Escríbelo aquí abajo y dale a Guardar y probar."
                return
            }
        }
        activa = valor
        SubidaPrefs.activar(contexto, valor)
        // Al encender se fija el punto de partida: "lo nuevo" es lo que llegue desde ahora.
        if (valor && SubidaPrefs.marcaRevision(contexto) == 0L) {
            SubidaPrefs.marcaRevision(contexto, System.currentTimeMillis())
        }
        if (valor) SubidaProgramada.armar(contexto, 60_000L) else SubidaProgramada.desarmar(contexto)
        if (!valor) aviso = null
    }

    fun guardarCredenciales() {
        when (destino) {
            SubidaPrefs.DESTINO_R2 -> {
                SubidaPrefs.r2Url(contexto, urlR2)
                SubidaPrefs.r2Usuario(contexto, usuarioR2)
                SubidaPrefs.r2Clave(contexto, claveR2)
                SubidaPrefs.r2Carpeta(contexto, carpetaR2)
            }
            SubidaPrefs.DESTINO_KOOFR -> {
                SubidaPrefs.koofrUsuario(contexto, usuarioKoofr)
                SubidaPrefs.koofrClave(contexto, claveKoofr)
                SubidaPrefs.koofrCarpeta(contexto, carpetaKoofr)
            }
            SubidaPrefs.DESTINO_NUBE -> {
                SubidaPrefs.nubeProveedor(contexto, proveedorNube)
                SubidaPrefs.nubeUrl(contexto, urlNube)
                SubidaPrefs.nubeUsuario(contexto, usuarioNube)
                SubidaPrefs.nubeClave(contexto, claveNube)
                SubidaPrefs.nubeCarpeta(contexto, carpetaNube)
            }
        }
    }

    // Elige una nube de la lista: llena la dirección sola y deja solo correo y clave.
    fun anadirNube(proveedor: String, urlPorDefecto: String?) {
        verNubes = false
        when (proveedor) {
            SubidaPrefs.NUBE_PCLOUD -> {
                proveedorNube = SubidaPrefs.NUBE_PCLOUD
                urlNube = urlPorDefecto ?: "https://webdav.pcloud.com"
                if (carpetaNube.isBlank()) carpetaNube = "Galeria"
            }
            SubidaPrefs.NUBE_NEXTCLOUD -> {
                proveedorNube = SubidaPrefs.NUBE_NEXTCLOUD
                // No se borra una dirección que Toby escribió: solo la de pCloud.
                if (urlNube.trim() == "https://webdav.pcloud.com") urlNube = ""
                if (carpetaNube.isBlank()) carpetaNube = "Galeria"
            }
            else -> {
                proveedorNube = SubidaPrefs.NUBE_OTRO
                if (urlNube.trim() == "https://webdav.pcloud.com") urlNube = ""
                if (carpetaNube.isBlank()) carpetaNube = "Galeria"
            }
        }
        destino = SubidaPrefs.DESTINO_NUBE
        SubidaPrefs.nubeProveedor(contexto, proveedorNube)
        SubidaPrefs.nubeUrl(contexto, urlNube)
        SubidaPrefs.nubeCarpeta(contexto, carpetaNube)
        SubidaPrefs.elegirDestino(contexto, SubidaPrefs.DESTINO_NUBE)
        aviso = null
    }

    /**
     * Baja del destino lo que falte en el teléfono.
     *
     * Con datos móviles no baja nada sin preguntar: la línea de Toby son 4 GB.
     */
    fun bajarDelDestino(conDatos: Boolean) {
        scope.launch {
            val destinoReal = destinoElegido(contexto)
            if (destinoReal == null) {
                avisoBajada = "Falta elegir el destino."
                return@launch
            }
            // Con datos móviles se pregunta ANTES de tocar la red: ni una petición.
            if (!conDatos && MotorDescarga.enDatosMoviles(contexto)) {
                pendientesDatos = null
                preguntarDatos = true
                return@launch
            }
            bajando = true
            avisoBajada = null
            val faltan = withContext(Dispatchers.IO) { MotorDescarga.pendientes(contexto, destinoReal) }
            if (faltan.error != null) {
                bajando = false
                avisoBajada = faltan.error
                return@launch
            }
            if (faltan.cuantos == 0) {
                bajando = false
                avisoBajada = "No falta nada: el destino y el teléfono tienen lo mismo."
                return@launch
            }
            val resultado = withContext(Dispatchers.IO) {
                MotorDescarga.bajar(contexto, destinoReal, faltan.archivos)
            }
            bajando = false
            avisoBajada = when {
                resultado.bajadas == 0 && resultado.motivo != null -> "No pude bajar: ${resultado.motivo}"
                resultado.fallos > 0 ->
                    "${resultado.bajadas} bajadas, ${resultado.fallos} con fallo. ${resultado.motivo.orEmpty()}".trim()
                else -> "${resultado.bajadas} archivos bajados del destino."
            }
        }
    }

    LaunchedEffect(Unit) {
        refrescar()
        carpetas = withContext(Dispatchers.IO) { MotorSubida.carpetasDelTelefono(contexto) }
    }

    // En la pantalla se ven las carpetas principales; el resto, tras el botón.
    // Las que ya están encendidas se ven siempre, para poder apagarlas.
    val principales = remember(carpetas, elegidas) {
        val ordenadas = carpetas.sortedWith(
            compareByDescending<MotorSubida.Carpeta> { it.cuantas + it.videos }.thenBy { it.nombre }
        )
        (ordenadas.take(6) + ordenadas.filter { it.clave in elegidas }).distinctBy { it.clave }
    }

    if (confirmarQuitar) {
        val cuantas = contadores.subidas
        AlertDialog(
            onDismissRequest = { confirmarQuitar = false },
            title = { Text("Quitar del destino") },
            text = {
                Text(
                    if (cuantas == 0)
                        "La app no tiene ninguna foto anotada como subida, así que no hay nada que quitar."
                    else
                        "Se van a mover $cuantas fotos que la app subió de la carpeta del destino a " +
                            "una papelera con la fecha de hoy. No se borra nada del teléfono y se puede " +
                            "recuperar durante 30 días."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarQuitar = false
                    trabajando = true
                    aviso = null
                    scope.launch {
                        val destinoReal = destinoElegido(contexto)
                        if (destinoReal == null) {
                            trabajando = false
                            aviso = "No hay destino elegido."
                            return@launch
                        }
                        val lista = SubidaEstado.subidas(contexto, destino)
                        var movidas = 0
                        var problemas = 0
                        withContext(Dispatchers.IO) {
                            lista.forEach { foto ->
                                when (destinoReal.quitar(foto.nombre)) {
                                    is ResultadoSubida.Bien -> movidas++
                                    is ResultadoSubida.Fallo -> problemas++
                                }
                            }
                            destinoReal.limpiarPapelera()
                        }
                        trabajando = false
                        aviso = when {
                            movidas == 0 && problemas == 0 ->
                                "No había nada que quitar: la app no tiene ninguna foto subida a este destino."
                            problemas == 0 ->
                                "$movidas movidas a la papelera del destino. Se pueden recuperar 30 días."
                            else ->
                                "$movidas movidas a la papelera y $problemas no se pudieron mover."
                        }
                        refrescar()
                    }
                }) { Text("Quitar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmarQuitar = false }) { Text("Cancelar") }
            },
        )
    }

    if (preguntarDatos) {
        val faltan = pendientesDatos
        AlertDialog(
            onDismissRequest = { preguntarDatos = false },
            title = { Text("Bajar con datos móviles") },
            text = {
                Text(
                    if (faltan == null)
                        "Estás con datos móviles. Bajar gasta de tu línea, que son 4 GB. " +
                            "¿Bajar igual?"
                    else
                        "Faltan ${faltan.cuantos} archivos, unos ${faltan.megas} MB. " +
                            "Con datos móviles gasta de tu línea, que son 4 GB. ¿Bajar igual?"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    preguntarDatos = false
                    bajarDelDestino(conDatos = true)
                }) { Text("Bajar igual") }
            },
            dismissButton = {
                TextButton(onClick = { preguntarDatos = false }) { Text("Mejor con wifi") }
            },
        )
    }

    if (verNubes) {
        AlertDialog(
            onDismissRequest = { verNubes = false },
            title = { Text("Añadir nube") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Solo las que funcionan por WebDAV. Dropbox, Google Drive, OneDrive y Box " +
                            "no lo usan, y necesitarían su propio código.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    nubesDisponibles().forEach { nube ->
                        FilaNube(
                            letra = nube.letra,
                            nombre = nube.nombre,
                            detalle = nube.detalle,
                            disponible = nube.disponible,
                        ) {
                            if (nube.id == SubidaPrefs.DESTINO_KOOFR) {
                                verNubes = false
                                destino = SubidaPrefs.DESTINO_KOOFR
                                SubidaPrefs.elegirDestino(contexto, SubidaPrefs.DESTINO_KOOFR)
                                aviso = null
                            } else {
                                anadirNube(nube.id, nube.urlPorDefecto)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { verNubes = false }) { Text("Cancelar") }
            },
        )
    }

    if (verTodas) {
        AlertDialog(
            onDismissRequest = { verTodas = false },
            title = { Text("Todas las carpetas del teléfono") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    carpetas.forEach { carpeta ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .clickable {
                                    val encender = carpeta.clave !in elegidas
                                    SubidaPrefs.encenderCarpeta(contexto, carpeta.clave, encender)
                                    elegidas = SubidaPrefs.carpetas(contexto)
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(carpeta.nombre, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${carpeta.cuantas} fotos · ${carpeta.videos} videos · ${carpeta.clave}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Switch(
                                checked = carpeta.clave in elegidas,
                                onCheckedChange = { valor ->
                                    SubidaPrefs.encenderCarpeta(contexto, carpeta.clave, valor)
                                    elegidas = SubidaPrefs.carpetas(contexto)
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { verTodas = false }) { Text("Listo") }
            },
        )
    }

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
            item {
                Tarjeta {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { cambiarActiva(!activa) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Subir fotos", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (activa) "Encendida. Cada 15 minutos sube lo que falte."
                                else "Apagada. Nada sale del teléfono hasta que la enciendas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = activa, onCheckedChange = { valor -> cambiarActiva(valor) })
                    }
                    if (activa && destino.isBlank()) {
                        Text(
                            "Falta elegir a dónde van las fotos. Mientras no elijas, no se sube nada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    if (activa && destino.isNotBlank()) {
                        val faltaDestino = destinoElegido(contexto)?.falta()
                        if (faltaDestino != null) {
                            Text(
                                "Falta conectar el destino: falta $faltaDestino. Mientras tanto no se sube nada.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            }

            // Tema de la app: sistema, claro u oscuro. Antes solo se cambiaba en
            // los ajustes de apariencia y Toby no lo encontraba.
            item {
                Tarjeta {
                    Text("Tema de la app", style = MaterialTheme.typography.titleMedium)
                    val forzado = rememberForceTheme()
                    val oscuro = rememberIsDarkMode()
                    val actual = when {
                        !forzado.value -> "sistema"
                        oscuro.value -> "oscuro"
                        else -> "claro"
                    }
                    FilaChips(
                        opciones = listOf(
                            "sistema" to "Sistema",
                            "claro" to "Claro",
                            "oscuro" to "Oscuro",
                        ),
                        seleccionado = actual,
                        onElegir = { valor ->
                            when (valor) {
                                "sistema" -> forzado.value = false
                                "claro" -> {
                                    forzado.value = true
                                    oscuro.value = false
                                }
                                "oscuro" -> {
                                    forzado.value = true
                                    oscuro.value = true
                                }
                            }
                        },
                    )
                    Text(
                        "En Sistema, la app cambia con el teléfono.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            // Destinos: los que funcionan y los que vienen.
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
                        detalle = "Tu servidor, por WebDAV",
                        elegido = destino == SubidaPrefs.DESTINO_R2,
                        disponible = true,
                        onElegir = {
                            destino = SubidaPrefs.DESTINO_R2
                            SubidaPrefs.elegirDestino(contexto, SubidaPrefs.DESTINO_R2)
                        },
                    )
                    FilaDestino(
                        titulo = "Koofr",
                        detalle = "Tu Koofr, por WebDAV",
                        elegido = destino == SubidaPrefs.DESTINO_KOOFR,
                        disponible = true,
                        onElegir = {
                            destino = SubidaPrefs.DESTINO_KOOFR
                            SubidaPrefs.elegirDestino(contexto, SubidaPrefs.DESTINO_KOOFR)
                        },
                    )
                    if (proveedorNube.isNotBlank()) {
                        FilaDestino(
                            titulo = nombreDeNube(proveedorNube),
                            detalle = if (urlNube.isBlank()) "Falta la dirección del servidor"
                            else urlNube,
                            elegido = destino == SubidaPrefs.DESTINO_NUBE,
                            disponible = true,
                            onElegir = {
                                destino = SubidaPrefs.DESTINO_NUBE
                                SubidaPrefs.elegirDestino(contexto, SubidaPrefs.DESTINO_NUBE)
                            },
                        )
                    }
                    OutlinedButton(
                        modifier = Modifier.padding(top = 12.dp),
                        onClick = { verNubes = true },
                    ) { Text("Añadir nube") }
                    FilaDestino(
                        titulo = "Mega",
                        detalle = "Falta conectarlo. Todavía no sube nada.",
                        elegido = false,
                        disponible = false,
                        onElegir = {},
                    )
                    FilaDestino(
                        titulo = "Dropbox",
                        detalle = "Falta conectarlo. Todavía no sube nada.",
                        elegido = false,
                        disponible = false,
                        onElegir = {},
                    )
                }
            }

            if (destino == SubidaPrefs.DESTINO_R2) {
                item {
                    Tarjeta {
                        Text("Tu R2", style = MaterialTheme.typography.titleMedium)
                        Campo(urlR2, { urlR2 = it; SubidaPrefs.r2Url(contexto, it) }, "Dirección del servidor")
                        Campo(usuarioR2, { usuarioR2 = it; SubidaPrefs.r2Usuario(contexto, it) }, "Usuario")
                        CampoSecreto(claveR2, { claveR2 = it; SubidaPrefs.r2Clave(contexto, it) }, "Contraseña")
                        Campo(carpetaR2, { carpetaR2 = it; SubidaPrefs.r2Carpeta(contexto, it) }, "Carpeta en R2 (bucket)")
                        BotonProbar(probando) {
                            guardarCredenciales()
                            probando = true
                            aviso = null
                            scope.launch {
                                val destinoReal = destinoElegido(contexto)
                                val resultado = withContext(Dispatchers.IO) {
                                    destinoReal?.probar() ?: ResultadoPrueba.Fallo("No hay destino")
                                }
                                probando = false
                                aviso = when (resultado) {
                                    is ResultadoPrueba.Bien -> "El destino contestó bien."
                                    is ResultadoPrueba.Fallo -> "No pude entrar: ${resultado.motivo}"
                                }
                                // Al entrar la contraseña, la app mira qué falta y lo baja sola.
                                if (resultado is ResultadoPrueba.Bien) bajarDelDestino(conDatos = false)
                            }
                        }
                    }
                }
            }

            if (destino == SubidaPrefs.DESTINO_KOOFR) {
                item {
                    Tarjeta {
                        Text("Tu Koofr", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "En Koofr: Ajustes > Contraseñas de aplicación, y se usa esa. " +
                                "La dirección ya viene puesta.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Campo(usuarioKoofr, { usuarioKoofr = it; SubidaPrefs.koofrUsuario(contexto, it) }, "Correo de Koofr")
                        if (usuarioKoofr.isNotBlank() && !usuarioKoofr.contains("@")) {
                            Text(
                                "Ese correo no lleva arroba. Koofr pide el correo completo de la cuenta " +
                                    "(por ejemplo, algo@correo.com).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        CampoSecreto(claveKoofr, { claveKoofr = it; SubidaPrefs.koofrClave(contexto, it) }, "Contraseña de aplicación")
                        Campo(carpetaKoofr, { carpetaKoofr = it; SubidaPrefs.koofrCarpeta(contexto, it) }, "Carpeta en Koofr")
                        BotonProbar(probando) {
                            guardarCredenciales()
                            probando = true
                            aviso = null
                            scope.launch {
                                val destinoReal = destinoElegido(contexto)
                                val resultado = withContext(Dispatchers.IO) {
                                    destinoReal?.probar() ?: ResultadoPrueba.Fallo("No hay destino")
                                }
                                probando = false
                                aviso = when (resultado) {
                                    is ResultadoPrueba.Bien -> "El destino contestó bien."
                                    is ResultadoPrueba.Fallo -> "No pude entrar: ${resultado.motivo}"
                                }
                                // Al entrar la contraseña, la app mira qué falta y lo baja sola.
                                if (resultado is ResultadoPrueba.Bien) bajarDelDestino(conDatos = false)
                            }
                        }
                    }
                }
            }

            if (destino == SubidaPrefs.DESTINO_NUBE) {
                item {
                    Tarjeta {
                        Text("Tu ${nombreDeNube(proveedorNube)}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            when (proveedorNube) {
                                SubidaPrefs.NUBE_PCLOUD ->
                                    "En pCloud la dirección ya viene puesta. Si tu cuenta es " +
                                        "europea, cámbiala por https://ewebdav.pcloud.com. La " +
                                        "contraseña es la de tu cuenta; con verificación en dos " +
                                        "pasos, pCloud manda un correo para aprobar el acceso."
                                SubidaPrefs.NUBE_NEXTCLOUD ->
                                    "Pon la dirección de tu servidor (por ejemplo " +
                                        "https://nube.tudominio.com) y tu usuario. La app arma sola " +
                                        "el resto del camino."
                                else ->
                                    "Escribe la dirección WebDAV tal como te la dio el servicio."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Campo(urlNube, { urlNube = it; SubidaPrefs.nubeUrl(contexto, it) }, "Dirección del servidor")
                        Campo(usuarioNube, { usuarioNube = it; SubidaPrefs.nubeUsuario(contexto, it) }, "Correo o usuario")
                        CampoSecreto(claveNube, { claveNube = it; SubidaPrefs.nubeClave(contexto, it) }, "Contraseña")
                        Campo(carpetaNube, { carpetaNube = it; SubidaPrefs.nubeCarpeta(contexto, it) }, "Carpeta en ${nombreDeNube(proveedorNube)}")
                        BotonProbar(probando) {
                            guardarCredenciales()
                            probando = true
                            aviso = null
                            scope.launch {
                                val destinoReal = destinoElegido(contexto)
                                val resultado = withContext(Dispatchers.IO) {
                                    destinoReal?.probar() ?: ResultadoPrueba.Fallo("No hay destino")
                                }
                                probando = false
                                aviso = when (resultado) {
                                    is ResultadoPrueba.Bien -> "El destino contestó bien."
                                    is ResultadoPrueba.Fallo -> "No pude entrar: ${resultado.motivo}"
                                }
                                // Al entrar la contraseña, la app mira qué falta y lo baja sola.
                                if (resultado is ResultadoPrueba.Bien) bajarDelDestino(conDatos = false)
                            }
                        }
                    }
                }
            }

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
                            "Cada foto o video nuevo que llegue a las carpetas encendidas."
                        else "Todo lo que haya en las carpetas encendidas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            item {
                Tarjeta {
                    Text("Carpetas del teléfono", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Estas son las carpetas del teléfono. La carpeta de arriba, en los datos " +
                            "del destino, es la carpeta dentro de R2 o Koofr, no esta.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        if (elegidas.isEmpty()) "Ninguna encendida: no se sube nada hasta que elijas."
                        else "${elegidas.size} encendidas de ${carpetas.size}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (elegidas.isEmpty()) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (carpetas.isEmpty()) {
                        Text(
                            "Todavía no hay carpetas con fotos en el teléfono.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    principales.forEach { carpeta ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .clickable {
                                    val encender = carpeta.clave !in elegidas
                                    SubidaPrefs.encenderCarpeta(contexto, carpeta.clave, encender)
                                    elegidas = SubidaPrefs.carpetas(contexto)
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(carpeta.nombre, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${carpeta.cuantas} fotos · ${carpeta.videos} videos · ${carpeta.clave}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Switch(
                                checked = carpeta.clave in elegidas,
                                onCheckedChange = { valor ->
                                    SubidaPrefs.encenderCarpeta(contexto, carpeta.clave, valor)
                                    elegidas = SubidaPrefs.carpetas(contexto)
                                },
                            )
                        }
                    }
                    if (carpetas.isNotEmpty()) {
                        TextButton(
                            modifier = Modifier.padding(top = 4.dp),
                            onClick = { verTodas = true },
                        ) {
                            Text("Elegir más carpetas (${carpetas.size})")
                        }
                    }
                }
            }

            item {
                Tarjeta {
                    Text("Con qué datos sube", style = MaterialTheme.typography.titleMedium)
                    FilaChips(
                        opciones = listOf(
                            "solo_wifi" to "Solo por wifi",
                            "wifi_datos" to "Wifi y datos",
                        ),
                        seleccionado = if (soloWifi) "solo_wifi" else "wifi_datos",
                        onElegir = { valor ->
                            soloWifi = valor == "solo_wifi"
                            SubidaPrefs.soloWifi(contexto, soloWifi)
                        },
                    )
                    Text(
                        if (soloWifi)
                            "Con datos móviles no sube nada: espera a que vuelva el wifi y sigue " +
                                "solo. Los botones de abajo sí suben cuando los toques."
                        else "Sube cada 15 minutos con wifi o con datos móviles, sin preguntar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            item {
                Tarjeta {
                    Text("Bajar del destino", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Trae del destino lo que no esté en el teléfono. Es lo que se usa al " +
                            "cambiar de teléfono. Con wifi baja sola al entrar la contraseña; con " +
                            "datos móviles pregunta antes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (bajando) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        )
                    }
                    OutlinedButton(
                        enabled = !bajando && destino.isNotBlank(),
                        modifier = Modifier.padding(top = 10.dp),
                        onClick = { bajarDelDestino(conDatos = false) },
                    ) { Text(if (bajando) "Bajando…" else "Bajar ahora") }
                    avisoBajada?.let { texto ->
                        Text(
                            texto,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (texto.startsWith("No pude"))
                                MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }

            item {
                Tarjeta {
                    Text("Cómo va", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${contadores.subidas} subidas · ${contadores.pendientes} pendientes · " +
                            "${contadores.subiendo} subiendo · ${contadores.fallos} con fallo",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    val notaAutomatica = SubidaPrefs.ultimoMotivo(contexto, destino)
                    if (notaAutomatica.isNotBlank()) {
                        Text(
                            "La subida automática dice: $notaAutomatica",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    if (trabajando) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        )
                    }
                    val listo = activa && destino.isNotBlank() && elegidas.isNotEmpty() && !trabajando
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            enabled = listo,
                            onClick = {
                                trabajando = true
                                aviso = null
                                scope.launch {
                                    val resumen = MotorSubida.correr(contexto, todo = false, manual = true)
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
                            enabled = listo,
                            onClick = {
                                trabajando = true
                                aviso = null
                                scope.launch {
                                    val resumen = MotorSubida.correr(contexto, todo = true, manual = true)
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
                    if (contadores.subidas > 0) {
                        OutlinedButton(
                            enabled = !trabajando,
                            modifier = Modifier.padding(top = 8.dp),
                            onClick = { confirmarQuitar = true },
                        ) { Text("Quitar del destino (${contadores.subidas})") }
                    }
                    aviso?.let { texto ->
                        Text(
                            texto,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (texto.startsWith("No pude") || texto.startsWith("Falta"))
                                MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }
            }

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
                                enabled = !trabajando,
                                onClick = {
                                    SubidaEstado.reintentarFallos(contexto, destino)
                                    trabajando = true
                                    aviso = null
                                    scope.launch {
                                        val resumen = MotorSubida.correr(contexto, todo = true, manual = true)
                                        trabajando = false
                                        aviso = resumen.motivo
                                            ?: "${resumen.subidas} subidas, ${resumen.fallos} con fallo."
                                        refrescar()
                                    }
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

/** Una fila de la lista de nubes: la letra de la marca, el nombre y que pide. */
@Composable
private fun FilaNube(
    letra: String,
    nombre: String,
    detalle: String,
    disponible: Boolean = true,
    onElegir: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = disponible, onClick = onElegir)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(letra, style = MaterialTheme.typography.titleMedium)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                nombre,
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
        if (!disponible) {
            Text(
                "Pronto",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Campo(valor: String, onCambio: (String) -> Unit, etiqueta: String) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
}

/**
 * Campo de contrasena. Se puede ver lo que lleva escrito, para que nadie tenga
 * que adivinar si el teclado cambio una letra, y el teclado no pone mayusculas
 * ni corrige: una contrasena de aplicacion con una letra cambiada es un 401.
 */
@Composable
private fun CampoSecreto(valor: String, onCambio: (String) -> Unit, etiqueta: String) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            capitalization = KeyboardCapitalization.None,
        ),
        trailingIcon = {
            TextButton(onClick = { visible = !visible }) {
                Text(if (visible) "Ocultar" else "Ver")
            }
        },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
}

@Composable
private fun BotonProbar(probando: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = !probando,
        modifier = Modifier.padding(top = 12.dp),
    ) { Text(if (probando) "Probando…" else "Guardar y probar") }
}

@Composable
private fun Tarjeta(contenido: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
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
