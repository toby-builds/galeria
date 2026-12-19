/*
 * Conmutador de vista de la biblioteca (especificacion 3.1): Dias, Meses y Anos.
 * Es el paso de "zoom out" de Apple Photos llevado a un control que se puede
 * tocar: al elegir Meses la rejilla se agrupa por mes y al elegir Anos por ano.
 */
package com.dot.gallery.app.presentation.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dot.gallery.generated.resources.Res
import com.dot.gallery.generated.resources.vista_anios
import com.dot.gallery.generated.resources.vista_dias
import com.dot.gallery.generated.resources.vista_meses
import org.jetbrains.compose.resources.stringResource

enum class VistaBiblioteca { DIAS, MESES, ANIOS }

@Composable
fun SelectorVista(
    vista: VistaBiblioteca,
    onVista: (VistaBiblioteca) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val opciones = listOf(
                VistaBiblioteca.ANIOS to stringResource(Res.string.vista_anios),
                VistaBiblioteca.MESES to stringResource(Res.string.vista_meses),
                VistaBiblioteca.DIAS to stringResource(Res.string.vista_dias),
            )
            opciones.forEach { (valor, texto) ->
                val activo = valor == vista
                Surface(
                    onClick = { onVista(valor) },
                    shape = RoundedCornerShape(15.dp),
                    color = if (activo) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.weight(1f).height(30.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = texto,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (activo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
