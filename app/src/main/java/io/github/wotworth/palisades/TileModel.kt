package io.github.wotworth.palisades

import io.github.wotworth.palisades.ui.Direction
import io.github.wotworth.palisades.ui.Look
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
) {
    /** The direction's look with the two switches applied. */
    fun look(): Look = Look.of(direction).copy(solsticePaths = solsticePaths, seasonal = seasonal)
}

/**
 * PH1-02: what the tile shows now. The picture only changes when [date], [slot] or [settings]
 * change, so the launcher reloads it at most every quarter hour.
 *
 * - [slot] "day": live updates off; the path and crossing, no dot.
 * - "before": before the drawn path starts; the path and crossing, no dot yet.
 * - "dot-N": the N-th quarter hour of the day while the Sun is up in the drawn path; the dot at [dotAt].
 * - "set": the Sun has gone behind the Palisades; the set marker, no dot.
 */
data class TileState(
    val date: LocalDate,
    val slot: String,
    /** Epoch ms of the dot shown (the time of this quarter hour's update); null without a dot. */
    val dotAt: Long?,
    /** ANI-01: epoch ms of the dot shown before this one (same day), for the glide; null: no glide. */
    val glideFrom: Long?,
    val settings: TileSettings,
    val updatedAt: Long,
) {
    /** Changes whenever the picture changes. */
    val version: Long get() = listOf(date, slot, dotAt, settings).hashCode().toLong() and 0xFFFFFFFFL

    fun sameShowing(o: TileState?) = o != null && o.date == date && o.slot == slot && o.settings == settings

    /**
     * ANI-01: the version of the picture the glide starts from (the previous quarter hour's, same
     * settings), or null without a glide. The launcher plays the glide only from that picture.
     */
    val glideFromVersion: Long? get() = glideFrom?.let { from ->
        val slot = "dot-" + Instant.ofEpochMilli(from).atZone(TileModel.zone).toLocalTime().toSecondOfDay() / (PalisadesTokens.Live.UPDATE_MINUTES * 60)
        TileState(date, slot, from, null, settings, 0).version
    }
}

/** PH1-02: the update rules, without Android (unit-tested). */
object TileModel {
    val zone: ZoneId = ZoneId.of(PalisadesTokens.Viewpoint.ZONE)
    private val quarterS = PalisadesTokens.Live.UPDATE_MINUTES * 60

    fun dateAt(now: Instant): LocalDate = now.atZone(zone).toLocalDate()

    /** The slot for [now] (see [TileState]). */
    fun slot(now: Instant, day: SunDay, s: TileSettings): String = when {
        !s.live -> "day"
        now.isBefore(pathStart(day, s.direction)) -> "before"
        now.isBefore(day.behindCliffs) -> "dot-" + now.atZone(zone).toLocalTime().toSecondOfDay() / quarterS
        else -> "set"
    }

    /**
     * The state at [now], given the one shown before ([previous]): unchanged while the slot is the same;
     * otherwise a new one, gliding from the previous dot if there was one today.
     */
    fun next(previous: TileState?, now: Instant, day: SunDay, s: TileSettings): TileState {
        val slot = slot(now, day, s)
        val candidate = TileState(day.date, slot, null, null, s, now.toEpochMilli())
        if (candidate.sameShowing(previous)) return previous!!
        val dot = slot.startsWith("dot-")
        val from = previous?.takeIf { dot && it.date == day.date && it.dotAt != null && it.settings.direction == s.direction }?.dotAt
        return candidate.copy(dotAt = if (dot) now.toEpochMilli() else null, glideFrom = from)
    }

    /** When the tile next needs a look: the path's start, the next quarter hour, just after the Sun goes behind, or after midnight. */
    fun nextUpdate(now: Instant, day: SunDay, s: TileSettings): Instant {
        val midnight = day.date.plusDays(1).atStartOfDay(zone).toInstant().plusSeconds(PalisadesTokens.Live.AFTER_MIDNIGHT_S)
        if (!s.live) return midnight
        val start = pathStart(day, s.direction)
        if (now.isBefore(start)) return start
        val afterBehind = day.behindCliffs.plusSeconds(PalisadesTokens.Live.AFTER_BEHIND_S)
        if (now.isBefore(afterBehind)) {
            val sod = now.atZone(zone).toLocalTime().toSecondOfDay().toLong()
            val quarter = now.plusSeconds(quarterS - sod % quarterS)
            return minOf(quarter, afterBehind)
        }
        return midnight
    }

    /** The picture's scene for [state]. */
    fun scene(state: TileState, day: SunDay, june: SunDay, december: SunDay, equinox: SunDay, accent: Long, now: Instant): TileScene {
        val dot = state.dotAt?.let { Instant.ofEpochMilli(it) }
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
