package io.github.wotworth.palisades

import java.io.InputStream

/**
 * TER-04: the terrain horizon shipped in assets/horizon.csv (made by tools/horizon/make_horizon.py):
 * the angle of the skyline above the flat horizon for each azimuth step, interpolated linearly.
 * Outside the file's range the end values hold.
 */
class Horizon(val azimuths: DoubleArray, val angles: DoubleArray, val distances: DoubleArray = DoubleArray(azimuths.size) { 2000.0 }) {
    init { require(azimuths.size == angles.size && azimuths.size >= 2) }

    val from get() = azimuths.first()
    val to get() = azimuths.last()
    private val step = (azimuths.last() - azimuths.first()) / (azimuths.size - 1)

    fun angleAt(az: Double): Double {
        if (az <= from) return angles.first()
        if (az >= to) return angles.last()
        val x = (az - from) / step
        val i = x.toInt().coerceAtMost(angles.size - 2)
        val f = x - i
        return angles[i] * (1 - f) + angles[i + 1] * f
    }

    /** How far away the skyline is at [az], metres (for the haze of distance). */
    fun distanceAt(az: Double): Double {
        val x = ((az.coerceIn(from, to) - from) / step)
        val i = x.toInt().coerceIn(0, distances.size - 2)
        val f = (x - i).coerceIn(0.0, 1.0)
        return distances[i] * (1 - f) + distances[i + 1] * f
    }

    companion object {
        fun parse(input: InputStream): Horizon {
            val az = ArrayList<Double>(); val an = ArrayList<Double>(); val di = ArrayList<Double>()
            input.bufferedReader().useLines { lines ->
                lines.filter { it.isNotBlank() && (it[0].isDigit() || it[0] == '-') }.forEach { line ->
                    val p = line.split(',')
                    az += p[0].toDouble(); an += p[1].toDouble(); di += p.getOrNull(2)?.toDoubleOrNull() ?: 2000.0
                }
            }
            return Horizon(az.toDoubleArray(), an.toDoubleArray(), di.toDoubleArray())
        }
    }
}
