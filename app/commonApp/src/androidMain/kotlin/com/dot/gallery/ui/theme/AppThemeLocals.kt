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
 * El modo oscuro del telefono, leido del sistema y refrescado en vivo.
 *
 * Es el mismo mecanismo de Notas, donde el tema se decide en un solo sitio y se vuelve a
 * aplicar cuando el telefono cambia:
 *  - `nativeDark()` alli pregunta al sistema (`AndroidBridge.isDark()`); aqui se lee
 *    `Configuration.uiMode` del contexto de la aplicacion, que es lo que el sistema
 *    mantiene al dia y no depende de la actividad.
 *  - `matchMedia('(prefers-color-scheme: dark)').addEventListener('change', applyTheme)`
 *    alli avisa del cambio; aqui lo avisa `onConfigurationChanged`, y de paso se relee al
 *    volver a la app (como el `applyTheme()` del arranque).
 *
 * Sin esto, el tema se quedaba con el valor del arranque: si el telefono pasaba a oscuro
 * con la app abierta, la app seguia en claro hasta cerrarla y abrirla.
 */
@Composable
fun rememberSystemDarkMode(): Boolean {
    val context = LocalContext.current
    val appContext = context.applicationContext

    fun oscuroAhora(): Boolean {
        val modo = appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return modo == Configuration.UI_MODE_NIGHT_YES
    }

    var oscuro by remember(appContext) { mutableStateOf(oscuroAhora()) }

    DisposableEffect(appContext) {
        val aviso = object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                // Se lee la configuracion que llega en el aviso: el contexto de la
                // aplicacion puede seguir con la vieja cuando la actividad maneja el cambio.
                oscuro = (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
            }

            override fun onLowMemory() = Unit
        }
        appContext.registerComponentCallbacks(aviso)
        onDispose { appContext.unregisterComponentCallbacks(aviso) }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) oscuro = oscuroAhora()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return oscuro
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
        AppCompatDelegate.setDefaultNightMode(
            when {
                !forceTheme -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                isDarkMode -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_NO
            }
        )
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
