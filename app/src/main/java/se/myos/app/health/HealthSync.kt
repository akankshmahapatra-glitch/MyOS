package se.myos.app.health

import android.content.Context
import android.content.Intent
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.reflect.KClass

/**
 * Read-only bridge to Health Connect. Samsung Health copies Galaxy Watch data there
 * (Samsung Health → Settings → Health Connect), and this reads it back.
 */
class HealthSync(private val context: Context) {

    enum class Status { AVAILABLE, NEEDS_UPDATE, UNAVAILABLE }

    data class Sleep(val date: LocalDate, val bedMin: Int, val wakeMin: Int, val hours: Double)
    data class RunSession(val id: String, val date: LocalDate, val km: Double, val seconds: Int)

    data class Result(
        /** Earliest reading of each day, which is the morning one if you weigh in after waking. */
        val weight: Map<LocalDate, Double>,
        val bodyFat: Map<LocalDate, Double>,
        val sleep: List<Sleep>,
        val runs: List<RunSession>,
        /** Data types that were skipped because permission is missing. */
        val missing: List<String>,
        /** True if this read went back through the whole history, not just recent weeks. */
        val fullHistory: Boolean = false,
        val days: Long = 45,
        /** Raw record counts before merging, for the sync report. */
        val rawWeight: Int = 0,
        val rawBodyFat: Int = 0,
        val rawSleep: Int = 0,
        val rawRuns: Int = 0,
    )

    companion object {
        val PERMISSIONS: Set<String> = setOf(
            HealthPermission.getReadPermission(WeightRecord::class),
            HealthPermission.getReadPermission(BodyFatRecord::class),
            HealthPermission.getReadPermission(SleepSessionRecord::class),
            HealthPermission.getReadPermission(ExerciseSessionRecord::class),
            HealthPermission.getReadPermission(DistanceRecord::class),
        )

        /** Lets MyOS sync while it is closed. */
        const val BACKGROUND = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"
        /** Lets MyOS read data older than 30 days before access was first given. */
        const val HISTORY = "android.permission.health.READ_HEALTH_DATA_HISTORY"

        /** Asked for separately, so phones that don't support them can't block the main request. */
        val EXTRAS: Set<String> = setOf(BACKGROUND, HISTORY)

        /** Opens Health Connect's page for this app (or Health Connect itself on older Android). */
        fun openPermissions(context: Context) {
            val pkg = context.packageName
            val tries = listOf(
                Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS").putExtra(Intent.EXTRA_PACKAGE_NAME, pkg),
                Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS"),
                Intent("android.health.connect.action.HEALTH_HOME_SETTINGS"),
            )
            for (i in tries) {
                try { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: Exception) {}
            }
        }

        private const val STAGE_AWAKE_IN_BED = 7
        private const val RECENT_DAYS = 45L
        private const val HISTORY_DAYS = 5 * 365L
    }

    fun status(): Status = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> Status.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Status.NEEDS_UPDATE
        else -> Status.UNAVAILABLE
    }

    private val client: HealthConnectClient by lazy { HealthConnectClient.getOrCreate(context) }

    suspend fun granted(): Set<String> = client.permissionController.getGrantedPermissions()

    /** Reads every page (Health Connect returns at most 1000 records per call). */
    private suspend fun <T : Record> readAll(type: KClass<T>, range: TimeRangeFilter): List<T> {
        val out = mutableListOf<T>()
        var token: String? = null
        do {
            val resp = client.readRecords(ReadRecordsRequest(recordType = type, timeRangeFilter = range, pageToken = token))
            out += resp.records
            token = resp.pageToken
        } while (token != null)
        return out
    }

    private fun local(t: Instant, offset: ZoneOffset?): LocalDateTime =
        LocalDateTime.ofInstant(t, offset ?: ZoneId.systemDefault())

    /**
     * Reads recent weeks, or with [wantHistory] (and the history permission) up to 5 years back.
     * Pass [granted] when already known to save a call.
     */
    suspend fun read(wantHistory: Boolean = false, granted: Set<String>? = null): Result {
        val granted = granted ?: granted()
        val full = wantHistory && HISTORY in granted
        val end = Instant.now()
        val start = end.minus(Duration.ofDays(if (full) HISTORY_DAYS else RECENT_DAYS))
        val range = TimeRangeFilter.between(start, end)
        val missing = mutableListOf<String>()
        var rw = 0; var rb = 0; var rs = 0; var rr = 0

        val weight = if (HealthPermission.getReadPermission(WeightRecord::class) in granted) {
            readAll(WeightRecord::class, range).also { rw = it.size }
                .map { local(it.time, it.zoneOffset) to it.weight.inKilograms }
                .groupBy { it.first.toLocalDate() }
                .mapValues { (_, v) -> v.minByOrNull { it.first }!!.second }
        } else { missing += "weight"; emptyMap() }

        val bodyFat = if (HealthPermission.getReadPermission(BodyFatRecord::class) in granted) {
            readAll(BodyFatRecord::class, range).also { rb = it.size }
                .map { local(it.time, it.zoneOffset) to it.percentage.value }
                .groupBy { it.first.toLocalDate() }
                .mapValues { (_, v) -> v.minByOrNull { it.first }!!.second }
        } else { missing += "body fat"; emptyMap() }

        val sleep = if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
            readAll(SleepSessionRecord::class, range).also { rs = it.size }.mapNotNull { s ->
                val bed = local(s.startTime, s.startZoneOffset)
                val wake = local(s.endTime, s.endZoneOffset)
                val awake = setOf(SleepSessionRecord.STAGE_TYPE_AWAKE, SleepSessionRecord.STAGE_TYPE_OUT_OF_BED, STAGE_AWAKE_IN_BED)
                val asleepSec = if (s.stages.isEmpty()) Duration.between(s.startTime, s.endTime).seconds
                else s.stages.filter { it.stage !in awake }.sumOf { Duration.between(it.startTime, it.endTime).seconds }
                val hours = asleepSec / 3600.0
                // Skip daytime naps: short sessions that end in the afternoon or evening.
                if (wake.hour >= 14 && hours < 3) return@mapNotNull null
                Sleep(wake.toLocalDate(), bed.hour * 60 + bed.minute, wake.hour * 60 + wake.minute, hours)
            }
                // One night per morning: keep the longest.
                .groupBy { it.date }.map { (_, v) -> v.maxByOrNull { it.hours }!! }
        } else { missing += "sleep"; emptyList() }

        val canDistance = HealthPermission.getReadPermission(DistanceRecord::class) in granted
        val runs = if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted && canDistance) {
            val runTypes = setOf(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL)
            readAll(ExerciseSessionRecord::class, range)
                .filter { it.exerciseType in runTypes }.also { rr = it.size }
                .mapNotNull { s ->
                    val agg = client.aggregate(
                        AggregateRequest(setOf(DistanceRecord.DISTANCE_TOTAL), TimeRangeFilter.between(s.startTime, s.endTime))
                    )
                    val km = agg[DistanceRecord.DISTANCE_TOTAL]?.inKilometers ?: return@mapNotNull null
                    if (km < 1.0) return@mapNotNull null
                    RunSession(
                        id = s.metadata.id,
                        date = local(s.startTime, s.startZoneOffset).toLocalDate(),
                        km = km,
                        seconds = Duration.between(s.startTime, s.endTime).seconds.toInt(),
                    )
                }
        } else { missing += "runs"; emptyList() }

        return Result(weight, bodyFat, sleep, runs, missing, fullHistory = full,
            days = if (full) HISTORY_DAYS else RECENT_DAYS, rawWeight = rw, rawBodyFat = rb, rawSleep = rs, rawRuns = rr)
    }
}
