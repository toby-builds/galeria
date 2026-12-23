/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Identidad «Lumen»: marfil y carbon con terracota como unico acento.
 *
 * No es una copia de Apple Photos ni de Google Photos: la base es calida (marfil
 * en claro, carbon en oscuro), el acento es terracota y no azul, y la seleccion
 * se marca con un fondo arcilla suave en vez de un tinte azul.
 *
 * Los valores vienen de la tabla de tokens de la propuesta (22 dic 2026).
 */
val LumenLightColors = lightColorScheme(
    primary = Color(0xFFB85F43),            // acento
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF0DDD3),   // acento suave / seleccion
    onPrimaryContainer = Color(0xFFB85F43),
    secondary = Color(0xFFC76E50),          // terracota
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEAE5DC), // superficie secundaria
    onSecondaryContainer = Color(0xFF242522),
    tertiary = Color(0xFFE9B29A),           // arcilla clara
    onTertiary = Color(0xFF242522),
    background = Color(0xFFF5F1E9),         // fondo marfil
    onBackground = Color(0xFF242522),       // texto primario
    surface = Color(0xFFFFFDFA),            // superficie
    onSurface = Color(0xFF242522),
    surfaceVariant = Color(0xFFEAE5DC),
    onSurfaceVariant = Color(0xFF77766F),   // texto secundario
    surfaceTint = Color(0xFFB85F43),
    inverseSurface = Color(0xFF242522),
    inverseOnSurface = Color(0xFFF5F1E9),
    error = Color(0xFFB3402E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF5DAD3),
    onErrorContainer = Color(0xFF8C2F1F),
    outline = Color(0xFFDED9D0),            // separador
    outlineVariant = Color(0xFFE7E2D9),
    surfaceContainerLowest = Color(0xFFFFFDFA),
    surfaceContainerLow = Color(0xFFF7F3EC),
    surfaceContainer = Color(0xFFF1ECE3),
    surfaceContainerHigh = Color(0xFFEAE5DC),
    surfaceContainerHighest = Color(0xFFE2DCD1),
    scrim = Color(0xFF000000),
)

val LumenDarkColors = darkColorScheme(
    primary = Color(0xFFE28A68),            // acento (oscuro)
    onPrimary = Color(0xFF2A1A13),
    primaryContainer = Color(0xFF493329),   // acento suave (oscuro)
    onPrimaryContainer = Color(0xFFE9B29A),
    secondary = Color(0xFFC76E50),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF30312D),
    onSecondaryContainer = Color(0xFFF5F1E9),
    tertiary = Color(0xFFE9B29A),
    onTertiary = Color(0xFF242522),
    background = Color(0xFF181916),         // fondo carbon
    onBackground = Color(0xFFF5F1E9),
    surface = Color(0xFF242522),            // superficie
    onSurface = Color(0xFFF5F1E9),
    surfaceVariant = Color(0xFF30312D),
    onSurfaceVariant = Color(0xFFAAA99F),
    surfaceTint = Color(0xFFE28A68),
    inverseSurface = Color(0xFFF5F1E9),
    inverseOnSurface = Color(0xFF242522),
    error = Color(0xFFF0A08F),
    onError = Color(0xFF3A1109),
    errorContainer = Color(0xFF5A231A),
    onErrorContainer = Color(0xFFF5DAD3),
    outline = Color(0xFF393A35),            // separador (oscuro)
    outlineVariant = Color(0xFF33342F),
    surfaceContainerLowest = Color(0xFF181916),
    surfaceContainerLow = Color(0xFF1E1F1C),
    surfaceContainer = Color(0xFF242522),
    surfaceContainerHigh = Color(0xFF30312D),
    surfaceContainerHighest = Color(0xFF393A35),
    scrim = Color(0xFF000000),
)
