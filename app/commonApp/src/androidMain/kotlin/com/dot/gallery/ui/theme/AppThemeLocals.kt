/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.ui.theme

import android.content.ComponentCallbacks
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dot.gallery.core.ui.util.AppBuildInfo
import com.dot.gallery.core.ui.util.LocalAppBuildInfo
import com.dot.gallery.domain.settings.SettingsKeys
import com.dot.gallery.ui.theme.GalleryTheme
import com.dot.gallery.ui.theme.LocalSystemDark
import com.dot.gallery.ui.theme.LocalThemePreferences
import com.dot.gallery.ui.theme.ThemePreferences
import com.dot.gallery.BuildConfig
import com.dot.gallery.core.ui.settings.rememberPreference

/**
 * El modo oscuro del telefono, leido del sistema.
 *
 * Es la misma idea que en Notas, donde el tema se decide en un solo sitio y se vuelve a
 * aplicar cuando el telefono cambia: `nativeDark()` pregunta al sistema y
 * `matchMedia('(prefers-color-scheme: dark)')` avisa del cambio. Aqui se lee
 * `Configuration.uiMode` de la ACTIVIDAD, que es lo que el sistema actualiza al cambiar de
 * modo y lo que Compose vuelve a leer cuando la actividad se recrea (no se maneja `uiMode`
 * en `configChanges`, igual que en Recordatorio).
 */
@Composable
fun rememberSystemDarkMode(): Boolean {
    // La configuracion de la ACTIVIDAD, que es la que cambia de verdad cuando el telefono
    // pasa de oscuro a claro y la que AppCompat mantiene al dia. Antes se leia la del
    // contexto de la aplicacion, que se puede quedar con el valor viejo: por eso la app
    // entraba en oscuro pero no volvia a claro.
    val configuracion = LocalConfiguration.current
    return (configuracion.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
}

/**
 * Feeds the platform-owned locals that the shared `GalleryTheme` reads —
 * theme preferences read through `LocalSettingsStore` (the app's encrypted
 * DataStore on Android, localStorage on wasmJs), the phone's own light/dark
 * mode, the build identity from `BuildConfig`. Must wrap every composable root.
 */
@Composable
fun AppThemeLocals(
    content: @Composable () -> Unit,
) {
    val forceTheme by rememberPreference(SettingsKeys.forceTheme)
    val isDarkMode by rememberPreference(SettingsKeys.darkMode)
    val amoledMode by rememberPreference(SettingsKeys.amoledMode)
    val themeColorSeed by rememberPreference(SettingsKeys.themeColorSeed)
    val useSystemFont by rememberPreference(SettingsKeys.useSystemFont)
    val systemDark = rememberSystemDarkMode()

    // Igual que Recordatorio (Tasks.org): el modo lo fija AppCompat, con las mismas tres
    // opciones. "Automatico" es MODE_NIGHT_FOLLOW_SYSTEM, que es lo que hace que el tema
    // siga al telefono, tambien cuando cambia con la app abierta.
    LaunchedEffect(forceTheme, isDarkMode) {
        val modo = when {
            !forceTheme -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            isDarkMode -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_NO
        }
        // Solo si de verdad cambia: repetir la llamada en cada recomposicion hacia que
        // AppCompat volviera a aplicar el modo anterior.
        if (AppCompatDelegate.getDefaultNightMode() != modo) {
            AppCompatDelegate.setDefaultNightMode(modo)
        }
    }
    CompositionLocalProvider(
        LocalThemePreferences provides ThemePreferences(
            forceTheme = forceTheme,
            isDarkMode = isDarkMode,
            amoledMode = amoledMode,
            themeColorSeed = themeColorSeed,
            useSystemFont = useSystemFont,
        ),
        LocalSystemDark provides systemDark,
        LocalAppBuildInfo provides AppBuildInfo(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE.toLong(),
        ),
        content = content,
    )
}
