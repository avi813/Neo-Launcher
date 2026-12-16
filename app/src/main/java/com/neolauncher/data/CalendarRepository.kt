package com.neolauncher.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class CalendarRepository(private val context: Context) {

    fun hasPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    /** Upcoming event instances in the next two weeks. An empty id set means all calendars. */
    suspend fun upcoming(ids: Set<Long>, limit: Int = 4): List<CalEvent> = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val from = LocalDate.now().minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = now + 14L * 24L * 3600L * 1000L
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, from)
        ContentUris.appendId(builder, to)
        val selection = if (ids.isEmpty()) {
            null
        } else {
            "${CalendarContract.Instances.CALENDAR_ID} IN (${ids.joinToString(",")})"
        }
        val out = ArrayList<CalEvent>()
        try {
            context.contentResolver.query(
                builder.build(), INSTANCE_PROJECTION, selection, null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val allDay = c.getInt(4) == 1
                    var begin = c.getLong(2)
                    var end = c.getLong(3)
                    if (allDay) {
                        // All-day events are stored in UTC; map them onto local midnights.
                        begin = utcDayToLocal(begin, zone)
                        end = utcDayToLocal(end, zone)
                    }
                    if (end <= now) continue
                    val title = c.getString(1)?.takeIf { it.isNotBlank() } ?: "UNTITLED"
                    out += CalEvent(c.getLong(0), title, begin, end, allDay)
                }
            }
        } catch (e: SecurityException) {
            // Permission revoked while querying; treat as empty.
        }
        out.sortedBy { it.begin }.take(limit)
    }

    suspend fun calendars(): List<CalendarInfo> = withContext(Dispatchers.IO) {
        val out = ArrayList<CalendarInfo>()
        try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME),
                null, null, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            )?.use { c ->
                while (c.moveToNext()) {
                    out += CalendarInfo(c.getLong(0), c.getString(1) ?: "CALENDAR ${c.getLong(0)}")
                }
            }
        } catch (e: SecurityException) {
            // No permission yet.
        }
        out
    }

    private fun utcDayToLocal(ms: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
            .atStartOfDay(zone).toInstant().toEpochMilli()

    private companion object {
        val INSTANCE_PROJECTION = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
        )
    }
}
