package com.kape.localprefs

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.crypto.tink.Aead
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.GeneralSecurityException

internal class EncryptedPreferencesSerializerTest {
    @TempDir
    lateinit var dir: File

    private val file by lazy { File(dir, "prefs.preferences_pb") }
    private var keystoreAvailable = true
    private val serializer by lazy { serializer() }

    private fun serializer() =
        EncryptedPreferencesSerializer(file) {
            if (!keystoreAvailable) throw GeneralSecurityException("keystore unavailable")
            ReversingAead
        }

    @Test
    fun `written preferences are encrypted and read back`() {
        val bytes = write(PREFS)

        assertFalse(String(bytes).contains("secret-value"))
        assertEquals(PREFS, read(bytes))
    }

    @Test
    fun `keystore unavailable on write - keeps the existing encrypted file instead of wiping it`() {
        val stored = write(PREFS)
        file.writeBytes(stored)
        keystoreAvailable = false

        val written = write(preferencesOf(KEY to "new-value"), serializer())

        assertArrayEquals(stored, written)
    }

    @Test
    fun `keystore unavailable on write without an existing file - writes nothing`() {
        keystoreAvailable = false

        assertEquals(0, write(PREFS).size)
    }

    @Test
    fun `keystore unavailable on read - returns empty preferences`() {
        val stored = write(PREFS)
        keystoreAvailable = false

        assertEquals(emptyPreferences(), read(stored, serializer()))
    }

    @Test
    fun `keystore unavailable - the latest write is read back, including removals`() {
        keystoreAvailable = false
        write(PREFS)
        assertEquals(PREFS, read(ByteArray(0)))

        write(emptyPreferences())

        assertEquals(emptyPreferences(), read(ByteArray(0)))
    }

    @Test
    fun `keystore that recovers - persists the changes made while it was unavailable`() {
        keystoreAvailable = false
        write(PREFS)
        keystoreAvailable = true

        val stored = write(read(ByteArray(0)))

        assertEquals(PREFS, read(stored, serializer()))
    }

    @Test
    fun `keystore that recovers - is retried and encrypts again`() {
        keystoreAvailable = false
        write(PREFS)
        keystoreAvailable = true

        assertEquals(PREFS, read(write(PREFS)))
    }

    private fun write(
        prefs: Preferences,
        target: EncryptedPreferencesSerializer = serializer,
    ): ByteArray = ByteArrayOutputStream().also { runBlocking { target.writeTo(prefs, it) } }.toByteArray()

    private fun read(
        bytes: ByteArray,
        source: EncryptedPreferencesSerializer = serializer,
    ): Preferences = runBlocking { source.readFrom(bytes.inputStream()) }

    private object ReversingAead : Aead {
        override fun encrypt(
            plaintext: ByteArray,
            associatedData: ByteArray?,
        ): ByteArray = plaintext.reversedArray()

        override fun decrypt(
            ciphertext: ByteArray,
            associatedData: ByteArray?,
        ): ByteArray = ciphertext.reversedArray()
    }

    private companion object {
        val KEY = stringPreferencesKey("token")
        val PREFS = preferencesOf(KEY to "secret-value")
    }
}