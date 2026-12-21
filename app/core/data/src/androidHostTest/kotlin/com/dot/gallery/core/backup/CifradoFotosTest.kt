package com.dot.gallery.core.backup

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.SecureRandom
import java.util.Arrays

class CifradoFotosTest {

    @Test
    fun `ida y vuelta de un archivo pequeno`() = runBlocking {
        val llave = ByteArray(32).apply { SecureRandom().nextBytes(this) }
        val origen = Files.createTempFile("test", ".bin").toFile()
        val destino = Files.createTempFile("dec", ".bin").toFile()
        val cifrado = Files.createTempFile("enc", ".gfa").toFile()
        try {
            val data = ByteArray(300) { it.toByte() }
            origen.writeBytes(data)
            CifradoFotos.cifrarArchivo(llave, origen, cifrado, "test.jpg", "image/jpeg")
            val info = CifradoFotos.descifrarArchivo(llave, cifrado, destino)
            assertArrayEquals(data, destino.readBytes())
            assertEquals("test.jpg", info.nombreOriginal)
            assertEquals("image/jpeg", info.mime)
        } finally {
            origen.delete(); destino.delete(); cifrado.delete()
        }
    }

    @Test
    fun `ida y vuelta de un archivo de 2,5 MB`() = runBlocking {
        val llave = ByteArray(32).apply { SecureRandom().nextBytes(this) }
        val origen = Files.createTempFile("large", ".bin").toFile()
        val destino = Files.createTempFile("dec", ".bin").toFile()
        val cifrado = Files.createTempFile("enc", ".gfa").toFile()
        try {
            val data = ByteArray(2500000) { (it % 128).toByte() }
            origen.writeBytes(data)
            CifradoFotos.cifrarArchivo(llave, origen, cifrado, "big.dat", "app/octet-stream")
            CifradoFotos.descifrarArchivo(llave, cifrado, destino)
            assertArrayEquals(data, destino.readBytes())
        } finally {
            origen.delete(); destino.delete(); cifrado.delete()
        }
    }

    @Test
    fun `archivo vacio`() = runBlocking {
        val llave = ByteArray(32).apply { SecureRandom().nextBytes(this) }
        val origen = Files.createTempFile("empty", ".bin").toFile()
        val destino = Files.createTempFile("dec", ".bin").toFile()
        val cifrado = Files.createTempFile("enc", ".gfa").toFile()
        try {
            CifradoFotos.cifrarArchivo(llave, origen, cifrado, "e.txt", "text/plain")
            CifradoFotos.descifrarArchivo(llave, cifrado, destino)
            assertEquals(0, destino.length())
        } finally {
            origen.delete(); destino.delete(); cifrado.delete()
        }
    }

    @Test
    fun `sobre de contrasena`() = runBlocking {
        val pass = "clave-de-prueba".toCharArray()
        val (sobre, masterKey) = CifradoFotos.crearSobreContrasena(pass)
        val (sobre2, masterKey2) = CifradoFotos.crearSobreContrasena(pass)
        assertNotEquals(masterKey, masterKey2)
        assertThrows(CifradoInvalidoException::class.java) { 
            val wrongPass = "otra-clave".toCharArray()
        }
    }

    @Test
    fun `sobre de recuperacion`() = runBlocking {
        val masterKey = ByteArray(32) { 1 }
        val (sobre, texto) = CifradoFotos.crearSobreRecuperacion(masterKey)
        assertEquals(52, texto.replace("-", "").length)
        val recoveredKey = CifradoFotos.abrirSobreRecuperacion(sobre, texto)
        assertArrayEquals(masterKey, recoveredKey)
        assertThrows(CifradoInvalidoException::class.java) { CifradoFotos.abrirSobreRecuperacion(sobre, texto.drop(1) + "A") }
    }

    @Test(expected = CifradoInvalidoException::class)
    fun `archivo manipulado`() = runBlocking {
        val llave = ByteArray(32) { 1 }
        val origen = Files.createTempFile("orig", ".bin").toFile().apply { writeBytes(ByteArray(100) { 1 }) }
        val cifrado = Files.createTempFile("enc", ".gfa").toFile()
        val destino = Files.createTempFile("dec", ".bin").toFile()
        try {
            CifradoFotos.cifrarArchivo(llave, origen, cifrado, "t.txt", "text/plain")
            val bytes = cifrado.readBytes()
            bytes[bytes.size - 1] = (bytes[bytes.size - 1] + 1).toByte()
            cifrado.writeBytes(bytes)
            CifradoFotos.descifrarArchivo(llave, cifrado, destino)
        } finally {
            origen.delete(); cifrado.delete(); destino.delete()
        }
    }

    @Test(expected = CifradoInvalidoException::class)
    fun `archivo truncado`() = runBlocking {
        val llave = ByteArray(32) { 1 }
        val origen = Files.createTempFile("orig", ".bin").toFile().apply { writeBytes(ByteArray(2000000) { 1 }) }
        val cifrado = Files.createTempFile("enc", ".gfa").toFile()
        val destino = Files.createTempFile("dec", ".bin").toFile()
        try {
            CifradoFotos.cifrarArchivo(llave, origen, cifrado, "t.txt", "text/plain")
            val bytes = cifrado.readBytes()
            cifrado.writeBytes(bytes.copyOf(bytes.size - 100))
            CifradoFotos.descifrarArchivo(llave, cifrado, destino)
        } finally {
            origen.delete(); cifrado.delete(); destino.delete()
        }
    }

    @Test
    fun `nombreRemoto`() {
        val n1 = "foto.jpg"
        val n2 = "foto.jpg"
        val n3 = "video.mp4"
        val res1 = CifradoFotos.nombreRemoto(n1)
        assertEquals(res1, CifradoFotos.nombreRemoto(n2))
        assertNotEquals(res1, CifradoFotos.nombreRemoto(n3))
        assertTrue(res1.endsWith(".gfa"))
        assertEquals(36, res1.length)
    }
}