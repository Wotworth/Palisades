package io.github.wotworth.palisades

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** LIT-01: the hills' shadow on the Palisades (assets/shade.csv). */
class ShadeTest {
    private val table = File(Fixtures.root, "app/src/main/assets/shade.csv").inputStream().use { Shade.parse(it) }
    private fun col(az: Double, sunAz: Double) = FloatArray(Shade.ROWS).also { table.column(az, sunAz, it, 0) }

    /** With the Sun rising in the east-south-east (late December), the cliff top sees it before the viewer does, the river's edge some 2° later. */
    @Test fun topFirstThenDown() {
        for (az in listOf(230.0, 250.0, 270.0)) {
            val a = col(az, 120.0)
            assertTrue("az $az top ${a[10]}", a[10] < 0f)
            assertTrue("az $az trees ${a[11]}", a[11] <= a[10])
            assertTrue("az $az foot ${a[0]}", a[0] in 1.5f..3.0f)
            for (r in 1 until Shade.ROWS) assertTrue("az $az row $r", a[r] <= a[r - 1])
        }
    }

    /** Between the table's lines the angles are interpolated, and its edges hold beyond them. */
    @Test fun interpolates() {
        val lo = col(250.0, 120.0); val hi = col(251.0, 120.0); val mid = col(250.5, 120.0)
        for (r in 0 until Shade.ROWS) assertEquals((lo[r] + hi[r]) / 2f, mid[r], 1e-4f)
        val far = col(250.0, 200.0); val edge = col(250.0, 150.0)
        for (r in 0 until Shade.ROWS) assertEquals(edge[r], far[r], 0f)
    }
}
