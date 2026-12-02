// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.donnclab.kinetiframe.ai.AiCredentialStore
import com.donnclab.kinetiframe.ai.AiCredentials
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Provider keys, encrypted with an app-only Android Keystore key before they reach preferences.
 * The keystore never leaves the device, so a copied preferences file is not a usable key. If the
 * keystore entry is lost (restore, key reset), the value is unreadable and the user re-enters it;
 * the app never falls back to storing plaintext.
 */
class ApiKeyStore(context: Context) : AiCredentialStore {
    private val preferences = context.applicationContext
        .getSharedPreferences("ai-credentials", Context.MODE_PRIVATE)

    override fun load(): AiCredentials = AiCredentials(
        gemini = read(KEY_GEMINI),
        elevenLabs = read(KEY_ELEVENLABS),
        openAi = read(KEY_OPENAI),
    )

    override fun save(credentials: AiCredentials) {
        write(KEY_GEMINI, credentials.gemini)
        write(KEY_ELEVENLABS, credentials.elevenLabs)
        write(KEY_OPENAI, credentials.openAi)
    }

    private fun read(name: String): String {
        val encoded = preferences.getString(name, null) ?: return ""
        return runCatching { decrypt(encoded) }.getOrDefault("")
    }

    private fun write(name: String, value: String) {
        val clean = value.trim()
        preferences.edit().apply {
            if (clean.isBlank()) remove(name) else putString(name, encrypt(clean))
        }.apply()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        require(bytes.size > IV_SIZE) { "Stored key is truncated" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(128, bytes.copyOfRange(0, IV_SIZE)),
        )
        return String(cipher.doFinal(bytes.copyOfRange(IV_SIZE, bytes.size)), Charsets.UTF_8)
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "kinetiframe.ai.keys"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val KEY_GEMINI = "gemini"
        const val KEY_ELEVENLABS = "elevenlabs"
        const val KEY_OPENAI = "openai"
    }
}
