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
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Barra flotante de «Lumen» (propuesta C).
 *
 * Diferencias con la de la propuesta A, que es la de Ente:
 * - capsula de 68 dp de alto y esquinas de 24 dp, separada 12 dp del borde;
 * - cada destino lleva su nombre debajo del icono (10 sp, Medium);
 * - el destino activo se marca con un cuadro de 34 dp en acento suave y el
 *   icono en terracota, no con un cuadro blanco.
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
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .height(68.dp)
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
            .width(72.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else androidx.compose.ui.graphics.Color.Transparent,
                    shape = RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) activeIcon else idleIcon,
                contentDescription = description,
                modifier = Modifier.size(21.dp),
                tint = if (selected) accent else idle
            )
        }
        Text(
            text = description,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = if (selected) accent else idle
        )
    }
}
