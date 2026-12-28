package com.example.mediamanager.domain.actions

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class AutomationAuditEntry(
    val id: String,
    val timestampMillis: Long,
    val source: MediaActionSource,
    val actionId: String,
    val actionName: String,
    val safetyLevel: MediaActionSafetyLevel,
    val parameterSummary: Map<String, Any?>,
    val success: Boolean,
    val message: String
)

interface AutomationAuditRepository {
    val entries: StateFlow<List<AutomationAuditEntry>>
    suspend fun record(request: MediaActionRequest, result: MediaActionResult)
    suspend fun clear()
}

@Singleton
class PersistentAutomationAuditRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val gson: Gson
) : AutomationAuditRepository {
    private val _entries = MutableStateFlow<List<AutomationAuditEntry>>(emptyList())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val entries: StateFlow<List<AutomationAuditEntry>> = _entries.asStateFlow()

    init {
        scope.launch {
            dataStore.data.map { values -> parse(values[HISTORY_KEY]) }
                .collect(_entries::emit)
        }
    }

    override suspend fun record(request: MediaActionRequest, result: MediaActionResult) {
        val entry = AutomationAuditEntry(
            id = UUID.randomUUID().toString(),
            timestampMillis = System.currentTimeMillis(),
            source = request.source,
            actionId = request.metadata.id,
            actionName = request.metadata.displayName,
            safetyLevel = request.metadata.safetyLevel,
            parameterSummary = request.parameterSummary,
            success = result.success,
            message = result.message
        )

        dataStore.edit { values ->
            values[HISTORY_KEY] = gson.toJson((listOf(entry) + parse(values[HISTORY_KEY])).take(MAX_ENTRIES))
        }
    }

    override suspend fun clear() {
        dataStore.edit { values -> values.remove(HISTORY_KEY) }
    }

    private fun parse(json: String?): List<AutomationAuditEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            gson.fromJson(json, object : TypeToken<List<AutomationAuditEntry>>() {}.type)
        } catch (_: JsonSyntaxException) {
            emptyList()
        } catch (_: IllegalStateException) {
            emptyList()
        }
    }

    private companion object {
        const val MAX_ENTRIES = 100
        val HISTORY_KEY = stringPreferencesKey("automation_audit_history")
    }
}
