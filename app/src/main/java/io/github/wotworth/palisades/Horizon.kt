package io.github.wotworth.palisades

import java.io.InputStream

/**
 * TER-04: the terrain horizon shipped in assets/horizon.csv (made by tools/horizon/make_horizon.py):
 * the angle of the skyline above the flat horizon for each azimuth step, interpolated linearly.
 * Outside the file's range the end values hold.
 */
class Horizon(val azimuths: DoubleArray, val angles: DoubleArray) {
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

    companion object {
        fun parse(input: InputStream): Horizon {
            val az = ArrayList<Double>(); val an = ArrayList<Double>()
            input.bufferedReader().useLines { lines ->
                lines.filter { it.isNotBlank() && (it[0].isDigit() || it[0] == '-') }.forEach { line ->
                    val p = line.split(',')
                    az += p[0].toDouble(); an += p[1].toDouble()
                }
            }
            return Horizon(az.toDoubleArray(), an.toDoubleArray())
        }
    }
}
