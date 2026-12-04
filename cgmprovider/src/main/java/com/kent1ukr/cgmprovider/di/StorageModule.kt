package com.kent1ukr.cgmprovider.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room3.Room
import com.kent1ukr.cgmprovider.data.local.dao.GlucoseDao
import com.kent1ukr.cgmprovider.data.local.dao.PatientDao
import com.kent1ukr.cgmprovider.data.local.dao.SessionDao
import com.kent1ukr.cgmprovider.data.repository.GlucoseRepository
import com.kent1ukr.cgmprovider.data.repository.GlucoseRepositoryImpl
import com.kent1ukr.cgmprovider.data.repository.PatientRepository
import com.kent1ukr.cgmprovider.data.repository.PatientRepositoryImpl
import com.kent1ukr.cgmprovider.data.repository.PatientSelection
import com.kent1ukr.cgmprovider.data.local.db.CgmDatabase
import com.kent1ukr.cgmprovider.data.repository.AuthTokenProvider
import com.kent1ukr.cgmprovider.data.repository.RoomSessionRepository
import com.kent1ukr.cgmprovider.data.repository.SessionRepository
import com.kent1ukr.cgmprovider.data.local.CredentialsStore
import com.kent1ukr.cgmprovider.data.local.EncryptedCredentialsStore
import com.kent1ukr.cgmprovider.data.local.crypto.CredentialsCipher
import com.kent1ukr.cgmprovider.data.local.crypto.TinkCredentialsCipher
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

// DataStore requires exactly one instance per file, which the Koin singleton guarantees.
fun provideCredentialsDataStore(context: Context): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile("credentials") },
    )

fun provideDatabase(context: Context): CgmDatabase =
    Room.databaseBuilder<CgmDatabase>(context, CgmDatabase.NAME).build()

fun provideSessionDao(database: CgmDatabase): SessionDao = database.sessionDao()

fun provideGlucoseDao(database: CgmDatabase): GlucoseDao = database.glucoseDao()

fun providePatientDao(database: CgmDatabase): PatientDao = database.patientDao()

val storageModule = module {
    single { create(::provideCredentialsDataStore) }
    single<TinkCredentialsCipher>() bind CredentialsCipher::class
    single<EncryptedCredentialsStore>() bind CredentialsStore::class
    single { create(::provideDatabase) }
    single { create(::provideSessionDao) }
    single { create(::provideGlucoseDao) }
    single { create(::providePatientDao) }
    single<PatientSelection>()
    single<PatientRepositoryImpl>() bind PatientRepository::class
    single<GlucoseRepositoryImpl>() bind GlucoseRepository::class
    single<RoomSessionRepository>() binds arrayOf(SessionRepository::class, AuthTokenProvider::class)
}
