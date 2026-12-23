/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.core.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.dot.gallery.ui.theme.isDarkTheme

/**
 * Barra flotante calcada de la de Ente.
 *
 * Medidas y colores tomados de su codigo:
 * - mobile/apps/photos/lib/ui/home/home_bottom_nav_bar.dart: alto 70, relleno 10,
 *   icono 18, radio de la pildora 20 y del boton 12, sombra 8.75 al 25%.
 * - mobile/packages/ente_components/lib/theme/colors.dart: pildora fillLight
 *   (#212121 en oscuro, blanco en claro), boton activo fillDark (#0A0A0A en
 *   oscuro, #EAEAEA en claro) e iconos blancos en oscuro.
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
    val oscuro = isDarkTheme()
    val colorPildora = if (oscuro) Color(0xFF212121) else Color(0xFFFFFFFF)
    val colorActivo = if (oscuro) Color(0xFF0A0A0A) else Color(0xFFEAEAEA)
    val colorIcono = if (oscuro) Color(0xFFFFFFFF) else Color(0xBF000000)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 10.dp)
            .height(70.dp)
            .shadow(
                elevation = 9.dp,
                shape = RoundedCornerShape(20.dp),
                clip = false,
            )
            .background(
                color = colorPildora,
                shape = RoundedCornerShape(20.dp),
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavIcon(
            modifier = Modifier.weight(1f),
            selected = selected == 0,
            activeIcon = Icons.Filled.Home,
            idleIcon = Icons.Outlined.Home,
            description = "Inicio",
            colorActivo = colorActivo,
            colorIcono = colorIcono,
            onClick = onHome
        )
        NavIcon(
            modifier = Modifier.weight(1f),
            selected = selected == 1,
            activeIcon = Icons.Filled.PhotoLibrary,
            idleIcon = Icons.Outlined.PhotoLibrary,
            description = "Álbumes",
            colorActivo = colorActivo,
            colorIcono = colorIcono,
            onClick = onAlbums
        )
        NavIcon(
            modifier = Modifier.weight(1f),
            selected = selected == 2,
            activeIcon = Icons.Filled.Favorite,
            idleIcon = Icons.Outlined.FavoriteBorder,
            description = "Favoritos",
            colorActivo = colorActivo,
            colorIcono = colorIcono,
            onClick = onFavorites
        )
        NavIcon(
            modifier = Modifier.weight(1f),
            selected = selected == 3,
            activeIcon = Icons.Filled.Search,
            idleIcon = Icons.Outlined.Search,
            description = "Buscar",
            colorActivo = colorActivo,
            colorIcono = colorIcono,
            onClick = onSearch
        )
    }
}

@Composable
private fun NavIcon(
    modifier: Modifier = Modifier,
    selected: Boolean,
    activeIcon: ImageVector,
    idleIcon: ImageVector,
    description: String,
    colorActivo: Color,
    colorIcono: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxHeight(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) colorActivo else Color.Transparent)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) activeIcon else idleIcon,
                contentDescription = description,
                modifier = Modifier.size(18.dp),
                tint = colorIcono
            )
        }
    }
}
