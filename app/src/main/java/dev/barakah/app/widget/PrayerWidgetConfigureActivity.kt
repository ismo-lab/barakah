package dev.barakah.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import dev.barakah.app.data.AppPrefs
import dev.barakah.app.data.UiLanguages
import dev.barakah.app.data.UiStrings
import dev.barakah.app.ui.theme.BarakahTheme
import kotlinx.coroutines.launch

/**
 * Per-widget settings for the prayer-times widget. Android launches this on first placement and
 * again from the launcher's reconfigure action. Only the per-widget date toggle lives here.
 */
class PrayerWidgetConfigureActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var glanceId: GlanceId? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val manager = GlanceAppWidgetManager(applicationContext)
        glanceId = manager.getGlanceIdBy(intent ?: Intent())
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || glanceId == null) {
            finish()
            return
        }
        val provider = AppWidgetManager.getInstance(application)
            .getAppWidgetInfo(appWidgetId)
        if (provider != null && provider.provider?.className != PrayerWidgetReceiver::class.java.name) {
            finish()
            return
        }

        val prefs = getSharedPreferences(AppPrefs.FILE, MODE_PRIVATE)
        val language = prefs.getString(AppPrefs.APP_LANG, "ar") ?: "ar"
        UiStrings.setCurrentLanguage(language)
        val layoutDirection = if (UiLanguages.isRtl(language)) LayoutDirection.Rtl else LayoutDirection.Ltr
        enableEdgeToEdge()

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                BarakahTheme {
                    PrayerWidgetConfigureContent()
                }
            }
        }
    }

    @Composable
    private fun PrayerWidgetConfigureContent() {
        val id = glanceId ?: return
        var showDate by rememberSaveable { mutableStateOf(true) }
        var loaded by rememberSaveable { mutableStateOf(false) }
        var saving by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()

        LaunchedEffect(Unit) {
            if (!loaded) {
                try {
                    val state = getAppWidgetState<Preferences>(
                        applicationContext,
                        PreferencesGlanceStateDefinition,
                        id
                    )
                    showDate = state[PrayerWidget.showDateKey] ?: true
                } catch (e: Exception) {
                    Log.e(TAG, "Could not read prayer widget state; using the default", e)
                }
                loaded = true
            }
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(24.dp)
            ) {
                Text(
                    text = UiStrings.of("Prayer times widget"),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = loaded && !saving) { showDate = !showDate }
                        .padding(vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = UiStrings.of("Show date"),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Switch(
                        checked = showDate,
                        onCheckedChange = { showDate = it },
                        enabled = loaded && !saving
                    )
                }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = loaded && !saving,
                    onClick = {
                        saving = true
                        scope.launch {
                            if (saveShowDate(id, showDate)) {
                                setResult(
                                    RESULT_OK,
                                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                )
                                finish()
                            } else {
                                saving = false
                                Toast.makeText(
                                    applicationContext,
                                    UiStrings.of("Could not save"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                ) {
                    Text(UiStrings.of("Done"))
                }
            }
        }
    }

    private suspend fun saveShowDate(id: GlanceId, showDate: Boolean): Boolean {
        return try {
            updateAppWidgetState(applicationContext, id) { state ->
                state[PrayerWidget.showDateKey] = showDate
            }
            try {
                // On first placement the host has not bound the widget yet; the state is already
                // saved for the initial update, so a failed early redraw must not cancel placement.
                PrayerWidget().update(applicationContext, id)
            } catch (e: Exception) {
                Log.w(TAG, "Could not redraw prayer widget now; host will refresh it", e)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Could not save prayer widget date setting", e)
            false
        }
    }

    private companion object {
        const val TAG = "PrayerWidgetConfigure"
    }
}
