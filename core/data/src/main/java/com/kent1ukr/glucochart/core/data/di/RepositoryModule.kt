package com.kent1ukr.glucochart.core.data.di

import com.kent1ukr.glucochart.core.data.repository.AuthTokenProvider
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepositoryImpl
import com.kent1ukr.glucochart.core.data.repository.LogbookRepository
import com.kent1ukr.glucochart.core.data.repository.LogbookRepositoryImpl
import com.kent1ukr.glucochart.core.data.repository.LoginRepository
import com.kent1ukr.glucochart.core.data.repository.LoginRepositoryImpl
import com.kent1ukr.glucochart.core.data.repository.PatientRepository
import com.kent1ukr.glucochart.core.data.repository.PatientRepositoryImpl
import com.kent1ukr.glucochart.core.data.repository.PatientSelection
import com.kent1ukr.glucochart.core.data.repository.RoomSessionRepository
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

// LogbookRepositoryImpl and PatientSelection need a GlucoseAlertSink, which each app provides (alerts look different
// on a watch and a phone).
val repositoryModule = module {
    single<LoginRepositoryImpl>() bind LoginRepository::class
    single<RoomSessionRepository>() binds arrayOf(SessionRepository::class, AuthTokenProvider::class)
    single<PatientSelection>()
    single<PatientRepositoryImpl>() bind PatientRepository::class
    single<GlucoseRepositoryImpl>() bind GlucoseRepository::class
    single<LogbookRepositoryImpl>() bind LogbookRepository::class
}

val dataModules = listOf(networkModule, storageModule, repositoryModule)
