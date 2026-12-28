package com.example.mediamanager.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.example.mediamanager.ui.theme.MediaManagerTheme
import kotlinx.coroutines.launch

/** Widget configuration (iOS `UpcomingWidgetConfiguration`): Show Movies and TV Shows / Movies / TV Shows. */
class UpcomingWidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(RESULT_CANCELED, resultValue)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            MediaManagerTheme {
                val scope = rememberCoroutineScope()
                var selected by remember { mutableStateOf(UpcomingWidgetFilter.ALL) }
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        modifier = Modifier.safeDrawingPadding().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Upcoming Releases", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Choose which releases appear in this widget.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Show", style = MaterialTheme.typography.titleSmall)
                        Column(Modifier.selectableGroup()) {
                            UpcomingWidgetFilter.entries.forEach { filter ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(role = Role.RadioButton) { selected = filter }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selected == filter, onClick = null)
                                    Spacer(Modifier.padding(start = 12.dp))
                                    Text(filter.label)
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    val glanceId = GlanceAppWidgetManager(this@UpcomingWidgetConfigActivity)
                                        .getGlanceIdBy(appWidgetId)
                                    UpcomingWidgetStore.setFilter(this@UpcomingWidgetConfigActivity, glanceId, selected)
                                    WidgetUpdater.schedulePeriodic(this@UpcomingWidgetConfigActivity)
                                    WidgetUpdater.requestRefresh(this@UpcomingWidgetConfigActivity)
                                    setResult(RESULT_OK, resultValue)
                                    finish()
                                }
                            }
                        ) { Text("Add Widget") }
                    }
                }
            }
        }
    }
}
