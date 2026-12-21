/*
 * Capturas dibujadas en la computadora, sin emulador.
 *
 * Cada funcion es una pantalla de la app renderizada con los datos de ejemplo del
 * registro de escenas de :app:docs:showcase. El plugin de capturas las dibuja con
 * layoutlib y deja un PNG por cada una.
 */
package com.dot.gallery.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.dot.gallery.docs.DocsSceneHost
import com.dot.gallery.docs.platformScenes

private fun escena(id: String, estado: String? = null) =
    platformScenes().firstOrNull { it.id == id }

private const val ANCHO = 412
private const val ALTO = 915

@Preview(name = "Recuerdos", widthDp = ANCHO, heightDp = ALTO, showBackground = true)
@Composable
fun Recuerdos() {
    val escena = escena("memories-page") ?: return
    DocsSceneHost(scene = escena, state = "memories", theme = "light")
}

@Preview(name = "Papelera", widthDp = ANCHO, heightDp = ALTO, showBackground = true)
@Composable
fun Papelera() {
    val escena = escena("browse-trash") ?: return
    DocsSceneHost(scene = escena, state = null, theme = "light")
}

@Preview(name = "Visor", widthDp = ANCHO, heightDp = ALTO, showBackground = true)
@Composable
fun Visor() {
    val escena = escena("viewer-photo") ?: return
    DocsSceneHost(scene = escena, state = null, theme = "light")
}

@Preview(name = "Carrusel de recuerdos", widthDp = ANCHO, heightDp = ALTO, showBackground = true)
@Composable
fun CarruselRecuerdos() {
    val escena = escena("stories-carousel") ?: return
    DocsSceneHost(scene = escena, state = null, theme = "light")
}

@Preview(name = "Subir con R2", widthDp = ANCHO, heightDp = ALTO, showBackground = true)
@Composable
fun SubirConR2() {
    val escena = escena("settings-subida") ?: return
    DocsSceneHost(scene = escena, state = "r2", theme = "light")
}

@Preview(name = "Subir con Koofr sin conectar", widthDp = ANCHO, heightDp = ALTO, showBackground = true)
@Composable
fun SubirKoofrSinConectar() {
    val escena = escena("settings-subida") ?: return
    DocsSceneHost(scene = escena, state = "koofr-sin-conectar", theme = "light")
}

@Preview(name = "Subir en oscuro", widthDp = ANCHO, heightDp = ALTO, showBackground = true)
@Composable
fun SubirOscuro() {
    val escena = escena("settings-subida") ?: return
    DocsSceneHost(scene = escena, state = "r2", theme = "dark")
}
