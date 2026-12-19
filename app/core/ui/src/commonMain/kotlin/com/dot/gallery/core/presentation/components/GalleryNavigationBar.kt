/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.core.presentation.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPaddingScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.dot.gallery.core.presentation.util.LocalHazeState
import com.dot.gallery.core.presentation.util.NavigationItem
import com.dot.gallery.core.presentation.util.hazeEffectScaled
import com.dot.gallery.core.presentation.util.sharedSearchBounds
import com.dot.gallery.core.ui.settings.rememberPreference
import com.dot.gallery.core.ui.util.supportsBlur
import com.dot.gallery.domain.settings.SettingsKeys
import com.dot.gallery.ui.theme.ComponentSize
import com.dot.gallery.ui.theme.GalleryChrome
import com.dot.gallery.ui.theme.Spacing
import dev.chrisbanes.haze.blur.LocalHazeBlurStyle
import com.dot.gallery.core.ui.generated.resources.Res
import com.dot.gallery.core.ui.generated.resources.search_media
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

const val GalleryNavigationDockTag = "Gallery.NavigationDock"
const val GalleryNavigationSearchTag = "Gallery.NavigationSearch"
private const val GalleryNavigationItemTagPrefix = "Gallery.NavigationItem."

fun galleryNavigationItemTag(route: String): String = GalleryNavigationItemTagPrefix + route

/** Spring shared by the dock and rail indicators so both feel identical while switching tabs. */
internal val GalleryIndicatorSpring = spring<Float>(
    dampingRatio = 0.72f,
    stiffness = Spring.StiffnessMediumLow,
)

/** Blurred floating surface shared by the dock, its search action and the wide-window rail. */
@Composable
fun galleryFloatingSurface(shape: Shape = CircleShape): Modifier {
    val allowBlur by rememberPreference(SettingsKeys.allowBlur.withDefault(supportsBlur))
    // A translucent base under the blur (the reference uses an 80% surface plus blur) keeps the
    // controls visible even where the blur has no content behind it to sample.
    val backgroundModifier = if (allowBlur) {
        Modifier.background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f))
    } else {
        Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
    }
    return Modifier
        .clip(shape)
        .then(backgroundModifier)
        .hazeEffectScaled(
            state = LocalHazeState.current,
            style = LocalHazeBlurStyle.current,
        )
}

/**
 * Barra inferior con la forma de la especificacion de diseno (docs/diseno-gemini.md):
 * ancho completo, 60 dp, separador de medio dp, tres destinos con icono de 24 dp y
 * etiqueta caption2 a 3 dp, y el buscador como tercer destino. Sustituye al muelle
 * flotante de ReFra, que no lleva etiquetas y deja las fotos por debajo.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun GalleryNavigationBarContent(
    modifier: Modifier = Modifier,
    selectedRoute: String?,
    navigationItems: List<NavigationItem>,
    onClick: (route: String) -> Unit,
    onSearchClick: (() -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ComponentSize.NavigationBarHeight)
                .navigationBarsPadding()
                .testTag(GalleryNavigationDockTag)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            navigationItems.forEach { item ->
                GalleryNavBarItem(
                    navItem = item,
                    isSelected = item.route == selectedRoute,
                    onClick = onClick,
                )
            }
            if (onSearchClick != null) {
                val searchBoundsModifier =
                    if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                        Modifier.sharedSearchBounds(sharedTransitionScope, animatedVisibilityScope)
                    } else Modifier
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(searchBoundsModifier)
                        .testTag(GalleryNavigationSearchTag)
                        .selectable(
                            selected = false,
                            role = Role.Tab,
                            onClick = onSearchClick,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    BarItemContent(
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        label = stringResource(Res.string.search),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun BarItemContent(
    icon: @Composable () -> Unit,
    label: String,
    color: androidx.compose.ui.graphics.Color,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon()
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
fun RowScope.GalleryNavBarItem(
    navItem: NavigationItem,
    isSelected: Boolean,
    onClick: (route: String) -> Unit,
) {
    val color by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "selectedIconColor"
    )
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .weight(1f)
            .testTag(galleryNavigationItemTag(navItem.route))
            .selectable(
                selected = isSelected,
                role = Role.Tab,
                onClick = { onClick(navItem.route) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        BarItemContent(
            icon = {
                Icon(
                    modifier = Modifier.size(24.dp),
                    imageVector = navItem.icon,
                    contentDescription = null,
                    tint = color,
                )
            },
            label = navItem.name,
            color = color,
        )
    }
}
