package com.kent1ukr.glucochart.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room3.Room
import com.kent1ukr.glucochart.core.data.local.dao.GlucoseDao
import com.kent1ukr.glucochart.core.data.local.dao.PatientDao
import com.kent1ukr.glucochart.core.data.local.dao.SessionDao
import com.kent1ukr.glucochart.core.data.local.db.GlucoChartDatabase
import com.kent1ukr.glucochart.core.data.local.CredentialsStore
import com.kent1ukr.glucochart.core.data.local.DataStoreDisclaimerStore
import com.kent1ukr.glucochart.core.data.local.DisclaimerStore
import com.kent1ukr.glucochart.core.data.local.EncryptedCredentialsStore
import com.kent1ukr.glucochart.core.data.local.crypto.CredentialsCipher
import com.kent1ukr.glucochart.core.data.local.crypto.TinkCredentialsCipher
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

// DataStore requires exactly one instance per file, which the Koin singleton guarantees.
fun provideCredentialsDataStore(context: Context): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile("credentials") },
    )

fun provideDatabase(context: Context): GlucoChartDatabase =
    Room.databaseBuilder<GlucoChartDatabase>(context, GlucoChartDatabase.NAME).build()

fun provideSessionDao(database: GlucoChartDatabase): SessionDao = database.sessionDao()

fun provideGlucoseDao(database: GlucoChartDatabase): GlucoseDao = database.glucoseDao()

fun providePatientDao(database: GlucoChartDatabase): PatientDao = database.patientDao()

val storageModule = module {
    single { create(::provideCredentialsDataStore) }
    single<TinkCredentialsCipher>() bind CredentialsCipher::class
    single<EncryptedCredentialsStore>() bind CredentialsStore::class
    single<DataStoreDisclaimerStore>() bind DisclaimerStore::class
    single { create(::provideDatabase) }
    single { create(::provideSessionDao) }
    single { create(::provideGlucoseDao) }
    single { create(::providePatientDao) }
}
