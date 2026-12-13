package io.github.wotworth.palisades.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import io.github.wotworth.palisades.DrawCost
import io.github.wotworth.palisades.PalisadesTokens.Page
import io.github.wotworth.palisades.TileSettings
import java.util.Locale

/** GFX-08: the two looks, in the order offered (Chris's default first). */
val LOOKS = listOf(
    Triple(Palette.NATURAL, "Natural colours", "A sky that follows the Sun from dawn to night, and the Palisades' own rock, woods and river."),
    Triple(Palette.ACCENT, "Tile colour", "The green tile: the sky in the tile's colour, the cliffs a darker shade of it."),
)

/** PH1-04: one line per design, in the order offered (Chris's pick first). */
val DESIGNS = listOf(
    Direction.D to "The whole western view, the same all year, so you see the sunsets move along the cliffs.",
    Direction.A to "Noon to sunset at true scale, with the path continued faintly below the cliffs.",
    Direction.B to "Zoomed in on the last three hours before the Sun goes behind the cliffs.",
    Direction.C to "Like the full afternoon, with the June and December paths.",
)

/** What the last redraw cost on this phone, for the bottom line: "21 pictures in 1.8 s". */
internal fun costLine(cost: DrawCost): String {
    val time = if (cost.ms >= 1000) String.format(Locale.US, "%.1f s", cost.ms / 1000.0) else String.format(Locale.US, "%.2f s", cost.ms / 1000.0)
    return "Last redraw: ${cost.pictures} ${if (cost.pictures == 1) "picture" else "pictures"} in $time."
}

/**
 * PH1-04: the tile's settings, and nothing else: the wide tile as it is now ([preview], the same picture
 * the launcher gets, or an empty tile while it is being drawn), the look, the design, the two switches
 * for what's drawn, and live updates. Every change applies at once.
 */
@Composable
fun SettingsPage(settings: TileSettings, preview: ImageBitmap?, version: String, cost: DrawCost? = null, onChange: (TileSettings) -> Unit) {
    val epx = LocalEpx.current
    val accent = Color(Page.PREVIEW_ACCENT.toInt())
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        PageTitle("Palisades", "settings")
        Spacer(Modifier.height(epx(Page.PREVIEW_GAP)))
        val tile = Modifier.padding(start = epx(Page.SIDE)).size(epx(TileSize.WIDE.w), epx(TileSize.WIDE.h))
        if (preview != null) Image(preview, "The tile as it is now", tile, contentScale = ContentScale.FillBounds)
        else Box(tile.background(Color(Page.PREVIEW_EMPTY.toInt())))

        SectionHeader("look")
        for ((p, title, about) in LOOKS) {
            val chosen = p == settings.palette
            // The accent marks the chosen one (an on-state), the Metro list picker's way.
            Item(title, about, titleColor = if (chosen) accent else White) {
                if (!chosen) onChange(settings.copy(palette = p))
            }
        }

        SectionHeader("design")
        for ((d, about) in DESIGNS) {
            val chosen = d == settings.direction
            Item(d.title, about, titleColor = if (chosen) accent else White) {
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
            when {
                settings.live && settings.natural -> "A new picture every 15 minutes from first light until dark, and one for the night."
                settings.live -> "The Sun moves every 15 minutes until it goes behind the cliffs."
                settings.natural -> "Off: one picture a day in morning light, drawn after midnight."
                else -> "Off: today's path only, drawn once after midnight."
            },
            settings.live,
        ) { onChange(settings.copy(live = !settings.live)) }

        Item(
            "Version $version",
            "Offline: no location, no network. The view is from the Hastings-on-Hudson waterfront." + (cost?.let { " " + costLine(it) } ?: ""),
        )
        Spacer(Modifier.height(epx(Page.BOTTOM)))
    }
}
