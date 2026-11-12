package se.myos.app.health

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import se.myos.app.data.AppUse
import se.myos.app.data.ScreenDay
import java.time.LocalDate
import java.time.ZoneId

/**
 * Screen time from Android's usage stats (the same data Digital Wellbeing shows).
 * Needs "Usage access", which the user turns on in Android settings.
 */
object ScreenTime {

    // Raw values so this works on every Android version the app supports.
    private const val RESUMED = 1            // ACTIVITY_RESUMED / MOVE_TO_FOREGROUND
    private const val PAUSED = 2             // ACTIVITY_PAUSED / MOVE_TO_BACKGROUND
    private const val STOPPED = 23           // ACTIVITY_STOPPED
    private const val SCREEN_OFF = 16        // SCREEN_NON_INTERACTIVE
    private const val UNLOCKED = 18          // KEYGUARD_HIDDEN

    fun hasAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openSettings(context: Context) {
        val withPkg = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val plain = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { context.startActivity(withPkg) } catch (_: Exception) {
            try { context.startActivity(plain) } catch (_: Exception) {}
        }
    }

    /** Launchers don't count as screen time (you're between apps). */
    private fun launchers(pm: PackageManager): Set<String> = try {
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet()
    } catch (_: Exception) { emptySet() }

    private fun label(pm: PackageManager, pkg: String): String = try {
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) { pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() } }

    /** The last [days] days, today included (today is so far). Older days come from what's already saved. */
    fun read(context: Context, days: Int = 7): List<ScreenDay> {
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return emptyList()
        val pm = context.packageManager
        val skip = launchers(pm) + setOf("com.android.systemui", "com.sec.android.app.launcher")
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val now = System.currentTimeMillis()
        val out = mutableListOf<ScreenDay>()
        val labels = mutableMapOf<String, String>()

        for (i in 0 until days) {
            val day = today.minusDays(i.toLong())
            val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = minOf(day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), now)
            val events = try { usm.queryEvents(start, end) } catch (_: Exception) { null } ?: continue
            val perApp = mutableMapOf<String, Long>()
            var current: String? = null
            var since = 0L
            var unlocks = 0
            val e = UsageEvents.Event()
            fun close(at: Long) {
                val c = current ?: return
                if (c !in skip && at > since) perApp[c] = (perApp[c] ?: 0L) + (at - since)
                current = null
            }
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                when (e.eventType) {
                    RESUMED -> { close(e.timeStamp); current = e.packageName; since = e.timeStamp }
                    PAUSED, STOPPED -> if (e.packageName == current) close(e.timeStamp)
                    SCREEN_OFF -> close(e.timeStamp)
                    UNLOCKED -> unlocks++
                }
            }
            close(end)
            val apps = perApp.entries.map { (pkg, ms) -> pkg to (ms / 60000).toInt() }
                .filter { it.second >= 1 }.sortedByDescending { it.second }
            val total = apps.sumOf { it.second }
            out += ScreenDay(
                date = day, minutes = total, opens = unlocks,
                apps = apps.take(8).map { (pkg, m) -> AppUse(pkg, labels.getOrPut(pkg) { label(pm, pkg) }, m) },
            )
        }
        return out
    }
}
