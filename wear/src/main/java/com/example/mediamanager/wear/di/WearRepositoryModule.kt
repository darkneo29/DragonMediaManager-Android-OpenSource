package com.example.mediamanager.wear.di

import com.example.mediamanager.wear.data.repository.WearRadarrRepository
import com.example.mediamanager.wear.data.repository.WearRadarrRepositoryImpl
import com.example.mediamanager.wear.data.repository.WearSettingsRepository
import com.example.mediamanager.wear.data.repository.WearSettingsRepositoryImpl
import com.example.mediamanager.wear.data.repository.WearSonarrRepository
import com.example.mediamanager.wear.data.repository.WearSonarrRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class WearRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindWearSettingsRepository(
        impl: WearSettingsRepositoryImpl
    ): WearSettingsRepository

    @Binds
    @Singleton
    abstract fun bindWearRadarrRepository(
        impl: WearRadarrRepositoryImpl
    ): WearRadarrRepository

    @Binds
    @Singleton
    abstract fun bindWearSonarrRepository(
        impl: WearSonarrRepositoryImpl
    ): WearSonarrRepository
}
