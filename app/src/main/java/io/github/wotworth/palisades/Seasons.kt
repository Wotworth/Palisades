package io.github.wotworth.palisades

import java.time.LocalDate

/**
 * SEA-01..SEA-05: the seasonal touches for a date, each channel blended by day of year from
 * [PalisadesTokens.Stages] (never switched on a fixed date), so the scene changes gradually.
 */
data class SeasonLook(
    val canopy: Float,
    val greenDepth: Float,
    val fallColor: Float,
    val fallingLeaves: Float,
    val snow: Float,
    val ice: Float,
    /** Spring: light green bud tips, and pink blossom tips (Chris, 11 Dec). */
    val tips: Float,
    val blossom: Float,
    val paletteShift: Float,
    /** The tint the sky leans toward (SEA-05): winter cool, spring fresh, fall warm; blended by date. */
    val tint: Long,
) {
    companion object {
        fun of(date: LocalDate): SeasonLook {
            val s = PalisadesTokens.Stages
            val shift = paletteAt(date)
            return SeasonLook(
                canopy = blend(s.CANOPY, date), greenDepth = blend(s.GREEN_DEPTH, date),
                fallColor = blend(s.FALL_COLOR, date), fallingLeaves = blend(s.FALLING_LEAVES, date),
                snow = blend(s.SNOW, date), ice = blend(s.ICE, date),
                tips = blend(s.TIPS, date), blossom = blend(s.BLOSSOM, date),
                paletteShift = shift.second, tint = shift.first,
            )
        }

        /** SEA-05: the tint and amount for [date], blended between the PALETTE_SHIFT keyframes. */
        fun paletteAt(date: LocalDate): Pair<Long, Float> {
            val keys = PalisadesTokens.Stages.PALETTE_SHIFT
            val (i, f) = bracket(keys.map { it.month to it.day }, date)
            val a = keys[i % keys.size]; val b = keys[(i + 1) % keys.size]
            return mixArgb(a.tint, b.tint, f) to (a.amount + (b.amount - a.amount) * f).toFloat()
        }

        fun mixArgb(a: Long, b: Long, t: Double): Long {
            fun ch(s: Int) = Math.round(((a shr s) and 0xFF) + (((b shr s) and 0xFF) - ((a shr s) and 0xFF)) * t)
            return (0xFFL shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }

        /** The keyframe at or before [date] (index into [md], wrapping) and how far toward the next one. */
        private fun bracket(md: List<Pair<Int, Int>>, date: LocalDate): Pair<Int, Double> {
            val d = date.toEpochDay()
            var best = -1; var bestDay = Long.MIN_VALUE
            for (y in listOf(date.year - 1, date.year)) md.forEachIndexed { i, (m, dd) ->
                val k = LocalDate.of(y, m, dd).toEpochDay()
                if (k <= d && k > bestDay) { best = i; bestDay = k }
            }
            var next = Long.MAX_VALUE
            val ni = (best + 1) % md.size
            for (y in listOf(date.year, date.year + 1)) {
                val k = LocalDate.of(y, md[ni].first, md[ni].second).toEpochDay()
                if (k > bestDay && k < next) next = k
            }
            return best to (d - bestDay).toDouble() / (next - bestDay)
        }

        /** Linear blend between keyframes by day of year, wrapping across New Year. */
        fun blend(keys: List<Triple<Int, Int, Double>>, date: LocalDate): Float {
            val year = date.year
            fun day(k: Triple<Int, Int, Double>, y: Int) = LocalDate.of(y, k.first, k.second).toEpochDay()
            // Keyframes in this year, with the last of the previous year and the first of the next.
            val pts = ArrayList<Pair<Long, Double>>()
            keys.forEach { pts += day(it, year - 1) to it.third; pts += day(it, year) to it.third; pts += day(it, year + 1) to it.third }
            pts.sortBy { it.first }
            val d = date.toEpochDay()
            val i = pts.indexOfLast { it.first <= d }
            val (d0, v0) = pts[i]; val (d1, v1) = pts[i + 1]
            val f = if (d1 == d0) 0.0 else (d - d0).toDouble() / (d1 - d0)
            return (v0 + (v1 - v0) * f).toFloat()
        }
    }
}
