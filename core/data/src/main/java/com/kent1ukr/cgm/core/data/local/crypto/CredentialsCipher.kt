package com.kent1ukr.cgm.core.data.local.crypto

interface CredentialsCipher {
    fun encrypt(plaintext: ByteArray): ByteArray
    fun decrypt(ciphertext: ByteArray): ByteArray
}
