package com.example.mediamanager.alerts

import com.example.mediamanager.data.repository.OperationsRepository
import com.example.mediamanager.data.repository.SettingsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AlertsWorkerEntryPoint {
    fun push(): DragonPush
    fun settingsRepository(): SettingsRepository
    fun operationsRepository(): OperationsRepository
}
