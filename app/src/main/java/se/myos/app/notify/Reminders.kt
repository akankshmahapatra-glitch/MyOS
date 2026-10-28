package se.myos.app.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import se.myos.app.MainActivity
import se.myos.app.R
import se.myos.app.data.AppData
import se.myos.app.data.Ritual
import se.myos.app.data.Storage
import se.myos.app.logic.Daily
import se.myos.app.logic.Fmt
import se.myos.app.logic.Nutrition
import se.myos.app.logic.Scores
import se.myos.app.logic.toLocalDate
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Two hard reminders a day:
 *  - morning: today's goals (weigh in, today's workout or run, screen limit, bedtime, your own goals)
 *  - night: the daily review. It stays in the shade until you do the review, and nags again 30 and 60 minutes later.
 * They use exact alarms (like an alarm clock), pop up on screen with sound, and can't be swiped away.
 */
object Reminders {
    const val CH_HARD = "hard_v1"
    const val EXTRA_OPEN = "open"
    const val OPEN_TODAY = "today"
    const val OPEN_REVIEW = "review"
    private const val EXTRA_KIND = "kind"
    const val ID_MORNING = 7001
    const val ID_NIGHT = 7002

    enum class Kind(val req: Int) { MORNING(31), NIGHT(32), NAG(33), TEST(34) }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH_HARD) == null) {
            nm.createNotificationChannel(NotificationChannel(CH_HARD, "Daily goals and daily review", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Morning goals and the evening review. Pops up and stays until handled."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 700)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            })
        }
        listOf("weekly_review", "rituals", "tasks", "rituals_v2", "tasks_v2").forEach { nm.deleteNotificationChannel(it) }
    }

    private fun next(r: Ritual, now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
        val t = now.toLocalDate().atTime(r.minuteOfDay / 60, r.minuteOfDay % 60)
        return if (t.isAfter(now)) t else t.plusDays(1)
    }

    fun nextMorning(d: AppData) = next(d.settings.morning)
    fun nextNight(d: AppData) = next(d.settings.night)

    private fun pending(context: Context, kind: Kind): PendingIntent = PendingIntent.getBroadcast(
        context, kind.req, Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_KIND, kind.name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun openIntent(context: Context, open: String, req: Int): PendingIntent {
        val i = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_OPEN, open)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(context, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Exact alarm when allowed (alarm-clock style), otherwise a close inexact one. */
    private fun set(context: Context, kind: Kind, at: LocalDateTime?) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pending(context, kind)
        am.cancel(pi)
        if (at == null) return
        val ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        try {
            val exactOk = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
            if (exactOk) am.setAlarmClock(AlarmManager.AlarmClockInfo(ms, openIntent(context, OPEN_TODAY, 900)), pi)
            else am.setWindow(AlarmManager.RTC_WAKEUP, ms, 60_000L, pi)
        } catch (_: SecurityException) {
            am.setWindow(AlarmManager.RTC_WAKEUP, ms, 60_000L, pi)
        }
    }

    fun scheduleAll(context: Context, d: AppData) {
        val s = d.settings
        if (!s.onboarded) { listOf(Kind.MORNING, Kind.NIGHT, Kind.NAG).forEach { set(context, it, null) }; return }
        // Only for modules that use them: a training-only setup gets no weigh-in or night-review alarms.
        set(context, Kind.MORNING, if (s.morning.enabled && se.myos.app.logic.Modules.hasMorning(s)) nextMorning(d) else null)
        set(context, Kind.NIGHT, if (s.night.enabled && se.myos.app.logic.Modules.hasNightReview(s)) nextNight(d) else null)
    }

    // ---------- status, so you can see why a reminder didn't come ----------

    private fun prefs(context: Context) = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    /** Remember when a reminder actually went off. */
    fun markFired(context: Context, kind: Kind) { prefs(context).edit().putLong("fired_" + kind.name, System.currentTimeMillis()).apply() }

    fun lastFired(context: Context, kind: Kind): LocalDateTime? = prefs(context).getLong("fired_" + kind.name, 0L).takeIf { it > 0 }?.let {
        java.time.Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDateTime()
    }

    /** A real alarm one minute from now, through the same path as the daily ones. Lock the phone to test it properly. */
    fun scheduleTest(context: Context) = set(context, Kind.TEST, LocalDateTime.now().plusMinutes(1).withSecond(0).withNano(0).let {
        if (it.isAfter(LocalDateTime.now().plusSeconds(30))) it else it.plusMinutes(1)
    })

    /** Samsung and others put apps to sleep, which can swallow alarms. */
    fun batteryUnrestricted(context: Context): Boolean =
        context.getSystemService(android.os.PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) ?: true

    fun requestBatteryUnrestricted(context: Context) {
        val ask = Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { context.startActivity(ask) } catch (_: Exception) {
            try { context.startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
        }
    }

    fun channelOn(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 26) return true
        ensureChannels(context)
        val ch = context.getSystemService(NotificationManager::class.java).getNotificationChannel(CH_HARD)
        return ch == null || ch.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun blockedReason(context: Context): String? {
        ensureChannels(context)
        if (!canNotify(context)) return "Notification permission isn't granted."
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return "Notifications are turned off for MyOS in Android settings."
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = context.getSystemService(NotificationManager::class.java).getNotificationChannel(CH_HARD)
            if (ch != null && ch.importance == NotificationManager.IMPORTANCE_NONE) return "Daily reminders are turned off in Android settings."
        }
        return null
    }

    fun openSettings(context: Context) {
        val i = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { context.startActivity(i) } catch (_: Exception) {}
    }

    /** Android 12+ may need the user to allow exact alarms for the reminders to be on time. */
    fun exactAllowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= 31) try {
            context.startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    private fun post(context: Context, id: Int, title: String, text: String, open: String, ongoing: Boolean) {
        if (!canNotify(context)) return
        val n = NotificationCompat.Builder(context, CH_HARD)
            .setSmallIcon(R.drawable.ic_stat_review)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openIntent(context, open, id))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setColor(0xFFC6F24E.toInt())
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        try { NotificationManagerCompat.from(context).notify(id, n) } catch (_: SecurityException) {}
    }

    fun cancel(context: Context, id: Int) = NotificationManagerCompat.from(context).cancel(id)

    private fun goalLine(d: AppData): String? {
        val g = d.bodyGoal ?: return null
        val next = g.checkpoints.firstOrNull { !it.date.isBefore(LocalDate.now()) } ?: return "${g.name}: final stretch"
        return "${g.name}: next checkpoint ${Fmt.date(next.date)} · ${Fmt.one(next.weight)} kg" + (next.bodyFat?.let { " · ${Fmt.one(it)}%" } ?: "")
    }

    /** Morning: measure first, then the goal and today's numbers, then the goals list. */
    private fun morningText(d: AppData, workoutDays: Set<LocalDate>, log: List<se.myos.app.logic.WeekPlan.Done>): Pair<String, String> {
        val today = LocalDate.now()
        val weighed = d.weighIns.any { it.date == today && it.weight != null }
        val lines = mutableListOf<String>()
        if (d.settings.showBody && !weighed) lines += "Weigh in now, before eating or drinking."
        if (d.settings.showBody) goalLine(d)?.let { lines += "Goal · $it" }
        if (d.settings.showFood) lines += "Food · eat ${Nutrition.kcal(d.nutrition.kcal.toDouble())} cal · ${d.nutrition.protein} g protein"
        val items = if (d.settings.showHabits) Daily.items(d, today, workoutDays, log) { null } else emptyList()
        items.filter { it.goal.kind != se.myos.app.data.DailyKind.WEIGH && it.goal.kind != se.myos.app.data.DailyKind.KCAL }
            .forEach { lines += "• " + it.goal.title + if (it.detail.isNotBlank() && !it.done) " · ${it.detail}" else "" }
        val title = if (d.settings.showBody && !weighed) "Good morning: weigh in" else "Today's goals"
        return title to (lines.ifEmpty { listOf("Open MyOS to set your goals.") }.joinToString("\n"))
    }

    /** Night: how today plotted against the plan, then the review. */
    private fun nightText(d: AppData, workoutDays: Set<LocalDate>, log: List<se.myos.app.logic.WeekPlan.Done>, nag: Boolean): Pair<String, String> {
        val today = LocalDate.now()
        val lines = mutableListOf<String>()
        if (d.settings.showFood) {
            val t = Nutrition.day(d, today)
            lines += if (t.kcal > 0) "Food · ${Nutrition.kcal(t.kcal)} of ${Nutrition.kcal(d.nutrition.kcal.toDouble())} cal · protein ${t.protein.toInt()}/${d.nutrition.protein} g"
                else "Food · nothing logged today"
        }
        d.bodyGoal?.takeIf { d.settings.showBody }?.let { g ->
            val trend = Scores.trendWeight(d.weighIns)
            if (trend != null) {
                val plan = Scores.plannedWeight(today, g)
                val b = se.myos.app.logic.BodyPlan.behind(g, trend)
                lines += "Weight · trend ${Fmt.one(trend)} kg vs plan ${Fmt.one(plan)} kg" + when {
                    b == null -> ""
                    b <= 0.3 -> " · on track"
                    else -> " · ${Fmt.one(b)} kg behind"
                }
            }
        }
        val items = if (d.settings.showHabits) Daily.items(d, today, workoutDays, log) { null } else emptyList()
        val done = items.count { it.done || it.state == Daily.State.ON_TRACK }
        lines += if (items.isNotEmpty()) "Habits · $done of ${items.size} habits · tap for the 20-second review" else "Tap for the 20-second review"
        if (d.settings.showSleep) lines += "Sleep · in bed by ${Fmt.clock(d.sleepTarget.bedMin)}"
        return (if (nag) "Still to do: plot your day" else "Plot your day") to lines.joinToString("\n")
    }

    fun show(context: Context, kind: Kind, d: AppData, workoutDays: Set<LocalDate> = emptySet(), log: List<se.myos.app.logic.WeekPlan.Done> = workoutDays.map { se.myos.app.logic.WeekPlan.Done(it, null) }) {
        ensureChannels(context)
        val today = LocalDate.now()
        val reviewed = d.days.any { it.date == today && it.reviewed }
        when (kind) {
            Kind.MORNING -> { val (t, b) = morningText(d, workoutDays, log); post(context, ID_MORNING, t, b, OPEN_TODAY, ongoing = true) }
            Kind.TEST -> post(context, ID_MORNING, "Test alarm: reminders work", "This came through the same alarm as the 07:30 and 21:30 reminders. If you saw it on time with the phone locked, they will come too.", OPEN_TODAY, ongoing = false)
            Kind.NIGHT, Kind.NAG -> {
                if (reviewed) return
                val (t, b) = nightText(d, workoutDays, log, kind == Kind.NAG)
                post(context, ID_NIGHT, t, b, OPEN_REVIEW, ongoing = true)
            }
        }
    }

    /** Sends both now, to check how they look. Returns what's blocking them, or null. */
    fun test(context: Context, d: AppData): String? {
        blockedReason(context)?.let { return it }
        val (t, b) = morningText(d, emptySet(), emptyList())
        post(context, ID_MORNING, "$t (test)", b, OPEN_TODAY, ongoing = false)
        val (t2, b2) = nightText(d, emptySet(), emptyList(), false)
        post(context, ID_NIGHT, "$t2 (test)", b2, OPEN_REVIEW, ongoing = false)
        return null
    }

    /** Schedules the next nag 30 minutes from now (at most twice a night). */
    fun scheduleNag(context: Context, d: AppData, count: Int) {
        if (!d.settings.nag || count >= 2) return
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            context, Kind.NAG.req, Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_KIND, Kind.NAG.name).putExtra("count", count + 1),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.setWindow(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 30 * 60_000L, 60_000L, pi)
    }

    fun load(context: Context): AppData? = Storage.of(context.filesDir).load()

    /** Workout days from the training file, so habits like "train" show correctly in notifications. */
    /** Workout days and routines from the training file, so the reminder knows about moved sessions. */
    fun workoutLog(context: Context): List<se.myos.app.logic.WeekPlan.Done> = try {
        se.myos.app.training.data.Storage(java.io.File(context.filesDir, "forge.json")).load()?.workouts
            ?.map { se.myos.app.logic.WeekPlan.Done(it.startedAt.toLocalDate(), it.routineId) } ?: emptyList()
    } catch (_: Exception) { emptyList() }

    fun workoutDays(context: Context): Set<LocalDate> = try {
        se.myos.app.training.data.Storage(java.io.File(context.filesDir, "forge.json")).load()?.workouts?.map { it.startedAt.toLocalDate() }?.toSet() ?: emptySet()
    } catch (_: Exception) { emptySet() }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val d = Reminders.load(context) ?: return
        val kind = intent.getStringExtra("kind")?.let { k -> Reminders.Kind.values().firstOrNull { it.name == k } }
        if (kind != null) {
            Reminders.markFired(context, kind)
            val log = Reminders.workoutLog(context)
            Reminders.show(context, kind, d, log.map { it.date }.toSet(), log)
            if (kind == Reminders.Kind.NIGHT) Reminders.scheduleNag(context, d, 0)
            if (kind == Reminders.Kind.NAG) Reminders.scheduleNag(context, d, intent.getIntExtra("count", 1))
        }
        Reminders.scheduleAll(context, d)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.load(context)?.let { Reminders.scheduleAll(context, it) }
        se.myos.app.health.SyncWorker.schedule(context)
    }
}
