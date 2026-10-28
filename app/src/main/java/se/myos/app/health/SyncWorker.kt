package se.myos.app.health

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import se.myos.app.data.Storage
import java.util.concurrent.TimeUnit

/**
 * Pulls new weigh-ins, sleep and runs from Health Connect about once an hour while the app is closed.
 * Only works if "read in the background" was allowed on the Health Connect screen; otherwise it does nothing.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val hc = HealthSync(applicationContext)
        if (hc.status() != HealthSync.Status.AVAILABLE) return Result.success()
        return try {
            val granted = hc.granted()
            if (HealthSync.BACKGROUND !in granted || granted.intersect(HealthSync.PERMISSIONS).isEmpty()) return Result.success()
            val storage = Storage.of(applicationContext.filesDir)
            val before = storage.load() ?: return Result.success()
            val r = hc.read(wantHistory = !before.historyImported, granted = granted)
            // Re-read right before saving so nothing typed in the meantime is lost.
            val latest = storage.load() ?: before
            val out = Merge.apply(latest, r)
            if (out.changed || out.data.historyImported != latest.historyImported) storage.save(out.data)
            Result.success()
        } catch (e: SecurityException) {
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val NAME = "health-connect-sync"

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
