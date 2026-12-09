package com.kent1ukr.glucochart.core.data.local.crypto

interface CredentialsCipher {
    fun encrypt(plaintext: ByteArray): ByteArray
    fun decrypt(ciphertext: ByteArray): ByteArray
}
