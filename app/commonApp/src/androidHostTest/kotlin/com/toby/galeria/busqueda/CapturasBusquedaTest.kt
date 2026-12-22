/*
 * Capturas de la busqueda en dos secciones, sin emulador.
 *
 * La busqueda de la Galeria separa "Personas" (coincidencias por nombre, con
 * sus fotos) de "Parecidos por nombre" (coincidencias difusas), y ninguna de
 * las dos se mezcla con la rejilla principal. Estas capturas pintan las dos
 * secciones con datos de ejemplo para poder revisarlas antes de entregar.
 */
package com.toby.galeria.busqueda

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.dot.gallery.core.presentation.components.LocalMediaImageRenderer
import com.dot.gallery.core.presentation.components.MockedMediaImageRenderer
import com.dot.gallery.core.ui.settings.LocalSettingsStore
import com.dot.gallery.domain.model.UriMedia
import com.dot.gallery.domain.settings.MapSettingsStore
import com.dot.gallery.domain.uri.parseUri
import com.dot.gallery.feature.classifier.ui.search.FuzzyMatchesSection
import com.dot.gallery.feature.classifier.ui.search.PeopleInPhotosSection
import com.dot.gallery.feature.classifier.ui.search.PersonPhotoMatch
import com.dot.gallery.ui.theme.GalleryTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi", application = android.app.Application::class)
class CapturasBusquedaTest {

    @get:Rule
    val compose = createComposeRule()

    private fun foto(id: Long, nombre: String, album: String = "Camara"): UriMedia = UriMedia(
        id = id,
        label = nombre,
        uri = parseUri("content://media/external/images/media/$id"),
        path = "/storage/emulated/0/DCIM/$album/$nombre.jpg",
        relativePath = "DCIM/$album",
        albumID = 1,
        albumLabel = album,
        timestamp = 1766000000000 + id,
        fullDate = "21 dic 2026",
        mimeType = "image/jpeg",
        favorite = 0,
        trashed = 0,
        size = 850367,
    )

    private fun pintar(oscuro: Boolean, contenido: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(
                LocalSettingsStore provides MapSettingsStore(),
                LocalMediaImageRenderer provides MockedMediaImageRenderer,
            ) {
                GalleryTheme(darkTheme = oscuro, dynamicColor = false) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        contenido()
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    /** "Personas": buscar "hija" trae a la hija con sus fotos, no fotos con esas letras. */
    @Test
    fun personasEnLaBusqueda() {
        val hija = PersonPhotoMatch(
            personId = "p-hija",
            personName = "hija",
            media = listOf(foto(1, "IMG_0001"), foto(2, "IMG_0002"), foto(3, "IMG_0003")),
        )
        pintar(oscuro = false) {
            PeopleInPhotosSection(matches = listOf(hija), onOpen = {})
        }
        compose.onRoot().captureRoboImage("build/capturas/80-busqueda-personas.png")
    }

    /** "Parecidos por nombre": los aciertos difusos van aparte y con su cuenta. */
    @Test
    fun parecidosAparteDeLaRejilla() {
        val parecidos = listOf(foto(11, "cumple_hija"), foto(12, "hija_playa"))
        pintar(oscuro = false) {
            FuzzyMatchesSection(matches = parecidos, onOpen = {})
        }
        compose.onRoot().captureRoboImage("build/capturas/81-busqueda-parecidos.png")
    }

    /** Las dos secciones juntas, en oscuro: se ve que no se mezclan. */
    @Test
    fun lasDosSeccionesEnOscuro() {
        val hija = PersonPhotoMatch(
            personId = "p-hija",
            personName = "hija",
            media = listOf(foto(21, "IMG_0101"), foto(22, "IMG_0102")),
        )
        val parecidos = listOf(foto(31, "cumple_hija"), foto(32, "hija_playa"), foto(33, "hijas_primas"))
        pintar(oscuro = true) {
            PeopleInPhotosSection(matches = listOf(hija), onOpen = {})
            FuzzyMatchesSection(matches = parecidos, onOpen = {})
        }
        compose.onRoot().captureRoboImage("build/capturas/82-busqueda-dos-secciones-oscuro.png")
    }
}
