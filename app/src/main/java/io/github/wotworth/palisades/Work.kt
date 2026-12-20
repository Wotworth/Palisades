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
 * permissions). Version 1: at the drawn path's start, every quarter hour while the Sun is up in it,
 * once just after it goes behind the cliffs, then after midnight. Version 2: every quarter hour from
 * first light until dark, then after midnight. Each run works out the new state, draws its pictures
 * for the tile as it is on Start, and tells the launcher.
 */
object Work {
    private const val NAME = "tile-update"

    /** Plans the one next look for [at], in place of any planned before. */
    fun schedule(c: Context, at: Instant, now: Instant = Instant.now()) {
        val delay = Duration.between(now, at).toMillis().coerceAtLeast(0)
        val req = OneTimeWorkRequestBuilder<UpdateWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        runCatching { WorkManager.getInstance(c).enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, req) }
    }

    /** Launcher contract 4: no looks at all; the tile changes when it is seen. */
    fun cancel(c: Context) {
        runCatching { WorkManager.getInstance(c).cancelUniqueWork(NAME) }
    }

    /** Makes sure a look is planned: one at once if none is (a new install, or a chain of looks that broke). */
    fun ensure(c: Context) {
        runCatching { WorkManager.getInstance(c).enqueueUniqueWork(NAME, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<UpdateWorker>().build()) }
    }
}

class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val engine = applicationContext.engine
        // The pictures are drawn on the engine's own thread: this work, and the phone's wake for it, last
        // until they are done. Planning the next look replaces this work, so that comes last.
        engine.update(plan = false)
        engine.settle()
        engine.plan()
        return Result.success()
    }
}

/**
 * The launcher's rules (section 4): catch up after a reboot and when the clock or time zone changes.
 * (The day and times are the viewpoint's, New York; a changed clock still moves "now".)
 */
class TimeReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: android.content.Intent) {
        // A look at once, as scheduled work: a receiver may not stay for as long as a drawing can take.
        Work.schedule(context, Instant.now())
    }
}

class PalisadesApp : Application() {
    val engine: TileEngine by lazy { TileEngine(this) }

    override fun onCreate() {
        super.onCreate()
        // A new install, or looks that stopped being planned: start them (again). A look already planned
        // is left alone, the one this process may have been started for included. Once the launcher tells the app
        // when the tile is seen (contract 4) there are no looks to plan.
        if (!engine.onView) Work.ensure(this)
    }
}

val Context.engine: TileEngine get() = (applicationContext as PalisadesApp).engine
