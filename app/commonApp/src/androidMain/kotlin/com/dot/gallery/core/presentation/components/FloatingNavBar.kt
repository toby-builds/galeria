/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.core.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
 * Barra flotante del inicio, propuesta B (DeepSeek, especificacion del 22 dic 2026):
 * - barra de 64 de alto, radio 28 (pildora), margen lateral de 16 y 16 por debajo
 *   mas el inset de la barra de navegacion
 * - cuatro iconos de 24 sin texto repartidos con SpaceEvenly: casa, albumes,
 *   corazon y lupa
 * - la pestaña activa NO va en cuadro relleno: el icono va en el acento verde y
 *   debajo lleva un punto de 4 del mismo color; las inactivas van al 70% de blanco
 * - sin sombra ni elevacion: la separacion la da el contraste del relleno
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
            .height(64.dp)
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(28.dp)
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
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
    val accent = MaterialTheme.colorScheme.primary
    val idle = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .size(width = 56.dp, height = 52.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (selected) activeIcon else idleIcon,
            contentDescription = description,
            modifier = Modifier.size(24.dp),
            tint = if (selected) accent else idle
        )
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(4.dp)
                .background(
                    color = if (selected) accent else androidx.compose.ui.graphics.Color.Transparent,
                    shape = CircleShape
                )
        )
    }
}
