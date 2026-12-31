package io.github.wotworth.palisades

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.wotworth.palisades.ui.Direction
import io.github.wotworth.palisades.ui.Layer
import io.github.wotworth.palisades.ui.Palette
import io.github.wotworth.palisades.ui.blendImages
import io.github.wotworth.palisades.ui.dotRadius
import io.github.wotworth.palisades.ui.dotTrack
import io.github.wotworth.palisades.ui.DotPoint
import io.github.wotworth.palisades.ui.TileScene
import io.github.wotworth.palisades.ui.TileSize
import io.github.wotworth.palisades.ui.drawPalisadesTile
import io.github.wotworth.palisades.ui.naturalLand
import io.github.wotworth.palisades.ui.naturalLandShade
import io.github.wotworth.palisades.ui.blendAngles
import io.github.wotworth.palisades.ui.shadeMix
import io.github.wotworth.palisades.ui.sunriseGain
import kotlin.math.max
import kotlin.math.min
import io.github.wotworth.palisades.ui.starCatalog
import io.github.wotworth.palisades.ui.starsRead
import io.github.wotworth.palisades.ui.shadeRead
import io.github.wotworth.palisades.ui.shadeTable
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** PH1-04: the settings, in the app's private storage. */
class SettingsStore(context: Context) {
    private val p: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun get(): TileSettings = TileSettings(
        direction = runCatching { Direction.valueOf(p.getString("direction", null)!!) }.getOrDefault(Direction.D),
        solsticePaths = p.getBoolean("solsticePaths", true),
        seasonal = p.getBoolean("seasonal", true),
        live = p.getBoolean("live", true),
        // GFX-08: never chosen (a new install, or an update from a build without the choice): version 2.
        palette = runCatching { Palette.valueOf(p.getString("palette", null)!!) }.getOrDefault(Palette.NATURAL),
    )

    fun put(s: TileSettings) {
        p.edit().putString("direction", s.direction.name).putBoolean("solsticePaths", s.solsticePaths)
            .putBoolean("seasonal", s.seasonal).putBoolean("live", s.live).putString("palette", s.palette.name).commit()
    }
}

/** What the last redraw cost on this phone (the settings page shows it): [pictures] drawn in [ms]. */
data class DrawCost(val pictures: Int, val ms: Long)

/**
 * PH1-01, PH1-02: everything behind the tile. The state changes at most every quarter hour
 * ([TileModel]); pictures are drawn at the exact size the launcher asks for and kept in the cache
 * until the state changes.
 *
 * The launcher's rule (wp-launcher docs/tile-contract.md section 5) is "draw first, then raise the
 * version, then notify", and version 2's pictures take a noticeable part of a second each. So a new
 * state is drawn on [drawer] while the launcher goes on being given the one before, and takes its
 * place ([shown]) only when its pictures are ready. Fully offline: the Sun and the horizon are
 * computed here from the bundled terrain data.
 */
class TileEngine(
    private val context: Context,
    private val drawer: Executor = backgroundDrawer(),
    private val clock: () -> Instant = { Instant.now() },
) {
    private val prefs = context.getSharedPreferences("tile", Context.MODE_PRIVATE)
    /** Kept apart from the state, which is rewritten whole at each change. */
    private val sizes = context.getSharedPreferences("sizes", Context.MODE_PRIVATE)
    private val stats = context.getSharedPreferences("stats", Context.MODE_PRIVATE)
    /** Launcher contract 4: whether the launcher tells this app when the tile is seen, and the pictures it may still show. */
    private val view = context.getSharedPreferences("view", Context.MODE_PRIVATE)
    private val settingsStore = SettingsStore(context)
    private val dir get() = File(context.cacheDir, "tile").apply { mkdirs() }
    /** One picture is drawn at a time. Apart from the state's own lock, so reading the state never waits for a drawing. */
    private val drawLock = Any()
    @Volatile private var drawn = 0
    /** A redraw is waiting on [drawer]: one is enough, since it works out what is due when it starts. */
    private val queued = AtomicBoolean(false)
    /** One `seen` call is worked out at a time; a second waits and then finds the first one's pictures. */
    private val seenLock = Any()

    /**
     * PH1-02 with launcher contract 4 (Chris, 20 Dec, 1a): true once the launcher has said the tile was seen.
     * From then on the tile changes only when it is seen ([seen]): nothing is drawn in the background and no
     * looks are scheduled, apart from a settings change. Until then (an older launcher) the quarter-hour looks go on.
     */
    val onView: Boolean get() = view.getBoolean("on", false)

    val horizon: Horizon by lazy { context.assets.open(PalisadesTokens.Viewpoint.HORIZON_ASSET).use { Horizon.parse(it) } }

    /** PH1-02: the day's Sun is computed once per date and kept. */
    private var days: Pair<LocalDate, List<SunDay>>? = null

    @Synchronized
    fun days(date: LocalDate): List<SunDay> = days?.takeIf { it.first == date }?.second ?: run {
        val (jun, dec, eq) = TileModel.referenceDays(date, horizon)
        listOf(SunDay(date, horizon), jun, dec, eq).also { days = date to it }
    }

    fun settings(): TileSettings = settingsStore.get()

    fun now(): Instant = clock()

    /** Called when a new state has taken the old one's place (the settings page's preview). */
    @Volatile var onChange: (() -> Unit)? = null

    fun saveSettings(s: TileSettings) {
        settingsStore.put(s)
        update()
    }

    /**
     * The state the launcher is being shown: the last one whose pictures were drawn. On first use
     * there is none, and the state at [now] becomes it (its pictures are drawn when first asked for).
     */
    @Synchronized
    fun shown(now: Instant = clock()): TileState =
        load() ?: TileModel.next(null, now, days(TileModel.dateAt(now))[0], settings()).also { save(it) }

    /** The state the tile should show at [now]: [shown] itself (the same object) while nothing has changed. */
    private fun due(shown: TileState, now: Instant): TileState =
        TileModel.next(shown, now, days(TileModel.dateAt(now))[0], settings())

    /** The scene for [state], as the launcher's picture or the settings preview shows it. */
    fun scene(state: TileState, accent: Long, now: Instant = clock()): TileScene {
        val (day, jun, dec, eq) = days(state.date)
        return TileModel.scene(state, day, jun, dec, eq, accent, now)
    }

    /**
     * Brings the tile up to date (PH1-02): if the quarter hour, the day or the settings have moved on,
     * the new state is drawn on [drawer], then takes the old one's place, then the launcher is told.
     * Returns the state shown meanwhile. Called by the scheduled work, the provider and the settings
     * page; quick on any thread. [plan]: also schedule the next look.
     */
    fun update(plan: Boolean = true): TileState {
        val now = clock()
        val shown = shown(now)
        if (wanted(shown, due(shown, now)) && queued.compareAndSet(false, true)) drawer.execute {
            queued.set(false)
            runCatching { publishDue() }
        }
        if (plan) plan(now)
        return shown(now)
    }

    /** PH1-02: schedules the next look. */
    fun plan(now: Instant = clock()) {
        if (onView) Work.cancel(context)
        else Work.schedule(context, TileModel.nextUpdate(now, days(TileModel.dateAt(now))[0], settings(), quarterAtNight = false))
    }

    /**
     * Whether [due] is drawn without being seen. Before launcher contract 4, any change; with it, only a
     * settings change (its rule 3: notify only for changes that don't depend on being watched).
     */
    private fun wanted(shown: TileState, due: TileState): Boolean = due !== shown && (!onView || due.settings != shown.settings)

    /**
     * For the launcher's reads: the state shown. If the time has moved past it (the scheduled look was
     * late, as in the phone's deep sleep), the new one is started on its way; the launcher goes on with
     * the old one and is told when the new one is drawn.
     */
    fun peek(): TileState {
        val now = clock()
        val shown = shown(now)
        if (!wanted(shown, due(shown, now))) return shown
        // Start the drawing, and make sure a scheduled look is on its way to see it through and plan the
        // next (a look already planned, the late one included, is kept).
        update(plan = false)
        Work.ensure(context)
        return shown(now)
    }

    /**
     * On [drawer]: draws the state due now for the tile as it is on Start, then puts it in the old
     * one's place and tells the launcher (the launcher's order: draw, raise the version, notify).
     */
    private fun publishDue() {
        val now = clock()
        val shown = shown(now)
        val due = due(shown, now)
        if (!wanted(shown, due)) return
        runCatching { predraw(due) }
        synchronized(this) { save(due) }
        synchronized(drawLock) { prune(due.version) }
        notifyLauncher()
        onChange?.invoke()
    }

    /**
     * PH1-02, ANI-01, launcher contract 4 section 5b (Chris, 20 Dec): the tile has come on screen, or stayed on
     * it until the time given in /info, showing version [shownVersion] at [tile], [w] x [h]. If the picture due
     * now is another, its glide from the picture shown is drawn at that size and becomes the new version, which is
     * returned once drawn (the launcher waits up to 8 s, and uses a later answer too). Otherwise [shownVersion]
     * comes straight back. A second call meanwhile waits, then finds the first one's pictures.
     */
    fun seen(shownVersion: Long, tile: TileSize, w: Int, h: Int): Long = synchronized(seenLock) {
        if (!onView) { view.edit().putBoolean("on", true).commit(); Work.cancel(context) }
        remember(tile, w, h)
        val now = clock()
        val latest = shown(now)
        val source = if (latest.version == shownVersion) latest else history().firstOrNull { it.version == shownVersion }
        val fresh = TileModel.next(null, now, days(TileModel.dateAt(now))[0], settings())
        if (source != null && source.sameShowing(fresh)) return shownVersion
        // A picture this app no longer knows (from before an update): the launcher swaps to the latest.
        if (source == null && latest.sameShowing(fresh)) return latest.version
        val target = TileModel.seenFrom(source, fresh)
        // Drawn already by a call that ended while this one waited.
        if (latest.sameShowing(target) && latest.glideFromVersion == target.glideFromVersion) return latest.version
        runCatching { predraw(target) }
        synchronized(this) { save(target) }
        synchronized(drawLock) { prune(target.version) }
        onChange?.invoke()
        target.version
    }

    /** The pictures published lately, newest first: a `seen` call names the one the launcher still shows. */
    private fun history(): List<TileState> = view.getString("history", "")!!.split('\n').mapNotNull { decode(it) }

    private fun keep(s: TileState) {
        val list = (listOf(s) + history().filter { it.version != s.version }).take(PalisadesTokens.Launcher.HISTORY)
        view.edit().putString("history", list.joinToString("\n") { encode(it) }).commit()
    }

    /** Waits until the drawing asked for so far is done: the scheduled work must not end before it. */
    fun settle() {
        val done = CountDownLatch(1)
        drawer.execute { done.countDown() }
        done.await(PalisadesTokens.Launcher.SETTLE_SECONDS, TimeUnit.SECONDS)
    }

    fun notifyLauncher() {
        runCatching { context.contentResolver.notifyChange(URI, null) }
    }

    private fun pictureFile(state: TileState, tile: TileSize, w: Int, h: Int, accent: Long, suffix: String) =
        File(dir, "v${state.version}-${tile.label}-${w}x$h-${java.lang.Long.toHexString(accent and 0xFFFFFFFFL)}-$suffix.png")

    private fun write(bmp: Bitmap, f: File) {
        val tmp = File(dir, f.name + ".tmp")
        // A finished picture is opaque and goes through the quick writer; a layer with see-through parts through Android's.
        tmp.outputStream().buffered().use { out -> if (!FastPng.write(bmp, out)) bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        bmp.recycle()
        tmp.renameTo(f)
        drawn++
    }

    /**
     * The picture of [state] for [tile] at [w0] x [h0] pixels on [accent]: the cached one, handed over
     * without waiting for any drawing under way; drawn now if there is none.
     */
    fun picture(state: TileState, tile: TileSize, w0: Int, h0: Int, accent: Long, layer: Layer): File {
        val l = PalisadesTokens.Launcher
        val w = w0.coerceIn(l.PICTURE_MIN_PX, l.PICTURE_MAX_PX)
        val h = h0.coerceIn(l.PICTURE_MIN_PX, l.PICTURE_MAX_PX)
        val f = pictureFile(state, tile, w, h, accent, layer.name.lowercase())
        if (f.exists()) return f
        synchronized(drawLock) {
            if (!f.exists()) {
                write(render(context, scene(state, accent), state.settings, tile, w, h, layer), f)
                trim(state.version)
            }
        }
        return f
    }

    /** The sizes the launcher has asked for (most recent last), so a new state's pictures are ready before it asks. */
    private fun asked(): List<Triple<TileSize, Int, Int>> = sizes.getString("asked", "")!!.split(';').mapNotNull { e ->
        val p = e.split(':'); if (p.size != 3) return@mapNotNull null
        val t = TileSize.entries.firstOrNull { it.label == p[0] } ?: return@mapNotNull null
        val w = p[1].toIntOrNull() ?: return@mapNotNull null; val h = p[2].toIntOrNull() ?: return@mapNotNull null
        Triple(t, w, h)
    }

    /** The size the launcher asked for last: the tile as it is on Start now (one tile per app). */
    fun lastAsked(): Triple<TileSize, Int, Int>? = asked().lastOrNull()

    @Synchronized
    fun remember(tile: TileSize, w: Int, h: Int) {
        val e = Triple(tile, w, h)
        val asked = asked()
        // The usual case, the same tile again (a glide is 21 reads in a row): nothing to write.
        if (asked.lastOrNull() == e) return
        val list = (asked - e + e).takeLast(PalisadesTokens.Launcher.REMEMBERED_SIZES)
        sizes.edit().putString("asked", list.joinToString(";") { "${it.first.label}:${it.second}:${it.third}" }).commit()
    }

    /** Draws [state]'s pictures for the tile as it is on Start (the size asked for last), and notes what that cost. */
    private fun predraw(state: TileState) {
        val t0 = System.nanoTime()
        val before = drawn
        for ((t, w, h) in asked().takeLast(PalisadesTokens.Launcher.PREDRAW_SIZES)) runCatching {
            // The glide first: version 2's ends on the new picture itself, which is then taken from it.
            if (glideFrames(state, t) > 0) glide(state, t, w, h, PalisadesTokens.Colors.ACCENT)
            picture(state, t, w, h, PalisadesTokens.Colors.ACCENT, Layer.FULL)
        }
        val n = drawn - before
        if (n > 0) stats.edit().putInt("pictures", n).putLong("ms", (System.nanoTime() - t0) / 1_000_000).apply()
    }

    /** What the last redraw for the launcher cost, or null before the first. */
    fun lastDrawCost(): DrawCost? = if (stats.contains("ms")) DrawCost(stats.getInt("pictures", 0), stats.getLong("ms", 0)) else null

    /**
     * ANI-01: how many glide pictures [state] has for [tile] (0: none, the picture just changes).
     * Version 2 redraws through the whole day, and glides only while the Sun is in the picture.
     */
    fun glideFrames(state: TileState, tile: TileSize): Int {
        if (state.glideFromVersion == null || state.glideFrom == null) return 0
        if (onView && state.settings.natural) return glideSize(state).first
        val track = track(state, tile, PalisadesTokens.Colors.ACCENT)
        if (track.size < 2) return 0
        if (onView) return glideSize(state).first
        if (state.settings.natural) {
            val m = dotRadius(tile) * PalisadesTokens.Natural.SUN_BLOOM_RADIUS
            if (track.none { it.x > -m && it.x < tile.w + m && it.y > -m && it.y < tile.h }) return 0
        }
        return PalisadesTokens.Animation.GLIDE_FRAMES
    }

    /** ANI-01: how long [state]'s glide plays, in ms. */
    fun glideMs(state: TileState): Long = if (onView) glideSize(state).second else PalisadesTokens.Animation.DURATION_MS

    /**
     * Chris's 2a (20 Dec): a quarter hour's glide is 20 pictures in 1.5 s; the longer since the picture shown,
     * the longer and the more pictures, up to 30 in 5 s for four hours or more.
     */
    private fun glideSize(state: TileState): Pair<Int, Long> {
        val a = PalisadesTokens.Animation
        val quarter = PalisadesTokens.Live.UPDATE_MINUTES / 60.0
        val f = ((TileModel.glideHours(state) - quarter) / (a.GLIDE_LONG_GAP_H - quarter)).coerceIn(0.0, 1.0)
        return Pair(
            a.GLIDE_FRAMES + Math.round(f * (a.GLIDE_FRAMES_MAX - a.GLIDE_FRAMES)).toInt(),
            a.DURATION_MS + Math.round(f * (a.GLIDE_LONG_MS - a.DURATION_MS)),
        )
    }

    private fun track(state: TileState, tile: TileSize, accent: Long): List<DotPoint> =
        dotTrack(scene(state, accent), state.settings.look(), tile, state.glideFrom?.let { Instant.ofEpochMilli(it) }, Instant.ofEpochMilli(state.dotAt ?: 0))

    /**
     * ANI-01: the glide's pictures 1..[glideFrames] at [w0] x [h0], drawn together and cached; the last
     * is the new tile.
     *
     * Version 1: each is the back layer, the dot (eased along its track), the front layer and the fall
     * leaves drifting down.
     *
     * Version 2: the light changes as well as the Sun's place, so each picture is drawn whole for its
     * own moment: sky, Sun, paths and marks. Only the cliffs and river, the slow part, are worked out
     * twice (the glide's first and last moments) and blended between.
     */
    fun glide(state: TileState, tile: TileSize, w0: Int, h0: Int, accent: Long): List<File> {
        val l = PalisadesTokens.Launcher
        val w = w0.coerceIn(l.PICTURE_MIN_PX, l.PICTURE_MAX_PX)
        val h = h0.coerceIn(l.PICTURE_MIN_PX, l.PICTURE_MAX_PX)
        val n = glideFrames(state, tile)
        val files = (1..n).map { pictureFile(state, tile, w, h, accent, "g$it") }
        if (files.all { it.exists() }) return files
        synchronized(drawLock) { if (!files.all { it.exists() }) drawGlide(state, tile, w, h, accent, files) }
        return files
    }

    private fun drawGlide(state: TileState, tile: TileSize, w: Int, h: Int, accent: Long, files: List<File>) {
        val n = files.size
        val scene = scene(state, accent)
        if (state.settings.natural) {
            readTables(context)
            val from = Instant.ofEpochMilli(state.glideFrom!!)
            val look = state.settings.look()
            // Each picture's moment, spread by how much the light changes (night counts nothing, dawn and dusk more than
            // the day; SKY-01: night as the day, up to a cap), eased (see TileModel.glideEase). The cliffs and river are worked out at a few of those moments (the light
            // on them changes through dusk) and blended between the nearest two for each picture.
            val a = PalisadesTokens.Animation
            val span = (scene.now.toEpochMilli() - from.toEpochMilli()).coerceAtLeast(1L)
            val keys = (2 + (span / 3_600_000.0 / a.LAND_KEY_HOURS).toInt()).coerceAtMost(a.LAND_KEYS_MAX)
            val day = days(state.date)[0]
            val hours = TileModel.glideHours(state)
            val sunrise = TileModel.passesSunrise(from, scene.now, day)
            val fractions = (1..n).map { i -> TileModel.glideEase(i.toFloat() / n, hours, sunrise) }
            val moments = TileModel.glideMoments(from, scene.now, fractions, day)
            val keyMoments = TileModel.glideMoments(from, scene.now, (0 until keys).map { it.toFloat() / (keys - 1) }, day)
            // LIT-01 (Chris, 31 Dec: "either illuminated or not vs a drifting line"): between two cliff pictures in
            // which the morning light is coming down the cliffs, each glide picture finds the shadow's edge at its own
            // moment, from the cliffs drawn fully lit and fully shaded, instead of fading one picture into the next.
            val keyPos = keyMoments.map { day.pos(it) }
            val keyEl = keyPos.map { it.elevation }
            val live = PalisadesTokens.Live
            fun sweeping(k: Int) = keyMoments[k].isBefore(day.solarNoon) &&
                max(keyEl[k], keyEl[k + 1]) >= live.RISE_FROM_EL && min(keyEl[k], keyEl[k + 1]) <= live.RISE_TO_EL
            val shades = (0 until keys).map { j ->
                if ((j > 0 && sweeping(j - 1)) || (j < keys - 1 && sweeping(j)))
                    naturalLandShade(if (j == keys - 1) scene else scene.at(keyMoments[j]), look, tile, w) else null
            }
            // The cliffs at each key moment; one drawn lit and shaded is mixed from those (the last is drawn as it is, to the pixel).
            val lands = (0 until keys).map { j ->
                val sh = shades[j]
                if (j == keys - 1) naturalLand(scene, look, tile, w)
                else if (sh != null) shadeMix(sh.lit, sh.shaded, sh.angles, keyEl[j], sunriseGain(keyEl[j], keyPos[j].azimuth))
                else naturalLand(scene.at(keyMoments[j]), look, tile, w)
            }
            val landNew = lands.last()
            files.forEachIndexed { i, f ->
                // SKY-01: each picture but the last shows the stars' trail since the picture before.
                val moment = scene.at(scene.now, from, (i + 1f) / n, moments[i], if (i == n - 1) null else if (i == 0) from else moments[i - 1])
                val p = fractions[i] * (keys - 1)
                val k = p.toInt().coerceAtMost(keys - 2)
                val s0 = shades[k]; val s1 = shades[k + 1]
                val land = if (i == n - 1) landNew
                    else if (s0 != null && s1 != null && sweeping(k)) {
                        val t = p - k
                        val lit = blendImages(s0.lit, s1.lit, t); val shaded = blendImages(s0.shaded, s1.shaded, t)
                        val sp = day.pos(moments[i])
                        shadeMix(lit, shaded, blendAngles(s0.angles, s1.angles, t), sp.elevation, sunriseGain(sp.elevation, sp.azimuth)).also {
                            lit.asAndroidBitmap().recycle(); shaded.asAndroidBitmap().recycle()
                        }
                    } else blendImages(lands[k], lands[k + 1], p - k)
                write(render(context, moment, state.settings, tile, w, h, Layer.FULL, land), f)
                // Each in-between land is used once: give its memory back now, not when Android gets round to it.
                if (land !== landNew) land.asAndroidBitmap().recycle()
            }
            lands.forEach { it.asAndroidBitmap().recycle() }
            shades.forEach { it?.recycle() }
            // The last one is the new tile, to the pixel: keep it as that too.
            val full = pictureFile(state, tile, w, h, accent, Layer.FULL.name.lowercase())
            if (!full.exists()) {
                val tmp = File(dir, full.name + ".tmp")
                files.last().copyTo(tmp, overwrite = true)
                tmp.renameTo(full)
            }
        } else {
            // The back layer over the tile's colour, so every glide picture is opaque like the finished one (see render).
            val back = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { base ->
                val layer = render(context, scene, state.settings, tile, w, h, Layer.BACK)
                android.graphics.Canvas(base).apply { drawColor(accent.toInt() or 0xFF000000.toInt()); drawBitmap(layer, 0f, 0f, null) }
                layer.recycle()
            }
            val front = render(context, scene, state.settings, tile, w, h, Layer.FRONT)
            val leaves = render(context, scene, state.settings, tile, w, h, Layer.LEAVES)
            val track = track(state, tile, accent)
            files.forEachIndexed { i, f -> write(composeGlide(back, front, leaves, track, tile, w / tile.w, (i + 1f) / n), f) }
            back.recycle(); front.recycle(); leaves.recycle()
        }
        trim(state.version)
    }

    /** A new state has taken the old one's place: the old one's pictures go. */
    private fun prune(version: Long) {
        dir.listFiles().orEmpty().filter { !it.name.startsWith("v$version-") }.forEach { it.delete() }
    }

    /** One state's pictures (other sizes and colours asked for meanwhile) keep to the newest [PalisadesTokens.Launcher.CACHE_FILES]. */
    private fun trim(version: Long) {
        dir.listFiles().orEmpty().filter { it.name.startsWith("v$version-") && it.name.endsWith(".png") }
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
                    // A state saved by a build without the choice was version 1.
                    palette = prefs.getString("palette", null)?.let { Palette.valueOf(it) } ?: Palette.ACCENT,
                ),
                updatedAt = prefs.getLong("updatedAt", 0),
                glideFromVersion = if (prefs.contains("glideFromVersion")) prefs.getLong("glideFromVersion", 0) else null,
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
            putString("palette", s.settings.palette.name)
            putLong("updatedAt", s.updatedAt)
            s.glideFromVersion?.let { putLong("glideFromVersion", it) }
        }.commit()
        keep(s)
    }

    private fun encode(s: TileState): String = listOf(
        s.date, s.slot, s.dotAt ?: "", s.glideFrom ?: "", s.settings.direction.name, s.settings.solsticePaths, s.settings.seasonal,
        s.settings.live, s.settings.palette.name, s.updatedAt, s.glideFromVersion ?: "",
    ).joinToString("|")

    private fun decode(line: String): TileState? = runCatching {
        val p = line.split('|')
        TileState(
            date = LocalDate.parse(p[0]), slot = p[1], dotAt = p[2].toLongOrNull(), glideFrom = p[3].toLongOrNull(),
            settings = TileSettings(Direction.valueOf(p[4]), p[5].toBooleanStrict(), p[6].toBooleanStrict(), p[7].toBooleanStrict(), Palette.valueOf(p[8])),
            updatedAt = p[9].toLong(), glideFromVersion = p[10].toLongOrNull(),
        )
    }.getOrNull()

    companion object {
        val URI: Uri = Uri.parse("content://${PalisadesTokens.Launcher.AUTHORITY}")

        /** Draws at once on the calling thread (tests). */
        val DIRECT = Executor { it.run() }

        /** One background thread for the app's drawing, a little below normal priority. */
        fun backgroundDrawer(): Executor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "tile-draw").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }
        }

        /**
         * ANI-01, version 1: one glide picture at [progress] (0..1 of the glide's time; the move is eased
         * out, so most of it is early). [px] is pixels per epx.
         */
        fun composeGlide(back: Bitmap, front: Bitmap, leaves: Bitmap, track: List<DotPoint>, tile: TileSize, px: Float, progress: Float): Bitmap {
            val out = back.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = android.graphics.Canvas(out)
            val eased = 1f - (1f - progress).let { it * it * it }
            if (track.isNotEmpty()) {
                val t0 = track.first().t.toEpochMilli(); val t1 = track.last().t.toEpochMilli()
                val t = t0 + ((t1 - t0) * eased).toLong()
                val i = track.indexOfLast { it.t.toEpochMilli() <= t }.coerceAtLeast(0)
                val a = track[i]; val b = track[minOf(i + 1, track.size - 1)]
                val f = if (b.t == a.t) 0f else (t - a.t.toEpochMilli()).toFloat() / (b.t.toEpochMilli() - a.t.toEpochMilli())
                val x = (a.x + (b.x - a.x) * f) * px; val y = (a.y + (b.y - a.y) * f) * px
                // The dot as the full picture draws it (drawSunDot): a halo, then the disc.
                val r = dotRadius(tile) * px
                val sun = PalisadesTokens.Colors.SUN.toInt()
                val lt = PalisadesTokens.Light
                fun withAlpha(a: Float) = (sun and 0xFFFFFF) or ((a * 255).toInt() shl 24)
                canvas.drawCircle(x, y, r * lt.HALO_RADIUS, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    shader = android.graphics.RadialGradient(x, y, r * lt.HALO_RADIUS,
                        intArrayOf(withAlpha(lt.HALO_ALPHA), withAlpha(lt.HALO_ALPHA * 0.45f), 0), floatArrayOf(0f, 0.35f, 1f), android.graphics.Shader.TileMode.CLAMP)
                })
                canvas.drawCircle(x, y, r, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = sun })
            }
            canvas.drawBitmap(front, 0f, 0f, null)
            canvas.drawBitmap(leaves, 0f, -PalisadesTokens.Animation.LEAF_DRIFT_EPX * px * (1f - eased), null)
            return out
        }

        /**
         * PH1-01: draws the tile off-screen into a bitmap (the same code as the mockups). [land] is
         * version 2's cliffs and river when they have been worked out already (the glide).
         */
        /** SKY-01, LIT-01: reads the stars and the hills' shadow from the app's assets, once. */
        fun readTables(context: Context) {
            if (!starsRead) {
                starCatalog = runCatching { context.assets.open(PalisadesTokens.Stars.ASSET).use { Stars.parse(it) } }.getOrDefault(emptyList())
                starsRead = true
            }
            if (!shadeRead) {
                shadeTable = runCatching { context.assets.open(PalisadesTokens.Shade.ASSET).use { Shade.parse(it) } }.getOrNull()
                shadeRead = true
            }
        }

        fun render(context: Context, scene: TileScene, s: TileSettings, tile: TileSize, w: Int, h: Int, layer: Layer, land: ImageBitmap? = null): Bitmap {
            readTables(context)
            val image = ImageBitmap(w, h)
            val density = Density(1f)
            val measurer = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Ltr)
            CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(w.toFloat(), h.toFloat())) {
                // The launcher's pictures are opaque (its tile-contract.md, section 4). Where two soft edges share a row of
                // pixels, as version 1's waterline does at sizes that aren't a whole number of pixels to the epx, the tile's
                // colour shows through instead of a faintly see-through line.
                if (layer == Layer.FULL) drawRect(Color(scene.accent.toInt()).copy(alpha = 1f))
                drawPalisadesTile(scene, s.look(), tile, measurer, layer, land)
            }
            return image.asAndroidBitmap()
        }
    }
}
