package com.example.mediamanager.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.mediamanager.data.local.datastore.AesGcmSecretCipher
import com.example.mediamanager.data.local.datastore.AndroidKeystoreKeyProvider
import com.example.mediamanager.data.local.datastore.SecretCipher
import com.example.mediamanager.util.Constants
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = Constants.DATASTORE_NAME
)

private val Context.operationsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "media_manager_operations"
)

private val Context.unraidPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "media_manager_unraid_preferences"
)

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {

    const val OPERATIONS_DATASTORE = "operations_datastore"
    const val UNRAID_PREFERENCES_DATASTORE = "unraid_preferences_datastore"

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> {
        return context.dataStore
    }

    @Provides
    @Singleton
    @Named(OPERATIONS_DATASTORE)
    fun provideOperationsDataStore(@ApplicationContext context: Context): DataStore<Preferences> {
        return context.operationsDataStore
    }

    @Provides
    @Singleton
    @Named(UNRAID_PREFERENCES_DATASTORE)
    fun provideUnraidPreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> {
        return context.unraidPreferencesDataStore
    }

    /** AES/GCM cipher whose key lives in the Android Keystore (alias `mediamanager_secrets_v1`). */
    @Provides
    @Singleton
    fun provideSecretCipher(): SecretCipher {
        return AesGcmSecretCipher { AndroidKeystoreKeyProvider.getOrCreateKey() }
    }
}
