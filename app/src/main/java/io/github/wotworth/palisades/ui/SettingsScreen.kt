package io.github.wotworth.palisades.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.github.wotworth.palisades.PalisadesTokens.Page
import io.github.wotworth.palisades.TileSettings

/** PH1-04: one line per design, in the order offered (Chris's pick first). */
val DESIGNS = listOf(
    Direction.D to "The whole western view, the same all year, so you see the sunsets move along the cliffs.",
    Direction.A to "Noon to sunset at true scale, with the path continued faintly below the cliffs.",
    Direction.B to "Zoomed in on the last three hours before the Sun goes behind the cliffs.",
    Direction.C to "Like the full afternoon, with the June and December paths.",
)

/**
 * PH1-04: the tile's settings, and nothing else: a preview of the wide tile as it is now, the
 * design, the two switches for what's drawn, and live updates. Every change applies at once.
 */
@Composable
fun SettingsPage(settings: TileSettings, preview: TileScene, version: String, onChange: (TileSettings) -> Unit) {
    val epx = LocalEpx.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        PageTitle("Palisades", "settings")
        Spacer(Modifier.height(epx(Page.PREVIEW_GAP)))
        PalisadesTile(preview, settings.look(), TileSize.WIDE, epx.dpPerEpx, Modifier.padding(start = epx(Page.SIDE)))

        SectionHeader("design")
        for ((d, about) in DESIGNS) {
            val chosen = d == settings.direction
            // The accent marks the chosen design (an on-state), the Metro list picker's way.
            Item(d.title, about, titleColor = if (chosen) Color(Page.PREVIEW_ACCENT.toInt()) else White) {
                if (!chosen) onChange(settings.copy(direction = d))
            }
        }

        SectionHeader("show")
        ToggleItem("Solstice paths", "Faint June and December paths behind today's.", settings.solsticePaths) {
            onChange(settings.copy(solsticePaths = !settings.solsticePaths))
        }
        ToggleItem("Seasonal touches", "Trees, snow, ice and falling leaves that follow the time of year.", settings.seasonal) {
            onChange(settings.copy(seasonal = !settings.seasonal))
        }

        SectionHeader("updates")
        ToggleItem(
            "Live updates",
            if (settings.live) "The Sun moves every 15 minutes until it goes behind the cliffs."
            else "Off: today's path only, drawn once after midnight.",
            settings.live,
        ) { onChange(settings.copy(live = !settings.live)) }

        Item("Version $version", "Offline: no location, no network. The view is from the Hastings-on-Hudson waterfront.")
        Spacer(Modifier.height(epx(Page.BOTTOM)))
    }
}
