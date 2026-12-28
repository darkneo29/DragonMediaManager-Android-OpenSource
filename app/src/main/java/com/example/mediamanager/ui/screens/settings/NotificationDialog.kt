package com.example.mediamanager.ui.screens.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.BuildConfig
import com.example.mediamanager.alerts.DragonNotifications
import com.example.mediamanager.alerts.DragonPush
import com.example.mediamanager.alerts.pushIssue
import com.example.mediamanager.alerts.showPush
import com.example.mediamanager.ui.components.adaptive.AdaptiveAlertDialog
import com.example.mediamanager.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

@Composable
internal fun NotificationDialog(push: DragonPush, close: () -> Unit) {
    val context = LocalContext.current
    val notifications = remember(context) { DragonNotifications(context) }
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val password by push.password.collectAsStateWithLifecycle("")
    val pending by push.pending.collectAsStateWithLifecycle(false)
    val removing by push.removalPending.collectAsStateWithLifecycle(false)
    val webhook = BuildConfig.PUSH_RELAY_URL + "/webhook"

    fun testDevice() {
        message = if (notifications.showPush(checkNotNull(pushIssue("Test", null)))) {
            "Test posted. Tap the notification to open Activity."
        } else "Allow notifications and the Operations activity channel in Android settings."
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) testDevice() else message = "Notifications are blocked. Check Android settings."
    }

    fun runAction(success: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                withTimeout(30_000) { action() }
                code = ""
                message = success
            } catch (_: TimeoutCancellationException) {
                message = "Push service timed out. Check your connection and try again."
            } catch (e: CancellationException) {
                throw e
            } catch (_: DragonPush.PairingRejected) {
                message = "Registration rejected. Check the pairing code and try again."
            } catch (_: Exception) {
                message = "Could not reach the push service. Check the connection and retry."
            } finally {
                busy = false
            }
        }
    }

    AdaptiveAlertDialog(
        onDismissRequest = { if (!busy) close() },
        title = { Text("Notifications") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Text("Test delivery on this device. Background checks use the rules in Operations Center.")
                TextButton(onClick = {
                    if (Build.VERSION.SDK_INT >= 33 && !notifications.canPostNotifications()) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else testDevice()
                }) { Text("Send test notification") }
                TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }) { Text("Android notification settings") }
                if (message.isNotEmpty()) Text(message)
                if (BuildConfig.PUSH_RELAY_URL.isNotEmpty()) {
                    Text("Radarr and Sonarr push")
                    Text("The relay receives webhook details, including titles and file paths, and stores a device token. Only generic events go to Firebase. Push is separate from scheduled checks and quiet hours.")
                    if (removing) {
                        Text("Push is off on this device. Removal from the relay will retry when connected.")
                    } else if (password.isEmpty()) {
                        OutlinedTextField(
                            value = code, onValueChange = { code = it }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(), label = { Text("Relay pairing code") }
                        )
                        TextButton(enabled = code.isNotBlank() && !busy, onClick = {
                            if (notifications.canPostNotifications()) {
                                runAction("Push enabled.") { push.enable(code.trim()) }
                            } else message = "Allow notifications using the device test first."
                        }) { Text("Enable push") }
                    } else {
                        Text("In Radarr or Sonarr, open Settings → Connect → Webhook. Choose POST, enter username dragon, paste the URL and password, then test and save.")
                        TextButton(onClick = { context.copyWebhook("Webhook URL", webhook) }) { Text("Copy webhook URL") }
                        TextButton(onClick = { context.copyWebhook("Webhook password", password) }) { Text("Copy webhook password") }
                        TextButton(enabled = !busy, onClick = {
                            runAction("Relay accepted the test. Check your notifications.") { push.test() }
                        }) { Text("Test relay") }
                    }
                    if (pending || removing || password.isNotEmpty()) {
                        if (pending) Text("Registration incomplete. Retry pairing or remove this device.")
                        TextButton(enabled = !busy, onClick = {
                            runAction("Registration removed.") { push.disable() }
                        }) { Text(if (removing) "Retry removal" else "Disable push") }
                    }
                    if (busy) Text("Contacting push service…")
                }
            }
        },
        confirmButton = { TextButton(onClick = close, enabled = !busy) { Text("Done") } }
    )
}

private fun Context.copyWebhook(label: String, value: String) {
    val clip = ClipData.newPlainText(label, value)
    clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
}
