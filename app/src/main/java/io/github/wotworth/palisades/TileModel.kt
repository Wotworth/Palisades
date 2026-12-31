package io.github.wotworth.palisades

import io.github.wotworth.palisades.ui.Direction
import io.github.wotworth.palisades.ui.Look
import io.github.wotworth.palisades.ui.Palette
import io.github.wotworth.palisades.ui.TileScene
import io.github.wotworth.palisades.ui.pathStart
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** PH1-04: what Chris sets on the tile's settings page. */
data class TileSettings(
    val direction: Direction = Direction.D,
    val solsticePaths: Boolean = true,
    val seasonal: Boolean = true,
    val live: Boolean = true,
    /** GFX-08 (Chris, 13 Dec): version 2, natural colours, is the default; version 1 is the tile colour. */
    val palette: Palette = Palette.NATURAL,
) {
    val natural: Boolean get() = palette == Palette.NATURAL

    /** The direction's look with the switches applied. */
    fun look(): Look = Look.of(direction).copy(solsticePaths = solsticePaths, seasonal = seasonal, palette = palette)
}

/**
 * PH1-02: what the tile shows now. The picture only changes when [date], [slot] or [settings]
 * change, so the launcher reloads it at most every quarter hour.
 *
 * Both versions:
 * - [slot] "day": live updates off; the path and crossing, no Sun.
 *
 * Version 1 (the tile colour), whose picture only changes while the Sun's dot moves:
 * - "before": before the drawn path starts; the path and crossing, no dot yet.
 * - "dot-N": the N-th quarter hour of the day while the Sun is up in the drawn path; the dot at [dotAt].
 * - "set": the Sun has gone behind the Palisades; the set marker, no dot.
 *
 * Version 2 (natural colours), whose sky and light change all day:
 * - "night-am", "night-pm": the Sun more than 18 degrees down, before dawn or after dusk: one night
 *   picture each (the evening's has the set marker).
 * - "sky-N": the N-th quarter hour from first light until the Sun goes behind the Palisades; the
 *   light, and the Sun when it is in view, as at [dotAt].
 * - "dusk-N": the same from then until dark, with the set marker.
 */
data class TileState(
    val date: LocalDate,
    val slot: String,
    /** Epoch ms of the moment shown (the time of this quarter hour's update); null when the picture has none. */
    val dotAt: Long?,
    /** ANI-01: epoch ms of the moment shown before this one (same day, one step back), for the glide; null: no glide. */
    val glideFrom: Long?,
    val settings: TileSettings,
    val updatedAt: Long,
    /**
     * ANI-01: the version of the picture the glide starts from (the one shown before), or null without a glide.
     * The launcher plays the glide only from that picture.
     */
    val glideFromVersion: Long? = null,
) {
    /**
     * Changes whenever the picture or its glide changes. PH1-02 (Chris, 21 Dec: the tile jumped after hours away): worked
     * out from the values' text, never from Kotlin's hashCode, whose value for the look's switches (enums) is new in each
     * process. Android restarts the app while it isn't in use, and the launcher's picture then matched no version this
     * app knew, so it swapped without a glide.
     */
    val version: Long get() = java.util.zip.CRC32().run {
        update(listOf(date, slot, dotAt, settings.direction.name, settings.solsticePaths, settings.seasonal, settings.live,
            settings.palette.name, glideFromVersion).joinToString("|").toByteArray(Charsets.UTF_8))
        value
    }

    fun sameShowing(o: TileState?) = o != null && o.date == date && o.slot == slot && o.settings == settings
}

/** PH1-02: the update rules, without Android (unit-tested). */
object TileModel {
    val zone: ZoneId = ZoneId.of(PalisadesTokens.Viewpoint.ZONE)
    private val quarterS = PalisadesTokens.Live.UPDATE_MINUTES * 60
    private const val NIGHT_EL = PalisadesTokens.Natural.NIGHT_EL

    fun dateAt(now: Instant): LocalDate = now.atZone(zone).toLocalDate()

    private fun quarter(now: Instant) = now.atZone(zone).toLocalTime().toSecondOfDay() / quarterS
    private val riseS = PalisadesTokens.Live.RISE_UPDATE_MINUTES * 60

    /** LIT-01: in the morning, the minutes in which the sunlight is coming down the cliffs (PalisadesTokens.Live.RISE_FROM_EL to _TO_EL). */
    fun rising(t: Instant, day: SunDay): Boolean {
        if (!t.isBefore(day.solarNoon)) return false
        val el = day.pos(t).elevation
        return el >= PalisadesTokens.Live.RISE_FROM_EL && el <= PalisadesTokens.Live.RISE_TO_EL
    }

    /** The slot for [now] (see [TileState]). */
    fun slot(now: Instant, day: SunDay, s: TileSettings): String = when {
        !s.live -> "day"
        s.natural -> when {
            // SKY-01 (22 Dec): the stars turn all night, so the night has quarter hours too ("night-am" and
            // "night-pm", one picture each, came before; [moment] still reads them).
            day.pos(now).elevation < NIGHT_EL -> "night-" + quarter(now)
            // LIT-01: the morning light coming down the cliffs moves on every few minutes.
            rising(now, day) -> "sky-r" + now.atZone(zone).toLocalTime().toSecondOfDay() / riseS
            now.isBefore(day.behindCliffs) -> "sky-" + quarter(now)
            else -> "dusk-" + quarter(now)
        }
        now.isBefore(pathStart(day, s.direction)) -> "before"
        now.isBefore(day.behindCliffs) -> "dot-" + quarter(now)
        else -> "set"
    }

    /** The Sun moves in these slots, so the tile can glide from one to the next. */
    private fun moving(slot: String) = slot.startsWith("dot-") || slot.startsWith("sky-")

    /**
     * The state at [now], given the one shown before ([previous]): unchanged while the slot is the same;
     * otherwise a new one, gliding from the previous moment if the Sun was up then too, today, with the
     * same settings, and that moment is no more than one step back (a longer gap is caught up in one
     * picture, without a glide).
     */
    fun next(previous: TileState?, now: Instant, day: SunDay, s: TileSettings): TileState {
        val slot = slot(now, day, s)
        val candidate = TileState(day.date, slot, null, null, s, now.toEpochMilli())
        if (candidate.sameShowing(previous)) return previous!!
        val timed = moving(slot) || slot.startsWith("dusk-") || slot.startsWith("night-")
        val from = previous?.takeIf {
            moving(slot) && moving(it.slot) && it.date == day.date && it.dotAt != null && it.settings == s &&
                now.toEpochMilli() - it.dotAt <= PalisadesTokens.Animation.GLIDE_MAX_GAP_S * 1000
        }?.dotAt
        return candidate.copy(dotAt = if (timed) now.toEpochMilli() else null, glideFrom = from, glideFromVersion = from?.let { previous.version })
    }

    /**
     * PH1-02, ANI-01 with launcher contract 4 (Chris, 20 Dec): the tile changes only when it is seen, and glides
     * from the picture last seen, [source], to [target], the one due now. Returns the moment the glide starts from,
     * or null when the picture just changes: other settings (a settings change is not a glide), live updates off,
     * or nothing to move between. Version 2 glides through the whole day, night and dusk included; a picture from an
     * earlier day starts from today's dark sky before first light (Chris's 3a). Version 1 glides the Sun dot along
     * today's path only.
     */
    fun glideStart(source: TileState, target: TileState): Instant? {
        val s = target.settings
        if (source.settings != s || !s.live) return null
        val from = if (s.natural) when {
            source.date == target.date -> moment(source)
            // SKY-01 (22 Dec): last night's sky goes on turning into this morning's, so no jump between them.
            source.date == target.date.minusDays(1) && source.slot.startsWith("night-") -> moment(source)
            else -> startOfNight(target.date)
        } else source.dotAt?.takeIf { source.date == target.date }?.let { Instant.ofEpochMilli(it) }
        val to = if (s.natural) moment(target) else target.dotAt?.let { Instant.ofEpochMilli(it) }
        if (from == null || to == null || !from.isBefore(to)) return null
        return from
    }

    /** The state [target] gliding from [source], or [target] alone without a glide (see [glideStart]). */
    fun seenFrom(source: TileState?, target: TileState): TileState {
        val from = source?.let { glideStart(it, target) }
        return target.copy(glideFrom = from?.toEpochMilli(), glideFromVersion = from?.let { source.version })
    }

    /** How far a glide moves in time, in hours (0 without one). */
    fun glideHours(state: TileState): Double {
        val from = state.glideFrom ?: return 0.0
        val to = (if (state.settings.natural) moment(state) else state.dotAt?.let { Instant.ofEpochMilli(it) }) ?: return 0.0
        return (to.toEpochMilli() - from) / 3_600_000.0
    }

    /** Version 2: the moment [state]'s light is taken at (see [scene]). */
    fun moment(state: TileState): Instant? {
        state.dotAt?.let { return Instant.ofEpochMilli(it) }
        return when (state.slot) {
            "night-am" -> startOfNight(state.date)
            "night-pm" -> state.date.plusDays(1).atStartOfDay(zone).toInstant().minusSeconds(60)
            else -> null
        }
    }

    /**
     * ANI-01, version 2 (Chris, 21 Dec: "a smooth animation, including a smooth transition from daylight to twilight to
     * night time"): the moments a glide's pictures show, at [fractions] (0..1) of the way from [from] to [to] on [day].
     * The way is measured by how much the light changes, not by the clock: full night (the Sun more than 18 degrees
     * down) counts as the day does, up to [PalisadesTokens.Animation.GLIDE_NIGHT_WEIGHT_MAX] minutes in all (SKY-01,
     * the stars turn), dawn and dusk (the Sun below [PalisadesTokens.Animation.GLIDE_TWILIGHT_TOP_EL])
     * [PalisadesTokens.Animation.GLIDE_TWILIGHT_WEIGHT] times as much as the day. Fraction 1 is [to] itself.
     */
    fun glideMoments(from: Instant, to: Instant, fractions: List<Float>, day: SunDay): List<Instant> {
        val a = PalisadesTokens.Animation
        val span = to.toEpochMilli() - from.toEpochMilli()
        if (span <= 0) return fractions.map { to }
        val steps = PalisadesTokens.Animation.GLIDE_WEIGHT_STEPS
        fun t(i: Int) = from.toEpochMilli() + span * i / steps
        val stepMin = span / steps / 60_000.0
        val el = DoubleArray(steps) { i -> day.pos(Instant.ofEpochMilli((t(i) + t(i + 1)) / 2)).elevation }
        // SKY-01: the night's stars turn, so it counts, but all of it together no more than GLIDE_NIGHT_WEIGHT_MAX.
        val nightMin = el.count { it < NIGHT_EL } * stepMin
        val nightW = if (nightMin > a.GLIDE_NIGHT_WEIGHT_MAX) a.GLIDE_NIGHT_WEIGHT_MAX / nightMin else 1.0
        // LIT-01: the minutes in which the morning light comes down the cliffs count most.
        val noon = day.solarNoon.toEpochMilli()
        fun weight(i: Int): Double = stepMin * when {
            el[i] < NIGHT_EL -> nightW
            t(i) < noon && el[i] >= PalisadesTokens.Live.RISE_FROM_EL && el[i] <= PalisadesTokens.Live.RISE_TO_EL -> a.GLIDE_RISE_WEIGHT
            el[i] < a.GLIDE_TWILIGHT_TOP_EL -> a.GLIDE_TWILIGHT_WEIGHT
            else -> 1.0
        }
        val cum = DoubleArray(steps + 1)
        for (i in 1..steps) cum[i] = cum[i - 1] + weight(i - 1)
        val total = cum[steps]
        return fractions.map { f ->
            if (f >= 1f) return@map to
            // All night (nothing changes): by the clock.
            if (total <= 0.0) return@map Instant.ofEpochMilli(from.toEpochMilli() + (span * f.coerceAtLeast(0f)).toLong())
            val goal = total * f.coerceAtLeast(0f)
            // The step where the light has changed by [goal], and a straight line within it.
            var i = 1
            while (i < steps && cum[i] < goal) i++
            val w = cum[i] - cum[i - 1]
            val x = if (w > 0) ((goal - cum[i - 1]) / w).coerceIn(0.0, 1.0) else 1.0
            Instant.ofEpochMilli(t(i - 1) + ((t(i) - t(i - 1)) * x).toLong())
        }
    }

    /**
     * ANI-01: how far (0..1) a glide's picture at [p] (0..1 of its playing time) is along its way. A glide of up to
     * [PalisadesTokens.Animation.GLIDE_EASE_INOUT_H] hours eases out (quick start, gentle stop); a longer one, which may
     * start among turning stars, eases in and out (SKY-01, 22 Dec), and so does one through the minutes the morning light
     * comes down the cliffs ([sunrise], LIT-01, 31 Dec: an ease-out spent the whole of it in the first few pictures).
     */
    fun glideEase(p: Float, hours: Double, sunrise: Boolean = false): Float {
        val q = p.coerceIn(0f, 1f)
        return if (sunrise || hours > PalisadesTokens.Animation.GLIDE_EASE_INOUT_H) ((1 - kotlin.math.cos(Math.PI * q)) / 2).toFloat()
        else 1f - (1f - q).let { it * it * it }
    }

    /** LIT-01: whether the time from [from] to [to] passes through the minutes the morning light comes down the cliffs ([rising]). */
    fun passesSunrise(from: Instant, to: Instant, day: SunDay): Boolean {
        var t = from
        while (!t.isAfter(to)) { if (rising(t, day)) return true; t = t.plusSeconds(60) }
        return rising(to, day)
    }

    private fun startOfNight(date: LocalDate): Instant = date.atStartOfDay(zone).toInstant().plusSeconds(60)

    /**
     * When the tile next needs a look. Version 1: the path's start, the next quarter hour, just after
     * the Sun goes behind, or after midnight. Version 2: first light, then every quarter hour (and just
     * after the Sun goes behind) until dark, then after midnight.
     */
    fun nextUpdate(now: Instant, day: SunDay, s: TileSettings, quarterAtNight: Boolean = true): Instant {
        val midnight = day.date.plusDays(1).atStartOfDay(zone).toInstant().plusSeconds(PalisadesTokens.Live.AFTER_MIDNIGHT_S)
        if (!s.live) return midnight
        val sod = now.atZone(zone).toLocalTime().toSecondOfDay().toLong()
        val quarter = now.plusSeconds(quarterS - sod % quarterS)
        val afterBehind = day.behindCliffs.plusSeconds(PalisadesTokens.Live.AFTER_BEHIND_S)
        if (s.natural) {
            // SKY-01: while the tile is on screen the stars turn each quarter hour. Without the launcher's "seen"
            // ([quarterAtNight] false: background looks) the night is still one look before first light, one after midnight.
            if (day.pos(now).elevation < NIGHT_EL) return if (quarterAtNight) quarter
                else if (now.isBefore(day.solarNoon)) firstLight(now, day) else midnight
            val next = minOf(quarter, if (now.isBefore(afterBehind)) afterBehind else midnight)
            // LIT-01: every few minutes while the light comes down the cliffs, from the minute it starts.
            if (rising(now, day)) return minOf(next, now.plusSeconds(riseS - sod % riseS))
            var t = now.plusSeconds(60 - sod % 60)
            while (t.isBefore(next)) { if (rising(t, day)) return t; t = t.plusSeconds(60) }
            return next
        }
        val start = pathStart(day, s.direction)
        if (now.isBefore(start)) return start
        if (now.isBefore(afterBehind)) return minOf(quarter, afterBehind)
        return midnight
    }

    /** Version 2: the minute before noon in which the Sun comes within 18 degrees of the horizon (the start of dawn). */
    private fun firstLight(now: Instant, day: SunDay): Instant {
        var t = now.plusSeconds(60 - now.epochSecond % 60)
        while (t.isBefore(day.solarNoon) && day.pos(t).elevation < NIGHT_EL) t = t.plusSeconds(60)
        return t
    }

    /** The picture's scene for [state]. */
    fun scene(state: TileState, day: SunDay, june: SunDay, december: SunDay, equinox: SunDay, accent: Long, now: Instant): TileScene {
        val dot = state.dotAt?.let { Instant.ofEpochMilli(it) }
        if (state.settings.natural) {
            // Version 2's light comes from the moment shown. Night is one picture, taken well inside it;
            // with live updates off it is a mid-morning light, the cliffs lit and no Sun in view.
            val t = moment(state) ?: day.solarNoon.minusSeconds((PalisadesTokens.Natural.STILL_BEFORE_NOON_H * 3600).toLong())
            return TileScene(day = day, now = t, horizon = day.horizon, june = june, december = december, equinox = equinox, accent = accent, live = state.slot != "day")
        }
        return TileScene(
            day = day,
            now = dot ?: now,
            horizon = day.horizon,
            june = june, december = december, equinox = equinox,
            accent = accent,
            // Without a dot, "set" shows the set marker; "day" and "before" the crossing ring.
            live = dot != null || state.slot == "set",
        )
    }

    /** GFX-05: the reference days for [date]'s year. */
    fun referenceDays(date: LocalDate, horizon: Horizon) = Triple(
        SunDay(LocalDate.of(date.year, 6, 21), horizon),
        SunDay(LocalDate.of(date.year, 12, 21), horizon),
        SunDay(LocalDate.of(date.year, 3, 20), horizon),
    )
}
