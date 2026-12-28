package com.example.mediamanager.tasker.di

import com.example.mediamanager.domain.actions.MediaActionExecutor
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Hilt entry point for accessing repositories from the Tasker plugin runner.
 * This is needed because the Tasker plugin library instantiates the runner directly.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface TaskerEntryPoint {
    fun mediaActionExecutor(): MediaActionExecutor
}
