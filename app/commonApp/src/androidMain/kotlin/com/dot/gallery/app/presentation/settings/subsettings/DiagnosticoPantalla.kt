/*
 * Diagnostico: lo que la app anota de si misma cuando el telefono se queda sin aire.
 * Sirve para mandar el informe y saber donde se traba, sin cables y sin root.
 */
package com.dot.gallery.app.presentation.settings.subsettings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dot.gallery.core.LocalEventHandler
import com.dot.gallery.core.navigateUp
import com.dot.gallery.diagnostico.Diagnostico

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticoPantalla() {
    val contexto = LocalContext.current
    val eventHandler = LocalEventHandler.current
    var informe by remember { mutableStateOf(Diagnostico.texto(contexto)) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Diagnóstico") },
                navigationIcon = {
                    IconButton(onClick = { eventHandler.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                },
            )
        },
    ) { relleno ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Cuando la app se queda sin aire, anota aquí la hora, la pantalla y lo que estaba " +
                    "haciendo el teléfono en ese momento. Compártelo y con eso se sabe dónde se traba.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = { Diagnostico.compartir(contexto) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Compartir diagnóstico") }
            TextButton(
                onClick = {
                    Diagnostico.vaciar(contexto)
                    informe = ""
                },
            ) { Text("Vaciar") }
            Text(
                text = informe.ifBlank { "Sin bloqueos anotados todavía." },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
