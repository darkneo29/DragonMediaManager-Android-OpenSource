package com.example.mediamanager.testutil

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.lang.reflect.Proxy
import kotlin.coroutines.intrinsics.startCoroutineUninterceptedOrReturn

class MemoryPreferences : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())
    private val mutex = Mutex()
    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences = mutex.withLock {
        transform(data.value).also { data.value = it }
    }
}

/** Unexpected calls fail so tests cannot silently pass with unimplemented repository methods. */
inline fun <reified T> fakeRepository(crossinline call: (String, Array<out Any?>) -> Any?): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
        call(method.name, args ?: emptyArray())
    } as T

@Suppress("UNCHECKED_CAST")
fun <T> suspendAnswer(args: Array<out Any?>, block: suspend () -> T): Any? =
    block.startCoroutineUninterceptedOrReturn(args.last() as kotlin.coroutines.Continuation<T>)

/** Software-key AES/GCM cipher for tests (production uses the Android Keystore). */
fun testSecretCipher(): com.example.mediamanager.data.local.datastore.SecretCipher {
    val key = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    return com.example.mediamanager.data.local.datastore.AesGcmSecretCipher { key }
}

/** [com.example.mediamanager.data.local.datastore.SettingsDataStore] backed by memory and a test cipher. */
fun testSettingsDataStore(
    preferences: MemoryPreferences = MemoryPreferences()
): com.example.mediamanager.data.local.datastore.SettingsDataStore =
    com.example.mediamanager.data.local.datastore.SettingsDataStore(preferences, testSecretCipher())

/** In-memory library view preferences (layout/sort) for ViewModel tests. */
fun viewPrefs(): com.example.mediamanager.data.local.datastore.LibraryViewPreferences =
    com.example.mediamanager.data.local.datastore.LibraryViewPreferences.inMemory(MemoryPreferences())
