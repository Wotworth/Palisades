package io.github.wotworth.palisades

import android.app.Application
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * PH1-02: one scheduled look at a time, through WorkManager (no services, no exact alarms, no
 * permissions): at the drawn path's start, every quarter hour while the Sun is up in it, once just
 * after it goes behind the cliffs, then after midnight. Each run takes a few milliseconds: it
 * works out the new state and tells the launcher; pictures are drawn only when the launcher asks.
 */
object Work {
    private const val NAME = "tile-update"

    fun schedule(c: Context, at: Instant, now: Instant = Instant.now()) {
        val delay = Duration.between(now, at).toMillis().coerceAtLeast(0)
        val req = OneTimeWorkRequestBuilder<UpdateWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        runCatching { WorkManager.getInstance(c).enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, req) }
    }
}

class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        applicationContext.engine.update()
        return Result.success()
    }
}

/**
 * The launcher's rules (section 4): catch up after a reboot and when the clock or time zone changes.
 * (The day and times are the viewpoint's, New York; a changed clock still moves "now".)
 */
class TimeReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: android.content.Intent) {
        runCatching { context.engine.update() }
    }
}

class PalisadesApp : Application() {
    val engine: TileEngine by lazy { TileEngine(this) }

    override fun onCreate() {
        super.onCreate()
        // After an install or update: bring the tile up to date and plan the next look.
        runCatching { engine.update() }
    }
}

val Context.engine: TileEngine get() = (applicationContext as PalisadesApp).engine
