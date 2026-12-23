/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Paleta de la propuesta B (DeepSeek), especificacion del 22 dic 2026.
 * Fondo negro puro, barra flotante #1B1B1B y un solo acento verde #1DB954.
 * Sin sombras: la jerarquia se hace con contraste de relleno, no con elevacion.
 */
val AppleLightColors = lightColorScheme(
    primary = Color(0xFF1DB954),            // accent
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0x331DB954),
    onPrimaryContainer = Color(0xFF0B7A34),
    secondary = Color(0xFF1DB954),          // accent
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFFF2F2F2),
    onSecondaryContainer = Color(0xFF1DB954),
    tertiary = Color(0xFFFF3B30),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFF2F2F2),
    onSurfaceVariant = Color(0xB3000000),
    surfaceTint = Color(0xFF1DB954),
    inverseSurface = Color(0xFF1B1B1B),
    inverseOnSurface = Color(0xFFF2F2F2),
    error = Color(0xFFFF3B30),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0x1AFF3B30),
    onErrorContainer = Color(0xFFFF3B30),
    outline = Color(0x1F000000),
    outlineVariant = Color(0x14000000),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F7F7),
    surfaceContainer = Color(0xFFF2F2F2),
    surfaceContainerHigh = Color(0xFFEDEDED),
    surfaceContainerHighest = Color(0xFFE5E5E5),
    scrim = Color(0xFF000000),
)

val AppleDarkColors = darkColorScheme(
    primary = Color(0xFF1DB954),            // accent
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0x331DB954),
    onPrimaryContainer = Color(0xFF1DB954),
    secondary = Color(0xFF1DB954),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF1B1B1B), // surfaceBar
    onSecondaryContainer = Color(0xFF1DB954),
    tertiary = Color(0xFF1DB954),
    onTertiary = Color(0xFF000000),
    background = Color(0xFF000000),         // bg
    onBackground = Color(0xFFFFFFFF),       // textPrimary
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF1B1B1B),     // surfaceBar
    onSurfaceVariant = Color(0xB3FFFFFF),   // textSecondary (70%)
    surfaceTint = Color(0xFF1DB954),
    inverseSurface = Color(0xFFFFFFFF),
    inverseOnSurface = Color(0xFF000000),
    error = Color(0xFFFF453A),
    onError = Color(0xFF000000),
    errorContainer = Color(0x33FF453A),
    onErrorContainer = Color(0xFFFF453A),
    outline = Color(0x1FFFFFFF),            // fillFaint (12%)
    outlineVariant = Color(0x14FFFFFF),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF1B1B1B),
    surfaceContainer = Color(0xFF1B1B1B),
    surfaceContainerHigh = Color(0xFF242424),
    surfaceContainerHighest = Color(0xFF2C2C2C),
    scrim = Color(0xFF000000),
)
