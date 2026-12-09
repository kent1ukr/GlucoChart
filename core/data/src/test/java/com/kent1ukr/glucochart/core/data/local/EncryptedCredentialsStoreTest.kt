package com.kent1ukr.glucochart.core.data.local

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.kent1ukr.glucochart.core.data.local.crypto.CredentialsCipher
import com.kent1ukr.glucochart.core.domain.model.Credentials
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class EncryptedCredentialsStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    /** Reversible stand-in for Tink (the Keystore isn't available on the JVM). */
    private class XorCipher : CredentialsCipher {
        var failDecrypt = false
        override fun encrypt(plaintext: ByteArray) = plaintext.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
        override fun decrypt(ciphertext: ByteArray): ByteArray {
            if (failDecrypt) throw java.security.GeneralSecurityException("key lost")
            return encrypt(ciphertext)
        }
    }

    private val credentials = Credentials("user@example.com", "s3cr3t-pass")
    private lateinit var file: File

    private fun TestScope.store(cipher: CredentialsCipher = XorCipher()): EncryptedCredentialsStore {
        file = File(tmp.root, "credentials.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        return EncryptedCredentialsStore(dataStore, cipher)
    }

    @Test
    fun `load returns null when nothing is saved`() = runTest {
        assertNull(store().load())
    }

    @Test
    fun `save then load round-trips`() = runTest {
        val store = store()
        store.save(credentials)
        assertEquals(credentials, store.load())
    }

    @Test
    fun `plaintext never reaches the file`() = runTest {
        store().save(credentials)
        val onDisk = file.readBytes().decodeToString()
        assertFalse(onDisk.contains(credentials.email))
        assertFalse(onDisk.contains(credentials.password))
    }

    @Test
    fun `clear removes saved credentials`() = runTest {
        val store = store()
        store.save(credentials)
        store.clear()
        assertNull(store.load())
    }

    @Test
    fun `undecryptable data is dropped instead of crashing`() = runTest {
        val cipher = XorCipher()
        val store = store(cipher)
        store.save(credentials)
        cipher.failDecrypt = true
        assertNull(store.load())
        cipher.failDecrypt = false
        assertNull(store.load()) // it was cleared, not just skipped
    }

    @Test
    fun `toString masks the password`() {
        assertFalse(credentials.toString().contains(credentials.password))
    }
}
