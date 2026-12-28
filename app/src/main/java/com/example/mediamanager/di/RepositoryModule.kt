package com.example.mediamanager.di

import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.RadarrRepositoryImpl
import com.example.mediamanager.data.repository.SabnzbdRepository
import com.example.mediamanager.data.repository.SabnzbdRepositoryImpl
import com.example.mediamanager.data.repository.BazarrRepository
import com.example.mediamanager.data.repository.BazarrRepositoryImpl
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SettingsRepositoryImpl
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.data.repository.SonarrRepositoryImpl
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.data.repository.TmdbRepositoryImpl
import com.example.mediamanager.data.repository.UnraidRepository
import com.example.mediamanager.data.repository.UnraidRepositoryImpl
import com.example.mediamanager.domain.actions.AutomationAuditRepository
import com.example.mediamanager.domain.actions.PersistentAutomationAuditRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        settingsRepositoryImpl: SettingsRepositoryImpl
    ): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindSonarrRepository(
        sonarrRepositoryImpl: SonarrRepositoryImpl
    ): SonarrRepository

    @Binds
    @Singleton
    abstract fun bindRadarrRepository(
        radarrRepositoryImpl: RadarrRepositoryImpl
    ): RadarrRepository

    @Binds
    @Singleton
    abstract fun bindSabnzbdRepository(
        sabnzbdRepositoryImpl: SabnzbdRepositoryImpl
    ): SabnzbdRepository

    @Binds
    @Singleton
    abstract fun bindBazarrRepository(
        bazarrRepositoryImpl: BazarrRepositoryImpl
    ): BazarrRepository

    @Binds
    @Singleton
    abstract fun bindTmdbRepository(
        tmdbRepositoryImpl: TmdbRepositoryImpl
    ): TmdbRepository

    @Binds
    @Singleton
    abstract fun bindUnraidRepository(
        unraidRepositoryImpl: UnraidRepositoryImpl
    ): UnraidRepository

    @Binds
    @Singleton
    abstract fun bindAutomationAuditRepository(
        persistentAutomationAuditRepository: PersistentAutomationAuditRepository
    ): AutomationAuditRepository
}
