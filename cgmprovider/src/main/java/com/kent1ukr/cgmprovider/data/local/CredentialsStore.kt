package com.kent1ukr.cgmprovider.data.local

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kent1ukr.cgmprovider.data.local.crypto.CredentialsCipher
import com.kent1ukr.cgmprovider.domain.model.Credentials
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64

interface CredentialsStore {
    suspend fun load(): Credentials?
    suspend fun save(credentials: Credentials)
    suspend fun clear()
}

/**
 * Keeps the user's credentials in a Preferences DataStore. Only ciphertext is written to disk:
 * the credentials are serialized to JSON, encrypted with [cipher] and Base64-encoded.
 */
class EncryptedCredentialsStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: CredentialsCipher,
) : CredentialsStore {

    override suspend fun load(): Credentials? {
        val encoded = dataStore.data.first()[KEY_CREDENTIALS] ?: return null
        return try {
            val plaintext = withContext(Dispatchers.IO) { cipher.decrypt(Base64.decode(encoded)) }
            Json.decodeFromString<Credentials>(plaintext.decodeToString())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // E.g. the Keystore key was lost (app data restored on another device). The stored
            // value can never be decrypted again, so drop it and let the user log in again.
            Log.w(TAG, "Stored credentials could not be decrypted; clearing them", e)
            clear()
            null
        }
    }

    override suspend fun save(credentials: Credentials) {
        val plaintext = Json.encodeToString(credentials).encodeToByteArray()
        val encoded = withContext(Dispatchers.IO) { Base64.encode(cipher.encrypt(plaintext)) }
        dataStore.edit { it[KEY_CREDENTIALS] = encoded }
    }

    override suspend fun clear() {
        dataStore.edit { it.remove(KEY_CREDENTIALS) }
    }

    private companion object {
        const val TAG = "CredentialsStore"
        val KEY_CREDENTIALS = stringPreferencesKey("credentials")
    }
}
