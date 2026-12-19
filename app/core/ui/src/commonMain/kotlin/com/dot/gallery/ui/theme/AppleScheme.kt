/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Paleta de la especificacion de diseno (docs/diseno-gemini.md, tabla 0.1).
 * Los nombres de los tokens de la especificacion van en el comentario de cada
 * color para poder cruzarlos sin adivinar.
 */
val AppleLightColors = lightColorScheme(
    primary = Color(0xFF007AFF),            // accent.primary
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0x29007AFF),   // overlay.selection
    onPrimaryContainer = Color(0xFF007AFF),
    secondary = Color(0xFF34C759),          // accent.sync
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF2F2F7), // surface.elevated
    onSecondaryContainer = Color(0xFF007AFF),
    tertiary = Color(0xFFFF3B30),           // accent.favorite
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFFFFFF),         // bg.primary
    onBackground = Color(0xFF000000),       // text.primary
    surface = Color(0xFFFFFFFF),            // surface.card
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFF2F2F7),     // bg.grouped
    onSurfaceVariant = Color(0x993C3C43),   // text.secondary
    surfaceTint = Color(0xFF007AFF),
    inverseSurface = Color(0xFF1C1C1E),
    inverseOnSurface = Color(0xFFF2F2F7),
    error = Color(0xFFFF3B30),              // accent.destructive
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0x1AFF3B30),
    onErrorContainer = Color(0xFFFF3B30),
    outline = Color(0x333C3C43),            // separator.hairline
    outlineVariant = Color(0x1F3C3C43),
    // Rellenos de sistema de iOS: los usa Material para los chips, campos y tarjetas.
    // Sin esto, Material cae en sus grises morados y nada parece de Apple.
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F2F7),
    surfaceContainer = Color(0xFFF2F2F7),
    surfaceContainerHigh = Color(0xFFE5E5EA),
    surfaceContainerHighest = Color(0xFFD1D1D6),
    scrim = Color(0xFF000000),
)

val AppleDarkColors = darkColorScheme(
    primary = Color(0xFF0A84FF),            // accent.primary (oscuro)
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0x380A84FF),   // overlay.selection (oscuro)
    onPrimaryContainer = Color(0xFF0A84FF),
    secondary = Color(0xFF30D158),          // accent.sync (oscuro)
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF2C2C2E), // surface.elevated (oscuro)
    onSecondaryContainer = Color(0xFF0A84FF),
    tertiary = Color(0xFFFF453A),           // accent.favorite (oscuro)
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFF000000),         // bg.primary (oscuro)
    onBackground = Color(0xFFFFFFFF),       // text.primary (oscuro)
    surface = Color(0xFF000000),            // surface.card (oscuro)
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF1C1C1E),     // bg.grouped (oscuro)
    onSurfaceVariant = Color(0x99EBEBF5),   // text.secondary (oscuro)
    surfaceTint = Color(0xFF0A84FF),
    inverseSurface = Color(0xFFF2F2F7),
    inverseOnSurface = Color(0xFF1C1C1E),
    error = Color(0xFFFF453A),              // accent.destructive (oscuro)
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0x29FF453A),
    onErrorContainer = Color(0xFFFF453A),
    outline = Color(0x99545458),            // separator.hairline (oscuro)
    outlineVariant = Color(0x33545458),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF1C1C1E),
    surfaceContainer = Color(0xFF2C2C2E),
    surfaceContainerHigh = Color(0xFF3A3A3C),
    surfaceContainerHighest = Color(0xFF48484A),
    scrim = Color(0xFF000000),
)
