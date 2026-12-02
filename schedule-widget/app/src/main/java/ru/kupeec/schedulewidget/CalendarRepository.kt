package ru.kupeec.schedulewidget

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.provider.CalendarContract
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class CalendarEvent(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean, val location: String)

object CalendarRepository {
    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun events(context: Context, from: Long = System.currentTimeMillis(), days: Int = 7): List<CalendarEvent> {
        if (!hasPermission(context)) return emptyList()
        val end = from + days * 24L * 60L * 60L * 1000L
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        android.content.ContentUris.appendId(builder, from)
        android.content.ContentUris.appendId(builder, end)
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION
        )
        val result = mutableListOf<CalendarEvent>()
        var cursor: Cursor? = null
        try {
            cursor = context.contentResolver.query(builder.build(), projection, null, null, CalendarContract.Instances.BEGIN + " ASC")
            cursor?.use {
                val id = it.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val title = it.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val begin = it.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val finish = it.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDay = it.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val location = it.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)
                while (it.moveToNext()) result += CalendarEvent(
                    it.getLong(id), it.getString(title) ?: "Без названия", it.getLong(begin), it.getLong(finish), it.getInt(allDay) == 1, it.getString(location) ?: ""
                )
            }
        } catch (_: SecurityException) { return emptyList() }
        return result
    }

    fun formatTime(event: CalendarEvent): String {
        if (event.allDay) return "Весь день"
        val day = SimpleDateFormat("d MMM", Locale("ru")).format(Date(event.begin))
        val start = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(event.begin))
        val end = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(event.end))
        val today = SimpleDateFormat("d MMM", Locale("ru")).format(Date())
        return (if (day == today) "Сегодня" else day) + " · $start–$end"
    }

    fun weekDays(): List<Calendar> = (0..6).map { offset ->
        Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            add(Calendar.DAY_OF_MONTH, offset)
        }
    }
}
