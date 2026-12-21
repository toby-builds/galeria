/* SPDX-FileCopyrightText: 2026 IacobIacob01 */
/* SPDX-License-Identifier: Apache-2.0 */

package com.dot.gallery.core.backup

import java.io.*
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CifradoInvalidoException(message: String) : Exception(message)

data class DatosArchivo(val nombreOriginal: String, val mime: String, val tamano: Long)

object CifradoFotos {
    private const val VERSION: Byte = 1
    private const val PBKDF2_ITERATIONS = 600000
    private const val KEY_LEN = 256
    private const val SALT_LEN = 16
    private const val NONCE_LEN = 12
    private const val CHUNK_SIZE = 1024 * 1024
    private val MAGIC_KEY = "GALKEY1".toByteArray()
    private val MAGIC_FILE = "GALF1".toByteArray()
    private val BASE32_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    suspend fun crearSobreContrasena(contrasena: CharArray): Pair<ByteArray, ByteArray> = withContext(Dispatchers.IO) {
        val salt = ByteArray(SALT_LEN).apply { SecureRandom().nextBytes(this) }
        val nonce = ByteArray(NONCE_LEN).apply { SecureRandom().nextBytes(this) }
        val masterKey = ByteArray(32).apply { SecureRandom().nextBytes(this) }
        val key = deriveKey(contrasena, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, nonce)) }
        val encryptedKey = cipher.doFinal(masterKey)
        val sobre = ByteArrayOutputStream().use { bos ->
            bos.write(MAGIC_KEY); bos.write(VERSION.toInt()); bos.write(salt); bos.write(nonce); bos.write(encryptedKey)
            bos.toByteArray()
        }
        sobre to masterKey
    }

    suspend fun crearSobreRecuperacion(llaveMaestra: ByteArray): Pair<ByteArray, String> = withContext(Dispatchers.IO) {
        val recKey = ByteArray(32).apply { SecureRandom().nextBytes(this) }
        val nonce = ByteArray(NONCE_LEN).apply { SecureRandom().nextBytes(this) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, SecretKeySpec(recKey, "AES"), GCMParameterSpec(128, nonce)) }
        val encryptedKey = cipher.doFinal(llaveMaestra)
        val sobre = ByteArrayOutputStream().use { bos ->
            bos.write(MAGIC_KEY); bos.write(VERSION.toInt()); bos.write(nonce); bos.write(encryptedKey)
            bos.toByteArray()
        }
        sobre to formatearRecuperacion(recKey)
    }

    suspend fun abrirSobreRecuperacion(sobre: ByteArray, texto: String): ByteArray = withContext(Dispatchers.IO) {
        val recKey = leerRecuperacion(texto)
        val dis = DataInputStream(ByteArrayInputStream(sobre))
        validarCabecera(dis, MAGIC_KEY)
        val nonce = ByteArray(NONCE_LEN).apply { dis.readFully(this) }
        val encryptedKey = dis.readAllBytes()
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(recKey, "AES"), GCMParameterSpec(128, nonce)) }.doFinal(encryptedKey)
    }

    fun comprobarSobre(sobre: ByteArray): Boolean {
        if (sobre.size < MAGIC_KEY.size + 1) return false
        return sobre.sliceArray(0 until MAGIC_KEY.size).contentEquals(MAGIC_KEY) && sobre[MAGIC_KEY.size] == VERSION
    }

    private fun validarCabecera(dis: DataInputStream, magic: ByteArray) {
        val m = ByteArray(magic.size).apply { dis.readFully(this) }
        if (!m.contentEquals(magic) || dis.readByte() != VERSION) throw CifradoInvalidoException("Cabecera invalida")
    }

    fun formatearRecuperacion(bytes: ByteArray): String {
        val bits = bytes.joinToString("") { it.toUByte().toString(2).padStart(8, '0') }
        val chunks = bits.chunked(5).map { it.padEnd(5, '0').toInt(2) }
        return chunks.map { BASE32_CHARS[it] }.joinToString("").chunked(4).joinToString("-")
    }

    fun leerRecuperacion(texto: String): ByteArray {
        val clean = texto.replace("-", "")
        if (clean.length != 52 || !clean.all { it in BASE32_CHARS }) throw CifradoInvalidoException("Formato recuperacion invalido")
        val bits = clean.map { BASE32_CHARS.indexOf(it).toString(2).padStart(5, '0') }.joinToString("")
        return bits.chunked(8).take(32).map { it.toInt(2).toByte() }.toByteArray()
    }

    suspend fun cifrarArchivo(llaveMaestra: ByteArray, origen: File, destino: File, nombreOriginal: String, mime: String) = withContext(Dispatchers.IO) {
        val fileKey = ByteArray(32).apply { SecureRandom().nextBytes(this) }
        val baseNonce = ByteArray(NONCE_LEN).apply { SecureRandom().nextBytes(this) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, SecretKeySpec(llaveMaestra, "AES"), GCMParameterSpec(128, baseNonce.copyOf())) }
        val wrappedKey = cipher.doFinal(fileKey)
        DataOutputStream(FileOutputStream(destino)).use { dos ->
            dos.write(MAGIC_FILE); dos.write(VERSION.toInt()); dos.write(wrappedKey); dos.write(baseNonce); dos.writeLong(origen.length())
            val nB = nombreOriginal.toByteArray(); val mB = mime.toByteArray()
            dos.writeShort(nB.size); dos.write(nB); dos.writeShort(mB.size); dos.write(mB)
            FileInputStream(origen).use { fis ->
                val buf = ByteArray(CHUNK_SIZE)
                var bytesRead: Int; var chunkIdx = 0L
                while (fis.read(buf).also { bytesRead = it } != -1) {
                    val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, SecretKeySpec(fileKey, "AES"), GCMParameterSpec(128, deriveChunkNonce(baseNonce, chunkIdx++))) }
                    val ct = c.doFinal(buf, 0, bytesRead)
                    dos.writeInt(ct.size); dos.write(ct)
                }
            }
        }
        Arrays.fill(fileKey, 0); Arrays.fill(baseNonce, 0)
    }

    suspend fun descifrarArchivo(llaveMaestra: ByteArray, origen: File, destino: File): DatosArchivo = withContext(Dispatchers.IO) {
        DataInputStream(FileInputStream(origen)).use { dis ->
            validarCabecera(dis, MAGIC_FILE)
            val wrappedKey = ByteArray(32 + 16).apply { dis.readFully(this) }; val baseNonce = ByteArray(NONCE_LEN).apply { dis.readFully(this) }; val originalSize = dis.readLong()
            val nL = dis.readShort().toInt(); val nB = ByteArray(nL).apply { dis.readFully(this) }
            val mL = dis.readShort().toInt(); val mB = ByteArray(mL).apply { dis.readFully(this) }
            val fileKey = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(llaveMaestra, "AES"), GCMParameterSpec(128, baseNonce)) }.doFinal(wrappedKey)
            var totalRead = 0L
            FileOutputStream(destino).use { fos ->
                var chunkIdx = 0L
                while (totalRead < originalSize) {
                    val len = try { dis.readInt() } catch (e: EOFException) { throw CifradoInvalidoException("archivo incompleto") }
                    val ct = ByteArray(len).apply { dis.readFully(this) }
                    val pt = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(fileKey, "AES"), GCMParameterSpec(128, deriveChunkNonce(baseNonce, chunkIdx++))) }.doFinal(ct)
                    fos.write(pt); totalRead += pt.size
                }
            }
            DatosArchivo(String(nB), String(mB), originalSize)
        }
    }

    fun nombreRemoto(nombreOriginal: String): String = MessageDigest.getInstance("SHA-256").digest(nombreOriginal.toByteArray()).take(16).joinToString("") { "%02x".format(it) } + ".gfa"

    private fun deriveKey(password: CharArray, salt: ByteArray) = SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_LEN)).encoded, "AES")
    private fun deriveChunkNonce(base: ByteArray, index: Long): ByteArray = base.copyOf().apply { for (i in 0..7) this[size - 1 - i] = (this[size - 1 - i].toInt() xor ((index shr (i * 8)) and 0xFF).toInt()).toByte() }
}
