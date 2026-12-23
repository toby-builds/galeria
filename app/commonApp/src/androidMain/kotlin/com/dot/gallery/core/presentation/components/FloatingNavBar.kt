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
 * Barra flotante calcada de la de Ente. Todo sale de su codigo:
 *
 * mobile/apps/photos/lib/ui/home/home_bottom_nav_bar.dart
 *  - linea 16: homeBottomNavigationBarHeight = 70 (alto de la pildora)
 *  - linea 17: _homeNavButtonPadding = 10 (relleno del boton, EdgeInsets.all)
 *  - linea 18: _homeNavItemSpacing = 22 (separacion entre botones)
 *  - lineas 118-146: SafeArea > AnimatedContainer(height 70) > ListView >
 *    Row(center) > GNav. No hay margen exterior en ningun sitio: la pildora se
 *    centra y mide lo que miden sus botones, y el SafeArea solo deja el hueco
 *    del sistema abajo.
 *  - lineas 199-213: backgroundColor fillLight, padding 10, gap 0,
 *    borderRadius Radii.button (20), tabBorderRadius Radii.md (12),
 *    tabBackgroundColor fillDark, sombra rgba(0,0,0,0.25) offset (0,4) blur 8.75
 *  - lineas 220-232: margen de cada boton: 16 en los extremos, 22 entre ellos,
 *    12 arriba y abajo; icono IconSizes.small (18)
 *
 * mobile/apps/photos/lib/ui/tabs/nav_bar.dart
 *  - GNav: Container sin margen, radio 20, fondo fillLight, la sombra de arriba
 *  - Button (linea 249): padding por defecto 25 pero Ente pasa 10, margin 0 por
 *    defecto y aqui 12/16/22; radio del boton 12. El boton mide 18 + 10 + 10 = 38
 *
 * mobile/packages/ente_components/lib/theme/colors.dart
 *  - lineas 540 y 546: fillLight oscuro rgb(33,33,33) = #212121 opaco
 *    y fillDark oscuro rgb(10,10,10) = #0A0A0A opaco (alfa 1, sin transparencia)
 *  - linea 534: iconColor oscuro rgb(255,255,255) = blanco puro
 *  - linea 533: iconColor claro negro al 75%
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
            .navigationBarsPadding(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .height(70.dp)
                .shadow(
                    elevation = 9.dp,
                    shape = RoundedCornerShape(20.dp),
                    clip = false,
                )
                .background(
                    color = colorPildora,
                    shape = RoundedCornerShape(20.dp),
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavIcon(
                primero = true,
                selected = selected == 0,
                activeIcon = Icons.Filled.Home,
                idleIcon = Icons.Outlined.Home,
                description = "Inicio",
                colorActivo = colorActivo,
                colorIcono = colorIcono,
                onClick = onHome
            )
            NavIcon(
                selected = selected == 1,
                activeIcon = Icons.Filled.PhotoLibrary,
                idleIcon = Icons.Outlined.PhotoLibrary,
                description = "Álbumes",
                colorActivo = colorActivo,
                colorIcono = colorIcono,
                onClick = onAlbums
            )
            NavIcon(
                selected = selected == 2,
                activeIcon = Icons.Filled.Favorite,
                idleIcon = Icons.Outlined.FavoriteBorder,
                description = "Favoritos",
                colorActivo = colorActivo,
                colorIcono = colorIcono,
                onClick = onFavorites
            )
            NavIcon(
                ultimo = true,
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
}

/**
 * Un boton de la barra: caja de 38 (icono 18 mas 10 de relleno por lado), radio
 * 12, margen de 16 en los extremos y 22 entre botones, 12 arriba y abajo.
 */
@Composable
private fun NavIcon(
    selected: Boolean,
    activeIcon: ImageVector,
    idleIcon: ImageVector,
    description: String,
    colorActivo: Color,
    colorIcono: Color,
    onClick: () -> Unit,
    primero: Boolean = false,
    ultimo: Boolean = false,
) {
    Box(
        modifier = Modifier
            .padding(
                start = if (primero) 16.dp else 22.dp,
                end = if (ultimo) 16.dp else 22.dp,
                top = 12.dp,
                bottom = 12.dp,
            )
            .width(38.dp)
            .height(38.dp)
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
