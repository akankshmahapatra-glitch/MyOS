package se.myos.app.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import se.myos.app.MainActivity
import se.myos.app.R

/**
 * The rest timer outside the app. While you rest, a quiet notification counts down on the lock screen and in the shade.
 * When the rest is over an exact alarm fires and a loud notification (sound and vibration, like a timer) tells you
 * to start the next set, even if the phone is locked or you're in another app.
 *
 * In the app the timer itself still lives in TrainingViewModel; this only mirrors it so you get alerted anywhere.
 */
object RestTimer {
    private const val CH_DONE = "rest_done_v1"
    private const val CH_COUNT = "rest_count_v1"
    private const val ID = 7101
    private const val REQ = 41
    private const val EXTRA_NEXT = "next"

    private fun channels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH_DONE) == null) {
            nm.createNotificationChannel(NotificationChannel(CH_DONE, "Rest timer finished", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Sound and vibration when your rest between sets is over."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 350, 150, 350, 150, 600)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            })
        }
        if (nm.getNotificationChannel(CH_COUNT) == null) {
            nm.createNotificationChannel(NotificationChannel(CH_COUNT, "Rest timer countdown", NotificationManager.IMPORTANCE_LOW).apply {
                description = "A silent countdown while you rest."
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            })
        }
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, REQ + 1,
        Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun alarmIntent(context: Context, next: String?): PendingIntent = PendingIntent.getBroadcast(
        context, REQ, Intent(context, RestTimerReceiver::class.java).putExtra(EXTRA_NEXT, next),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Starts (or moves) the outside-the-app timer. [next] is a short "next up" line, e.g. "Bench press · set 3". */
    fun start(context: Context, endAtMs: Long, next: String?) {
        channels(context)
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(context, next)
        am.cancel(pi)
        try {
            val exactOk = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
            if (exactOk) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAtMs, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAtMs, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAtMs, pi)
        }
        countdown(context, endAtMs, next)
    }

    /** Stops the timer (skipped, workout finished or discarded). */
    fun stop(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context, null))
        NotificationManagerCompat.from(context).cancel(ID)
    }

    private fun countdown(context: Context, endAtMs: Long, next: String?) {
        if (!Reminders.canNotify(context)) return
        val n = NotificationCompat.Builder(context, CH_COUNT)
            .setSmallIcon(R.drawable.ic_stat_review)
            .setContentTitle("Resting")
            .setContentText(next?.let { "Next: $it" } ?: "Next set coming up")
            .setWhen(endAtMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(openApp(context))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setTimeoutAfter((endAtMs - System.currentTimeMillis()).coerceAtLeast(1000L) + 2000L)
            .build()
        try { NotificationManagerCompat.from(context).notify(ID, n) } catch (_: SecurityException) {}
    }

    internal fun done(context: Context, next: String?) {
        channels(context)
        if (!Reminders.canNotify(context)) return
        val n = NotificationCompat.Builder(context, CH_DONE)
            .setSmallIcon(R.drawable.ic_stat_review)
            .setContentTitle("Rest over")
            .setContentText(next?.let { "Time for $it" } ?: "Time for your next set")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setTimeoutAfter(90_000L)
            .build()
        try { NotificationManagerCompat.from(context).notify(ID, n) } catch (_: SecurityException) {}
    }
}

class RestTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        RestTimer.done(context, intent.getStringExtra("next"))
    }
}
