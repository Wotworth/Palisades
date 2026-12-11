package io.github.wotworth.palisades

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import io.github.wotworth.palisades.ui.MetroTheme
import io.github.wotworth.palisades.ui.SettingsPage

/** PH1-04: the tile's settings page, opened by tapping the tile (or from the app list). */
class MainActivity : ComponentActivity() {
    private val changes = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            changes.intValue
            val e = engine
            val state = e.state().first
            MetroTheme {
                SettingsPage(state.settings, e.scene(state, PalisadesTokens.Page.PREVIEW_ACCENT), BuildConfig.VERSION_NAME) { s ->
                    e.saveSettings(s)
                    changes.intValue++
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        engine.onChange = { runOnUiThread { changes.intValue++ } }
        engine.update()
        changes.intValue++
    }

    override fun onStop() {
        engine.onChange = null
        super.onStop()
    }
}
