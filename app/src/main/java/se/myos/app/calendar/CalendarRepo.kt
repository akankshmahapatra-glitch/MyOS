package se.myos.app.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

data class Cal(val id: Long, val name: String, val account: String, val color: Int, val writable: Boolean)

data class CalEvent(
    val eventId: Long,
    val calendarId: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val color: Int,
    val location: String,
) {
    val minutes: Int get() = if (allDay) 0 else ((end - begin) / 60000).toInt()
    fun startMin(zone: ZoneId = ZoneId.systemDefault()): Int = Instant.ofEpochMilli(begin).atZone(zone).toLocalTime().let { it.hour * 60 + it.minute }
    fun endMin(zone: ZoneId = ZoneId.systemDefault()): Int = Instant.ofEpochMilli(end).atZone(zone).toLocalTime().let { it.hour * 60 + it.minute }
}

/**
 * Android's calendar provider: every calendar synced to the phone, Google Calendar included.
 * Reads events to show them next to your tasks, and writes time blocks for tasks you schedule.
 */
object CalendarRepo {

    fun canRead(c: Context) = ContextCompat.checkSelfPermission(c, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    fun canWrite(c: Context) = ContextCompat.checkSelfPermission(c, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun calendars(c: Context): List<Cal> {
        if (!canRead(c)) return emptyList()
        val out = mutableListOf<Cal>()
        val proj = arrayOf(
            CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME, CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.VISIBLE,
        )
        try {
            c.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, proj, null, null, null)?.use { cur ->
                while (cur.moveToNext()) {
                    if (cur.getInt(5) == 0) continue
                    out += Cal(
                        id = cur.getLong(0), name = cur.getString(1) ?: "Calendar", account = cur.getString(2) ?: "",
                        color = cur.getInt(3), writable = cur.getInt(4) >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR,
                    )
                }
            }
        } catch (_: Exception) {}
        return out
    }

    /** Events overlapping [from]..[to] (inclusive days), optionally limited to some calendars. */
    fun events(c: Context, from: LocalDate, to: LocalDate, only: Set<Long>): List<CalEvent> {
        if (!canRead(c)) return emptyList()
        val zone = ZoneId.systemDefault()
        val start = from.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = to.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, start); ContentUris.appendId(it, end)
        }.build()
        val proj = arrayOf(
            CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.CALENDAR_ID, CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.DISPLAY_COLOR, CalendarContract.Instances.EVENT_LOCATION,
        )
        val out = mutableListOf<CalEvent>()
        try {
            c.contentResolver.query(uri, proj, null, null, CalendarContract.Instances.BEGIN + " ASC")?.use { cur ->
                while (cur.moveToNext()) {
                    val calId = cur.getLong(1)
                    if (only.isNotEmpty() && calId !in only) continue
                    out += CalEvent(
                        eventId = cur.getLong(0), calendarId = calId, title = cur.getString(2) ?: "(No title)",
                        begin = cur.getLong(3), end = cur.getLong(4), allDay = cur.getInt(5) == 1,
                        color = cur.getInt(6), location = cur.getString(7) ?: "",
                    )
                }
            }
        } catch (_: Exception) {}
        return out
    }

    /** Creates or moves the time block for a task. Returns the event id, or null if it couldn't be written. */
    fun upsertBlock(c: Context, calendarId: Long, eventId: Long?, title: String, begin: Long, end: Long, note: String): Long? {
        if (!canWrite(c)) return null
        val v = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, title)
            put(CalendarContract.Events.DESCRIPTION, note)
            put(CalendarContract.Events.DTSTART, begin)
            put(CalendarContract.Events.DTEND, end)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
        }
        return try {
            if (eventId != null) {
                val n = c.contentResolver.update(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId), v, null, null)
                if (n > 0) return eventId
            }
            c.contentResolver.insert(CalendarContract.Events.CONTENT_URI, v)?.lastPathSegment?.toLongOrNull()
        } catch (_: Exception) { null }
    }

    fun delete(c: Context, eventId: Long) {
        if (!canWrite(c)) return
        try { c.contentResolver.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId), null, null) } catch (_: Exception) {}
    }
}
