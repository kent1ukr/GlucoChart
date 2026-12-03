package com.kent1ukr.cgmprovider.di

import com.kent1ukr.cgmprovider.provider.repository.LoginApi
//import com.kent1ukr.cgmprovider.provider.repository.local.LocalApi
import org.koin.dsl.module

val localAndroidDatasourceModule = module {
//    single<LoginApi> { LocalApi()}
}