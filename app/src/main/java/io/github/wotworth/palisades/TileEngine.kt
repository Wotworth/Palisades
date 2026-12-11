package io.github.wotworth.palisades

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.wotworth.palisades.ui.Direction
import io.github.wotworth.palisades.ui.Layer
import io.github.wotworth.palisades.ui.TileScene
import io.github.wotworth.palisades.ui.TileSize
import io.github.wotworth.palisades.ui.drawPalisadesTile
import java.io.File
import java.time.Instant
import java.time.LocalDate

/** PH1-04: the settings, in the app's private storage. */
class SettingsStore(context: Context) {
    private val p: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun get(): TileSettings = TileSettings(
        direction = runCatching { Direction.valueOf(p.getString("direction", null)!!) }.getOrDefault(Direction.D),
        solsticePaths = p.getBoolean("solsticePaths", true),
        seasonal = p.getBoolean("seasonal", true),
        live = p.getBoolean("live", true),
    )

    fun put(s: TileSettings) {
        p.edit().putString("direction", s.direction.name).putBoolean("solsticePaths", s.solsticePaths)
            .putBoolean("seasonal", s.seasonal).putBoolean("live", s.live).commit()
    }
}

/**
 * PH1-01, PH1-02: everything behind the tile. The state changes at most every quarter hour
 * ([TileModel]); pictures are drawn only when the launcher asks for them, at the exact size it
 * asks for, and kept in the cache until the state changes. Fully offline: the Sun and the
 * horizon are computed here from the bundled terrain data.
 */
class TileEngine(
    private val context: Context,
    private val clock: () -> Instant = { Instant.now() },
) {
    private val prefs = context.getSharedPreferences("tile", Context.MODE_PRIVATE)
    /** Kept apart from the state, which is rewritten whole at each change. */
    private val sizes = context.getSharedPreferences("sizes", Context.MODE_PRIVATE)
    private val settingsStore = SettingsStore(context)
    private val dir get() = File(context.cacheDir, "tile").apply { mkdirs() }

    val horizon: Horizon by lazy { context.assets.open(PalisadesTokens.Viewpoint.HORIZON_ASSET).use { Horizon.parse(it) } }

    /** PH1-02: the day's Sun is computed once per date and kept. */
    private var days: Pair<LocalDate, List<SunDay>>? = null

    @Synchronized
    fun days(date: LocalDate): List<SunDay> = days?.takeIf { it.first == date }?.second ?: run {
        val (jun, dec, eq) = TileModel.referenceDays(date, horizon)
        listOf(SunDay(date, horizon), jun, dec, eq).also { days = date to it }
    }

    fun settings(): TileSettings = settingsStore.get()

    /** Notified when the state changes (the settings page's preview). */
    @Volatile var onChange: (() -> Unit)? = null

    fun saveSettings(s: TileSettings) {
        settingsStore.put(s)
        update()
    }

    /** The state now, moving on to a new one if the quarter hour, day or settings changed. */
    @Synchronized
    fun state(now: Instant = clock()): Pair<TileState, Boolean> {
        val previous = load()
        val day = days(TileModel.dateAt(now))[0]
        val next = TileModel.next(previous, now, day, settings())
        val changed = next != previous
        if (changed) save(next)
        return next to changed
    }

    /** The scene for [state], as the launcher's picture or the settings preview shows it. */
    fun scene(state: TileState, accent: Long, now: Instant = clock()): TileScene {
        val (day, jun, dec, eq) = days(state.date)
        return TileModel.scene(state, day, jun, dec, eq, accent, now)
    }

    /**
     * Brings the state up to date, tells the launcher if it changed, and plans the next look
     * (PH1-02). Called by the scheduled work, the provider and the settings page.
     */
    fun update(): TileState {
        val now = clock()
        val (state, changed) = state(now)
        if (changed) {
            // The launcher's rules (wp-launcher docs/external-tiles.md section 3): draw first, then tell it.
            predraw(state)
            notifyLauncher()
            onChange?.invoke()
        }
        val day = days(state.date)[0]
        Work.schedule(context, TileModel.nextUpdate(now, day, state.settings))
        return state
    }

    fun notifyLauncher() {
        runCatching { context.contentResolver.notifyChange(URI, null) }
    }

    /** The picture of [state] for [tile] at [w] x [h] pixels on [accent], drawn now if not cached. */
    @Synchronized
    fun picture(state: TileState, tile: TileSize, w0: Int, h0: Int, accent: Long, layer: Layer): File {
        val l = PalisadesTokens.Launcher
        val w = w0.coerceIn(l.PICTURE_MIN_PX, l.PICTURE_MAX_PX)
        val h = h0.coerceIn(l.PICTURE_MIN_PX, l.PICTURE_MAX_PX)
        val name = "v${state.version}-${tile.label}-${w}x$h-${java.lang.Long.toHexString(accent and 0xFFFFFFFFL)}-${layer.name.lowercase()}.png"
        val f = File(dir, name)
        if (f.exists()) return f
        val bmp = render(context, scene(state, accent), state.settings, tile, w, h, layer)
        val tmp = File(dir, "$name.tmp")
        tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        tmp.renameTo(f)
        prune(state.version)
        return f
    }

    /** The sizes the launcher has asked for (most recent last), so a new state's pictures are ready before it asks. */
    private fun asked(): List<Triple<TileSize, Int, Int>> = sizes.getString("asked", "")!!.split(';').mapNotNull { e ->
        val p = e.split(':'); if (p.size != 3) return@mapNotNull null
        val t = TileSize.entries.firstOrNull { it.label == p[0] } ?: return@mapNotNull null
        val w = p[1].toIntOrNull() ?: return@mapNotNull null; val h = p[2].toIntOrNull() ?: return@mapNotNull null
        Triple(t, w, h)
    }

    @Synchronized
    fun remember(tile: TileSize, w: Int, h: Int) {
        val e = Triple(tile, w, h)
        val list = (asked() - e + e).takeLast(PalisadesTokens.Launcher.REMEMBERED_SIZES)
        sizes.edit().putString("asked", list.joinToString(";") { "${it.first.label}:${it.second}:${it.third}" }).commit()
    }

    private fun predraw(state: TileState) {
        for ((t, w, h) in asked()) runCatching { picture(state, t, w, h, PalisadesTokens.Colors.ACCENT, Layer.FULL) }
    }

    /** Old states' pictures go at once; this state's keep the newest [PalisadesTokens.Launcher.CACHE_FILES]. */
    private fun prune(version: Long) {
        val files = dir.listFiles().orEmpty()
        files.filter { !it.name.startsWith("v$version-") }.forEach { it.delete() }
        files.filter { it.name.startsWith("v$version-") && it.name.endsWith(".png") }
            .sortedByDescending { it.lastModified() }
            .drop(PalisadesTokens.Launcher.CACHE_FILES).forEach { it.delete() }
    }

    private fun load(): TileState? {
        if (!prefs.contains("date")) return null
        return runCatching {
            TileState(
                date = LocalDate.parse(prefs.getString("date", null)),
                slot = prefs.getString("slot", null)!!,
                dotAt = if (prefs.contains("dotAt")) prefs.getLong("dotAt", 0) else null,
                glideFrom = if (prefs.contains("glideFrom")) prefs.getLong("glideFrom", 0) else null,
                settings = TileSettings(
                    direction = Direction.valueOf(prefs.getString("direction", null)!!),
                    solsticePaths = prefs.getBoolean("solsticePaths", true),
                    seasonal = prefs.getBoolean("seasonal", true),
                    live = prefs.getBoolean("live", true),
                ),
                updatedAt = prefs.getLong("updatedAt", 0),
            )
        }.getOrNull()
    }

    private fun save(s: TileState) {
        prefs.edit().apply {
            clear()
            putString("date", s.date.toString()); putString("slot", s.slot)
            s.dotAt?.let { putLong("dotAt", it) }
            s.glideFrom?.let { putLong("glideFrom", it) }
            putString("direction", s.settings.direction.name)
            putBoolean("solsticePaths", s.settings.solsticePaths); putBoolean("seasonal", s.settings.seasonal); putBoolean("live", s.settings.live)
            putLong("updatedAt", s.updatedAt)
        }.commit()
    }

    companion object {
        val URI: Uri = Uri.parse("content://${PalisadesTokens.Launcher.AUTHORITY}")

        /** PH1-01: draws the tile off-screen into a bitmap (the same code as the mockups and the preview). */
        fun render(context: Context, scene: TileScene, s: TileSettings, tile: TileSize, w: Int, h: Int, layer: Layer): Bitmap {
            val image = ImageBitmap(w, h)
            val density = Density(1f)
            val measurer = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Ltr)
            CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(w.toFloat(), h.toFloat())) {
                drawPalisadesTile(scene, s.look(), tile, measurer, layer)
            }
            return image.asAndroidBitmap()
        }
    }
}

