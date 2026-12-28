package com.example.mediamanager.di

import com.example.mediamanager.data.repository.ReleaseRadarRepository
import com.example.mediamanager.data.repository.ReleaseRadarRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Bindings for library features (Release Radar follows). */
@Module
@InstallIn(SingletonComponent::class)
abstract class LibraryModule {

    @Binds
    @Singleton
    abstract fun bindReleaseRadarRepository(impl: ReleaseRadarRepositoryImpl): ReleaseRadarRepository
}
