package com.kent1ukr.glucochart.core.data.local

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kent1ukr.glucochart.core.data.local.crypto.TinkCredentialsCipher
import com.kent1ukr.glucochart.core.domain.model.Credentials
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the real Tink + Android Keystore setup on a device or emulator. */
@RunWith(AndroidJUnit4::class)
class TinkCredentialsStoreDeviceTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun cipherRoundTripsAndKeyPersistsAcrossInstances() {
        val plaintext = "hello".encodeToByteArray()
        val ciphertext = TinkCredentialsCipher(context).encrypt(plaintext)

        assertFalse(ciphertext.contentEquals(plaintext))
        // A new instance loads the same keyset (stored encrypted under the Keystore master key).
        assertArrayEquals(plaintext, TinkCredentialsCipher(context).decrypt(ciphertext))
    }

    @Test
    fun storeSavesEncryptedAndLoadsBack() = runTest {
        val file = context.preferencesDataStoreFile("credentials_device_test")
        file.delete()
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        val store = EncryptedCredentialsStore(dataStore, TinkCredentialsCipher(context))
        val credentials = Credentials("device@example.com", "device-pass")

        store.save(credentials)

        val onDisk = file.readBytes().decodeToString()
        assertFalse(onDisk.contains(credentials.email))
        assertFalse(onDisk.contains(credentials.password))
        assertEquals(credentials, store.load())
        store.clear()
        file.delete()
    }
}
