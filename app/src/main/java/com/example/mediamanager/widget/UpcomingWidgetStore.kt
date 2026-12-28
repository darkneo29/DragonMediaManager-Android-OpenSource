package com.example.mediamanager.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState

/**
 * Persists the latest widget snapshot. A global copy lives in SharedPreferences (seed for newly
 * placed widgets); each widget instance also keeps a copy plus its filter in Glance state so
 * recomposition picks up changes.
 */
object UpcomingWidgetStore {
    private const val PREFS = "upcoming_widget"
    private const val KEY_SNAPSHOT = "snapshot"

    val SnapshotKey = stringPreferencesKey("upcoming_snapshot")
    val FilterKey = stringPreferencesKey("upcoming_filter")

    fun hasWidgets(context: Context): Boolean = runCatching {
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, UpcomingWidgetReceiver::class.java))
            .isNotEmpty()
    }.getOrDefault(false)

    fun readGlobal(context: Context): UpcomingWidgetSnapshot? =
        UpcomingWidgetSnapshot.fromJson(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SNAPSHOT, null)
        )

    suspend fun publish(context: Context, snapshot: UpcomingWidgetSnapshot) {
        val json = snapshot.toJson()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_SNAPSHOT, json).apply()
        val manager = GlanceAppWidgetManager(context)
        manager.getGlanceIds(UpcomingWidget::class.java).forEach { id ->
            updateAppWidgetState(context, id) { prefs -> prefs[SnapshotKey] = json }
            UpcomingWidget().update(context, id)
        }
    }

    suspend fun setFilter(context: Context, glanceId: GlanceId, filter: UpcomingWidgetFilter) {
        val seed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SNAPSHOT, null)
        updateAppWidgetState(context, glanceId) { prefs ->
            prefs[FilterKey] = filter.name
            if (prefs[SnapshotKey] == null && seed != null) prefs[SnapshotKey] = seed
        }
        UpcomingWidget().update(context, glanceId)
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
