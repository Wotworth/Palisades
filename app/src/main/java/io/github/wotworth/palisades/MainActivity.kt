package io.github.wotworth.palisades

import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import io.github.wotworth.palisades.ui.Layer
import io.github.wotworth.palisades.ui.LocalEpx
import io.github.wotworth.palisades.ui.MetroTheme
import io.github.wotworth.palisades.ui.SettingsPage
import io.github.wotworth.palisades.ui.TileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** PH1-04: the tile's settings page, opened by tapping the tile (or from the app list). */
class MainActivity : ComponentActivity() {
    private val changes = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            changes.intValue
            val e = engine
            // What the launcher is shown now; a change made here follows when its picture is drawn.
            val state = e.shown()
            MetroTheme {
                // The preview is the launcher's own picture of the wide tile, drawn off the main thread
                // (version 2 takes a noticeable part of a second); the last one stays up meanwhile.
                val epx = LocalEpx.current
                val w = with(LocalDensity.current) { epx(TileSize.WIDE.w).roundToPx() }
                val h = with(LocalDensity.current) { epx(TileSize.WIDE.h).roundToPx() }
                val preview by produceState<ImageBitmap?>(null, state.version, w, h) {
                    val drawn = withContext(Dispatchers.Default) {
                        runCatching {
                            // Overtaken already: the newer state's own preview is on its way.
                            if (e.shown().version != state.version) return@runCatching null
                            BitmapFactory.decodeFile(e.picture(state, TileSize.WIDE, w, h, PalisadesTokens.Page.PREVIEW_ACCENT, Layer.FULL).path)?.asImageBitmap()
                        }.getOrNull()
                    }
                    if (drawn != null) value = drawn
                }
                SettingsPage(e.settings(), preview, BuildConfig.VERSION_NAME, e.lastDrawCost()) { s ->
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
