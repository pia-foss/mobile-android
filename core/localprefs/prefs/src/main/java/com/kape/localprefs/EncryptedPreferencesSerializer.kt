package com.kape.localprefs

import android.content.Context
import androidx.datastore.core.Serializer
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.core.emptyPreferences
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import okio.Buffer
import okio.buffer
import okio.source
import java.io.File
import java.io.InputStream
import java.io.OutputStream

@Suppress("RestrictedApi")
internal class EncryptedPreferencesSerializer(
    private val file: File,
    private val buildAead: () -> Aead,
) : Serializer<Preferences> {
    override val defaultValue: Preferences = emptyPreferences()

    private var cachedAead: Aead? = null

    // DataStore edits start from readFrom, not its cache, so without a key the latest data must come back from here
    // or every edit would start from empty and removals would be lost.
    private var unsaved: Preferences? = null

    // Keystore failures can be transient, so a failed build is retried on the next read or write.
    private fun aead(): Aead? =
        cachedAead ?: try {
            buildAead().also { cachedAead = it }
        } catch (e: Exception) {
            null
        }

    override suspend fun readFrom(input: InputStream): Preferences {
        unsaved?.let { return it }
        val bytes = input.readBytes()
        val aead = aead()
        if (bytes.isEmpty() || aead == null) return defaultValue
        return try {
            val decrypted = aead.decrypt(bytes, null)
            PreferencesSerializer.readFrom(decrypted.inputStream().source().buffer())
        } catch (e: Exception) {
            defaultValue
        }
    }

    override suspend fun writeTo(
        t: Preferences,
        output: OutputStream,
    ) {
        // DataStore replaces the file with whatever is written here, so without a key keep the old encrypted
        // bytes instead of wiping them. This session's changes then live only in memory.
        val aead =
            aead() ?: run {
                unsaved = t
                if (file.exists()) output.write(file.readBytes())
                return
            }
        unsaved = null
        val buffer = Buffer()
        PreferencesSerializer.writeTo(t, buffer)
        output.write(aead.encrypt(buffer.readByteArray(), null))
    }
}

internal fun buildKeystoreAead(
    context: Context,
    name: String,
): Aead {
    AeadConfig.register()
    return AndroidKeysetManager
        .Builder()
        .withSharedPref(context, "tink_keyset_$name", "tink_keysets")
        .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
        .withMasterKeyUri("android-keystore://datastore_master_key")
        .build()
        .keysetHandle
        .getPrimitive(Aead::class.java)
}