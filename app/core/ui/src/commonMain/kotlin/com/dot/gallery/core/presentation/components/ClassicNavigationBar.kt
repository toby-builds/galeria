/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.core.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dot.gallery.core.presentation.util.NavigationItem
import com.dot.gallery.core.ui.generated.resources.Res
import com.dot.gallery.core.ui.generated.resources.search
import org.jetbrains.compose.resources.stringResource

const val ClassicNavigationSearchTag = "Classic.NavigationSearch"

/** Alto de la barra, sin contar el inset del gesto de navegacion (especificacion 1.1). */
private val BarHeight = 60.dp

/**
 * Position of the Search item among [itemCount] classic destinations: the middle, so two
 * destinations get it between them. Returns -1 when [showSearch] is false.
 */
fun classicSearchSlot(itemCount: Int, showSearch: Boolean): Int =
    if (showSearch) itemCount.coerceAtLeast(0) / 2 else -1

/**
 * Barra inferior con la forma de la especificacion de diseno (docs/diseno-gemini.md):
 * 60 dp de alto, tres destinos, icono de 24 dp, etiqueta caption2 a 3 dp del icono,
 * separador de medio dp arriba y fondo translucido. No usa la NavigationBar de
 * Material para no arrastrar su indicador en forma de pastilla.
 */
@Composable
fun ClassicNavigationBarContent(
    selectedRoute: String?,
    navigationItems: List<NavigationItem>,
    onClick: (route: String) -> Unit,
    onSearchClick: (() -> Unit)? = null,
) {
    val searchSlot = classicSearchSlot(navigationItems.size, showSearch = onSearchClick != null)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
    ) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outline
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .navigationBarsPadding(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            navigationItems.forEachIndexed { index, item ->
                if (index == searchSlot && onSearchClick != null) {
                    AppleBarItem(
                        label = stringResource(Res.string.search),
                        selected = false,
                        onClick = onSearchClick,
                        modifier = Modifier.testTag(ClassicNavigationSearchTag),
                        icon = { ClassicSearchIcon() }
                    )
                }
                AppleBarItem(
                    label = item.name,
                    selected = item.route == selectedRoute,
                    onClick = { onClick(item.route) },
                    icon = { NavigationItemIcon(item) }
                )
            }
            if (searchSlot == navigationItems.size && onSearchClick != null) {
                AppleBarItem(
                    label = stringResource(Res.string.search),
                    selected = false,
                    onClick = onSearchClick,
                    modifier = Modifier.testTag(ClassicNavigationSearchTag),
                    icon = { ClassicSearchIcon() }
                )
            }
        }
    }
}

@Composable
private fun RowScope.AppleBarItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color: Color = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides color) {
            icon()
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
internal fun ClassicSearchLabel() = Text(
    text = stringResource(Res.string.search),
    fontWeight = FontWeight.Medium,
    style = MaterialTheme.typography.bodyMedium,
)

@Composable
internal fun ClassicSearchIcon() = Icon(
    imageVector = Icons.Outlined.Search,
    // The label already names the item, so the icon stays silent to avoid a double read.
    contentDescription = null,
)
