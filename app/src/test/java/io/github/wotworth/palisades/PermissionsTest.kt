package io.github.wotworth.palisades

import android.app.Application
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** PH1-02, PH1-03, PH1-05: the finished app can't reach the network, location or notifications. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PermissionsTest {
    @Test fun noNetworkLocationOrNotifications() {
        val c = ApplicationProvider.getApplicationContext<Application>()
        val asked = c.packageManager.getPackageInfo(c.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().toSet()
        val banned = setOf(
            "android.permission.INTERNET",
            "android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_COARSE_LOCATION", "android.permission.ACCESS_BACKGROUND_LOCATION",
            "android.permission.POST_NOTIFICATIONS", "android.permission.SCHEDULE_EXACT_ALARM", "android.permission.USE_EXACT_ALARM",
        )
        assertTrue("asked for ${asked intersect banned}", (asked intersect banned).isEmpty())
        // Only WorkManager's own entries (scheduled updates), nothing else.
        val allowed = setOf(
            "android.permission.WAKE_LOCK", "android.permission.ACCESS_NETWORK_STATE", "android.permission.RECEIVE_BOOT_COMPLETED",
            "android.permission.FOREGROUND_SERVICE", "${c.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
        )
        assertTrue("unexpected ${asked - allowed}", (asked - allowed).isEmpty())
    }
}
