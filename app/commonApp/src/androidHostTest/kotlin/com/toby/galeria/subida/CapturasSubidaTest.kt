/*
 * Capturas de la pantalla Subir sin emulador.
 *
 * Corre en la JVM con Robolectric y Roborazzi: pinta la pantalla de verdad y
 * guarda un PNG por cada caso. Tarda segundos, no los quince minutos del
 * emulador, y sirve para revisar cada cambio antes de entregarlo.
 */
// La ComponentActivity que abren estas pruebas se declara en src/debug/AndroidManifest.xml.
package com.toby.galeria.subida

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.dot.gallery.core.LocalEventHandler
import com.dot.gallery.core.ui.settings.LocalSettingsStore
import com.dot.gallery.domain.settings.MapSettingsStore
import com.dot.gallery.domain.model.UIEvent
import com.dot.gallery.domain.util.EventHandler
import com.dot.gallery.ui.theme.GalleryTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// La Application de verdad (GalleryApp) arranca inyeccion de dependencias y
// trabajo de inicio que en la JVM no existe. Para dibujar una pantalla no hace
// falta: con la Application pelada, Robolectric monta la composicion y ya.
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi", application = android.app.Application::class)
class CapturasSubidaTest {

    @get:Rule
    val compose = createComposeRule()

    private class HandlerFalso : EventHandler {
        override val updaterFlow: Flow<UIEvent> = MutableStateFlow(UIEvent.NavigationUpEvent)
        override var navigateAction: (String) -> Unit = {}
        override var toggleNavigationBarAction: (Boolean) -> Unit = {}
        override var navigateUpAction: () -> Unit = {}
        override var setFollowThemeAction: (Boolean) -> Unit = {}
        override fun pushEvent(event: UIEvent) = Unit
    }

    private val contexto: Context get() = RuntimeEnvironment.getApplication()

    private fun preparar(destino: String, conClave: Boolean = false) {
        SubidaPrefs.activar(contexto, true)
        SubidaPrefs.elegirDestino(contexto, destino)
        SubidaPrefs.soloWifi(contexto, true)
        if (destino == SubidaPrefs.DESTINO_R2) {
            SubidaPrefs.r2Url(contexto, "https://galeria-webdav.example.workers.dev/dav")
            SubidaPrefs.r2Usuario(contexto, "toby")
            SubidaPrefs.r2Clave(contexto, if (conClave) "clave-de-prueba-123" else "")
            SubidaPrefs.r2Carpeta(contexto, "galeria")
        }
    }

    private fun pintar(oscuro: Boolean) {
        compose.setContent {
            // La pantalla lee preferencias (tema) y eso necesita un almacen de
            // ajustes en la raiz; para dibujar basta uno en memoria.
            val ajustes = MapSettingsStore()
            CompositionLocalProvider(
                LocalEventHandler provides HandlerFalso(),
                LocalSettingsStore provides ajustes,
            ) {
                GalleryTheme(darkTheme = oscuro, dynamicColor = false) {
                    SubidaPantalla()
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun subidaConR2() {
        preparar(SubidaPrefs.DESTINO_R2, conClave = true)
        pintar(oscuro = false)
        compose.onRoot().captureRoboImage("build/capturas/70-subida-r2.png")
    }

    @Test
    fun subidaConR2Oscuro() {
        preparar(SubidaPrefs.DESTINO_R2, conClave = true)
        pintar(oscuro = true)
        compose.onRoot().captureRoboImage("build/capturas/71-subida-r2-oscuro.png")
    }

    /** Koofr ya no esta: la lista de destinos solo ofrece R2. */
    @Test
    fun soloR2EnLaLista() {
        preparar(SubidaPrefs.DESTINO_R2, conClave = true)
        pintar(oscuro = false)
        compose.onRoot().captureRoboImage("build/capturas/72-solo-r2.png")
    }

    /** El boton "Ver": oculta, revela y vuelve a ocultar sin perder la clave. */
    @Test
    fun contrasenaSeMuestraYOculta() {
        preparar(SubidaPrefs.DESTINO_R2, conClave = true)
        pintar(oscuro = false)
        compose.onRoot().captureRoboImage("build/capturas/73-contrasena-oculta.png")

        compose.onNodeWithText("Ver").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/capturas/74-contrasena-visible.png")

        compose.onNodeWithText("Ocultar").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/capturas/75-contrasena-oculta-otra-vez.png")
    }
}
