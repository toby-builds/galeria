/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.feature.classifier.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.dot.gallery.core.presentation.components.LocalMediaImageRenderer
import com.dot.gallery.domain.util.getUri

private const val COLUMNS = 3

/**
 * Seccion "Personas" de la busqueda: las personas cuyo nombre coincide con lo
 * que se escribio, cada una con sus fotos. Va aparte de la rejilla y aparte de
 * "Texto en fotos", sin mezclarse con ninguna de las dos.
 */
@Composable
fun PeopleInPhotosSection(
    matches: List<PersonPhotoMatch>,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (matches.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Outlined.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                "Personas",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            val total = matches.sumOf { it.media.size }
            Text(
                if (total == 1) "1 foto" else "$total fotos",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        matches.forEach { person ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        person.personName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Text(
                    if (person.media.size == 1) "1 foto" else "${person.media.size} fotos",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                person.media.take(COLUMNS * 2).chunked(COLUMNS).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                        fila.forEach { media ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable(role = Role.Button) { onOpen(media.id) },
                            ) {
                                LocalMediaImageRenderer.current.RenderImage(
                                    modifier = Modifier.fillMaxSize(),
                                    model = media.getUri().toString(),
                                    contentScale = ContentScale.Crop,
                                    contentDescription = media.label,
                                    signature = media,
                                )
                            }
                        }
                        repeat(COLUMNS - fila.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/**
 * Seccion de parecidos: lo que se parece por nombre o album pero no es una
 * coincidencia de la rejilla principal. Se muestra aparte y con su cuenta, para
 * que se vea que son aproximados y no resultados exactos.
 */
@Composable
fun FuzzyMatchesSection(
    matches: List<com.dot.gallery.domain.model.UriMedia>,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (matches.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Parecidos por nombre",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (matches.size == 1) "1 foto" else "${matches.size} fotos",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            matches.take(COLUMNS * 2).chunked(COLUMNS).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    fila.forEach { media ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable(role = Role.Button) { onOpen(media.id) },
                        ) {
                            LocalMediaImageRenderer.current.RenderImage(
                                modifier = Modifier.fillMaxSize(),
                                model = media.getUri().toString(),
                                contentScale = ContentScale.Crop,
                                contentDescription = media.label,
                                signature = media,
                            )
                        }
                    }
                    repeat(COLUMNS - fila.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}
