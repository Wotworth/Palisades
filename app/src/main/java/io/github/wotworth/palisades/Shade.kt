package io.github.wotworth.palisades

import java.io.InputStream

/**
 * LIT-01 (Chris, 31 Dec 2026: "partially illuminated by the rising sun … update the animation to reflect the
 * gradual illumination as the sun rises"): how high the terrain stands toward the Sun as seen from the
 * Palisades, from assets/shade.csv (made by tools/horizon/make_shade.py from USGS 3DEP elevation).
 *
 * For each whole degree of the viewer's azimuth ([az0] onward, [nAz] of them) and each of [ROWS] heights up
 * the visible slope and face (fractions [REL] of the skyline's height above the river, then the rim's trees
 * [PalisadesTokens.Shade.TREE_M] above it), the angle in degrees the Sun must clear there, for each Sun
 * azimuth from [sun0] in steps of [sunStep] ([nSun] of them). A spot is in sunlight while the Sun is higher.
 */
class Shade(private val az0: Int, private val nAz: Int, private val sun0: Int, private val sunStep: Int, private val nSun: Int, private val deg: FloatArray) {

    /**
     * Fills [out] (from [off], [ROWS] values) with the angles for the viewer's azimuth [az] and the Sun's
     * azimuth [sunAz], interpolated between the table's lines. Outside the table the nearest line holds.
     */
    fun column(az: Double, sunAz: Double, out: FloatArray, off: Int) {
        val fa = ((az - az0).coerceIn(0.0, (nAz - 1).toDouble()))
        val a0 = fa.toInt().coerceAtMost(nAz - 2); val ta = (fa - a0).toFloat()
        val fs = ((sunAz - sun0) / sunStep).coerceIn(0.0, (nSun - 1).toDouble())
        val s0 = fs.toInt().coerceAtMost(nSun - 2); val ts = (fs - s0).toFloat()
        for (r in 0 until ROWS) {
            fun at(a: Int, s: Int) = deg[((a * ROWS) + r) * nSun + s]
            val lo = at(a0, s0) + (at(a0, s0 + 1) - at(a0, s0)) * ts
            val hi = at(a0 + 1, s0) + (at(a0 + 1, s0 + 1) - at(a0 + 1, s0)) * ts
            out[off + r] = lo + (hi - lo) * ta
        }
    }

    companion object {
        /** The heights of the table's rows below the skyline, as fractions of its height above the river. */
        val REL = floatArrayOf(0.03f, 0.1f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f, 0.7f, 0.8f, 0.9f, 1f)
        /** [REL]'s rows and one more for the rim's trees. */
        const val ROWS = 12

        /** Reads shade.csv: comment lines (#), a header, then "azimuth,row,angles..." in hundredths of a degree. */
        fun parse(input: InputStream): Shade {
            var sun0 = 0; var step = 0; var nSun = 0
            val azs = ArrayList<Int>()
            val vals = ArrayList<Float>()
            input.bufferedReader().forEachLine { ln ->
                if (ln.isEmpty() || ln[0] == '#') return@forEachLine
                val p = ln.split(',')
                if (ln.startsWith("azimuth")) {
                    val s = p.drop(2).map { it.removePrefix("sun").toInt() }
                    sun0 = s[0]; step = s[1] - s[0]; nSun = s.size
                    return@forEachLine
                }
                val az = p[0].toInt()
                if (p[1].toInt() == 0) azs.add(az)
                for (i in 2 until p.size) vals.add(p[i].toInt() / 100f)
            }
            require(nSun > 1 && azs.size > 1 && vals.size == azs.size * ROWS * nSun) { "shade.csv: unexpected size" }
            return Shade(azs[0], azs.size, sun0, step, nSun, vals.toFloatArray())
        }
    }
}
