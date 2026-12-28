package com.example.mediamanager.alerts

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.mediamanager.BuildConfig
import com.example.mediamanager.data.local.datastore.SecretCipher
import com.example.mediamanager.data.local.datastore.SecretField
import com.example.mediamanager.data.local.datastore.SecretPreferences
import com.example.mediamanager.domain.model.AlertChannel
import com.example.mediamanager.domain.model.AlertType
import com.example.mediamanager.domain.model.OperationSeverity
import com.example.mediamanager.domain.model.OperationsIssue
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
internal fun digest(value: String) = MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).hex()

internal fun pushIssue(event: String?, service: String?): OperationsIssue? {
    val text = when (event) {
        "Test" -> "Android notifications are working. Tap to open download activity."
        "Grab" -> "A download has started."
        "Download", "Import" -> "An import has completed."
        "Health" -> "A service needs attention."
        "HealthRestored" -> "Service health has recovered."
        "ManualInteractionRequired" -> "An import needs your attention."
        "DownloadFailed" -> "A download failed."
        else -> return null
    }
    val source = service?.takeIf { it == "Radarr" || it == "Sonarr" } ?: "Dragon Media Manager"
    val warning = event in setOf("Health", "ManualInteractionRequired", "DownloadFailed")
    val type = when (event) {
        "Health", "HealthRestored" -> AlertType.ARR_HEALTH
        "DownloadFailed", "ManualInteractionRequired" -> AlertType.DOWNLOAD_FAILURE
        else -> AlertType.DOWNLOAD_COMPLETE
    }
    return OperationsIssue(
        id = "push-$source-$event", type = type,
        severity = if (warning) OperationSeverity.WARNING else OperationSeverity.INFO,
        title = source, message = text, service = source, detectedAtMillis = System.currentTimeMillis()
    )
}

internal fun DragonNotifications.showPush(issue: OperationsIssue): Boolean {
    ensureNotificationChannels()
    val channel = if (issue.severity == OperationSeverity.WARNING) AlertChannel.WARNINGS else AlertChannel.ACTIVITY
    return postNotification(issue, channel)
}

@Singleton
class DragonPush @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: DataStore<Preferences>,
    cipher: SecretCipher
) {
    private val secrets = SecretPreferences(cipher)
    private val lock = Mutex()
    private val base = BuildConfig.PUSH_RELAY_URL
    // A different build's relay must never receive another relay's device secret.
    private val field = SecretField("push_" + digest(base))
    private val active = booleanPreferencesKey("push_active_" + digest(base))
    private val removing = booleanPreferencesKey("push_removing_" + digest(base))
    val removalPending = store.data.map { it[removing] == true }
    private val device = store.data.map { secrets.read(it, field).orEmpty() }
    val password = store.data.map { prefs ->
        if (prefs[active] != true) "" else secrets.read(prefs, field)?.takeIf { it.isNotEmpty() }?.let(::digest).orEmpty()
    }
    val pending = store.data.map { prefs -> prefs[active] != true && prefs[removing] != true && prefs.contains(field.encryptedKey) }
    private val client by lazy {
        OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .callTimeout(15, TimeUnit.SECONDS).build()
    }

    private suspend fun send(request: Request) = withContext(Dispatchers.IO) {
        client.newCall(request).execute().use { response ->
            if (response.code == 401) throw PairingRejected()
            check(response.isSuccessful)
        }
    }

    class PairingRejected : Exception()

    suspend fun enable(code: String) = lock.withLock {
        check(base.isNotEmpty() && code.isNotBlank() && !removalPending.first())
        val secret = device.first().ifEmpty { ByteArray(32).also(SecureRandom()::nextBytes).hex() }
        val messaging = FirebaseMessaging.getInstance()
        val token = messaging.token.await()
        // Save before registering so an interrupted request can be retried or revoked.
        store.edit { secrets.write(it, field, secret) }
        try {
            register(secret, token, code)
            store.edit { it[active] = true }
            messaging.isAutoInitEnabled = true
        } catch (e: PairingRejected) {
            store.edit { secrets.write(it, field, ""); it.remove(active) }
            throw e
        }
    }

    private suspend fun register(secret: String, token: String, code: String?) {
        val request = Request.Builder().url("$base/device")
            .header("Authorization", "Bearer $secret")
            .apply { if (code != null) header("X-Dragon-Pair", code) }
            .put(token.toRequestBody("text/plain".toMediaType())).build()
        send(request)
    }

    suspend fun refresh() = lock.withLock {
        if (removalPending.first()) {
            removeRegistration()
            return@withLock
        }
        val secret = device.first()
        if (secret.isNotBlank() && base.isNotEmpty() && password.first().isNotBlank()) {
            try {
                register(secret, FirebaseMessaging.getInstance().token.await(), null)
            } catch (_: PairingRejected) {
                store.edit { it.remove(active) }
            }
        }
    }

    suspend fun test() = lock.withLock {
        val password = password.first()
        check(password.isNotBlank())
        send(Request.Builder().url("$base/webhook")
            .header("Authorization", Credentials.basic("dragon", password))
            .post("""{"eventType":"Test"}""".toRequestBody("application/json".toMediaType())).build())
    }

    // Deactivate locally before attempting network I/O. A reset also works while offline.
    suspend fun disable(waitForRelay: Boolean = true) = lock.withLock {
        if (base.isBlank()) return@withLock
        if (!store.data.first().contains(field.encryptedKey)) return@withLock
        store.edit {
            it.remove(active)
            it[removing] = true
        }
        schedulePushSync(context)
        FirebaseMessaging.getInstance().isAutoInitEnabled = false
        if (waitForRelay) removeRegistration()
    }

    private suspend fun removeRegistration() {
        val secret = device.first()
        if (secret.isNotBlank()) {
            send(Request.Builder().url("$base/device")
                .header("Authorization", "Bearer $secret").delete().build())
        }
        store.edit {
            secrets.write(it, field, "")
            it.remove(active)
            it.remove(removing)
        }
    }
}

private fun schedulePushSync(context: Context) {
    val work = OneTimeWorkRequestBuilder<PushRefreshWorker>()
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork("dragon-push-refresh", ExistingWorkPolicy.REPLACE, work)
}

class DragonMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        if (BuildConfig.PUSH_RELAY_URL.isNotBlank()) schedulePushSync(this)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        if (BuildConfig.PUSH_RELAY_URL.isBlank()) return
        val password = runBlocking { push().password.first() }
        if (password.isBlank() || digest(password) != message.data["registration"]) return
        val issue = pushIssue(message.data["event"], message.data["service"]) ?: return
        DragonNotifications(this).showPush(issue)
    }
}

private fun Context.push() =
    EntryPointAccessors.fromApplication(applicationContext, AlertsWorkerEntryPoint::class.java).push()

class PushRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        applicationContext.push().refresh()
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        if (runAttemptCount < 5) Result.retry() else Result.failure()
    }
}
