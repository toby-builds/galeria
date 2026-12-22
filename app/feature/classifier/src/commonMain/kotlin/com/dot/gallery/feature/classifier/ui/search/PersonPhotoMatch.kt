/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.feature.classifier.ui.search

import androidx.compose.runtime.Stable
import com.dot.gallery.domain.model.UriMedia

/**
 * Una persona cuyo nombre coincide con lo que se esta buscando, con sus fotos.
 *
 * Buscar "hija" tiene que encontrar a la hija, no a cualquier foto que lleve
 * esas letras en la ruta. Esta es la pieza que separa esa busqueda de la de
 * texto dentro de las fotos: lo de aqui va en la seccion "Personas" y no se
 * mezcla con la rejilla.
 */
@Stable
data class PersonPhotoMatch(
    val personId: String,
    val personName: String,
    val media: List<UriMedia>,
)
