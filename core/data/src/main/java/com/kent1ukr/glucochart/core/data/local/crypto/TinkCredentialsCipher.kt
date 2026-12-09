package com.kent1ukr.glucochart.core.data.local.crypto

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager

/**
 * Creating the keyset touches disk and the Keystore, so it is done lazily on first use;
 * call [encrypt] / [decrypt] off the main thread.
 */
class TinkCredentialsCipher(context: Context) : CredentialsCipher {

    private val appContext = context.applicationContext

    private val aead: Aead by lazy {
        AeadConfig.register()
        AndroidKeysetManager.Builder()
            .withSharedPref(appContext, KEYSET_NAME, KEYSET_PREFS_FILE)
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    override fun encrypt(plaintext: ByteArray): ByteArray = aead.encrypt(plaintext, ASSOCIATED_DATA)

    override fun decrypt(ciphertext: ByteArray): ByteArray = aead.decrypt(ciphertext, ASSOCIATED_DATA)

    private companion object {
        const val KEYSET_NAME = "credentials_keyset"
        const val KEYSET_PREFS_FILE = "glucochart_tink_keysets"
        const val MASTER_KEY_URI = "android-keystore://glucochart_credentials_master_key"

        // Binds ciphertexts to their purpose, so they can't be swapped with other encrypted values.
        val ASSOCIATED_DATA = "glucochart.credentials".encodeToByteArray()
    }
}
