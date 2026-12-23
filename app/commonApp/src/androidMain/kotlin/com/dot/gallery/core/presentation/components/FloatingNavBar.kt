/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.core.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * Barra flotante del inicio, calcada de la de Ente (mobile/apps/photos):
 * - barra de 70 de alto con esquinas muy redondeadas, separada de los bordes
 *   (home_bottom_nav_bar.dart:16, alto de la barra)
 * - cuatro iconos sin texto: casa, álbumes, corazón y lupa
 *   (home_bottom_nav_bar.dart:164-184 y 229, donde el texto va vacío)
 * - el icono activo va sobre un cuadro relleno, como en sus capturas
 */
@Composable
fun FloatingNavBar(
    selected: Int,
    onHome: () -> Unit,
    onAlbums: () -> Unit,
    onFavorites: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Medidas tomadas del codigo de Ente (home_bottom_nav_bar.dart) y confirmadas
    // midiendo su captura: alto de la pildora 70, relleno interior 10, boton de 50,
    // separacion 30 entre botones, margen de 22 a los bordes, radio de pildora 20,
    // radio del boton 12 e icono de 18.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 12.dp)
            .height(70.dp)
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(30.dp, Alignment.CenterHorizontally)
    ) {
        NavIcon(
            selected = selected == 0,
            activeIcon = Icons.Filled.Home,
            idleIcon = Icons.Outlined.Home,
            description = "Inicio",
            onClick = onHome
        )
        NavIcon(
            selected = selected == 1,
            activeIcon = Icons.Filled.PhotoLibrary,
            idleIcon = Icons.Outlined.PhotoLibrary,
            description = "Álbumes",
            onClick = onAlbums
        )
        NavIcon(
            selected = selected == 2,
            activeIcon = Icons.Filled.Favorite,
            idleIcon = Icons.Outlined.FavoriteBorder,
            description = "Favoritos",
            onClick = onFavorites
        )
        NavIcon(
            selected = selected == 3,
            activeIcon = Icons.Filled.Search,
            idleIcon = Icons.Outlined.Search,
            description = "Buscar",
            onClick = onSearch
        )
    }
}

@Composable
private fun NavIcon(
    selected: Boolean,
    activeIcon: ImageVector,
    idleIcon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(50.dp)
            .background(
                color = if (selected) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (selected) activeIcon else idleIcon,
            contentDescription = description,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
