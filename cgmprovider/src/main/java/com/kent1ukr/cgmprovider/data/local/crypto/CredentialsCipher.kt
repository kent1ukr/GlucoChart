package com.kent1ukr.cgmprovider.data.local.crypto

/** Symmetric authenticated encryption used for data at rest. */
interface CredentialsCipher {
    fun encrypt(plaintext: ByteArray): ByteArray
    fun decrypt(ciphertext: ByteArray): ByteArray
}
