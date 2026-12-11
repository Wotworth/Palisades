package io.github.wotworth.palisades

import java.io.File
import java.time.LocalDate

/** The shipped horizon, read from the source tree (the same file the app ships). */
object Fixtures {
    val root: File = File(System.getProperty("palisades.root") ?: "..")
    val horizon: Horizon by lazy { File(root, "app/src/main/assets/${PalisadesTokens.Viewpoint.HORIZON_ASSET}").inputStream().use { Horizon.parse(it) } }
    fun day(y: Int, m: Int, d: Int) = SunDay(LocalDate.of(y, m, d), horizon)
}
