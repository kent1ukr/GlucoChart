package com.kent1ukr.cgmprovider.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.kent1ukr.cgmprovider.data.local.CredentialsStore
import com.kent1ukr.cgmprovider.data.local.EncryptedCredentialsStore
import com.kent1ukr.cgmprovider.data.local.crypto.CredentialsCipher
import com.kent1ukr.cgmprovider.data.local.crypto.TinkCredentialsCipher
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

// DataStore requires exactly one instance per file, which the Koin singleton guarantees.
fun provideCredentialsDataStore(context: Context): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile("credentials") },
    )

val storageModule = module {
    single { create(::provideCredentialsDataStore) }
    single<TinkCredentialsCipher>() bind CredentialsCipher::class
    single<EncryptedCredentialsStore>() bind CredentialsStore::class
}
