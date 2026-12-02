package ru.kupeec.schedulewidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ScheduleWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == "android.intent.action.PROVIDER_CHANGED") refreshAll(context)
    }

    override fun onEnabled(context: Context) { super.onEnabled(context); refreshAll(context) }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
            ids.forEach { update(context, manager, it) }
        }

        private fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)
            val now = System.currentTimeMillis()
            val events = CalendarRepository.events(context, now, 7)
            val next = events.firstOrNull { it.end >= now }
            val day = Calendar.getInstance()
            val dateTitle = SimpleDateFormat("EEEE, d MMMM", Locale("ru")).format(Date(now)).uppercase(Locale("ru"))
            views.setTextViewText(R.id.date_title, dateTitle)
            views.setTextViewText(R.id.day_number, SimpleDateFormat("d MMMM", Locale("ru")).format(Date(now)))

            if (!CalendarRepository.hasPermission(context)) {
                views.setTextViewText(R.id.status, "НУЖЕН ДОСТУП")
                views.setTextViewText(R.id.event_title, "Разреши доступ к календарю")
                views.setTextViewText(R.id.event_time, "Нажми, чтобы открыть приложение")
            } else if (next == null) {
                views.setTextViewText(R.id.status, "СВОБОДЕН")
                views.setTextViewText(R.id.event_title, "Нет ближайших событий")
                views.setTextViewText(R.id.event_time, "Можно отдыхать")
            } else {
                val busyNow = events.any { it.begin <= now && it.end > now }
                views.setTextViewText(R.id.status, if (busyNow) "ЗАНЯТ" else "СВОБОДЕН")
                views.setTextViewText(R.id.event_title, next.title)
                views.setTextViewText(R.id.event_time, CalendarRepository.formatTime(next) + if (next.location.isNotBlank()) " · ${next.location}" else "")
            }

            val openIntent = Intent(context, MainActivity::class.java)
            val openPending = PendingIntent.getActivity(context, 1, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_root, openPending)
            val addIntent = Intent(Intent.ACTION_INSERT).setData(android.provider.CalendarContract.Events.CONTENT_URI)
            val addPending = PendingIntent.getActivity(context, 2, addIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.add_button, addPending)

            views.removeAllViews(R.id.week_strip)
            val weekdays = listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС")
            val monday = Calendar.getInstance().apply { firstDayOfWeek = Calendar.MONDAY; set(Calendar.DAY_OF_WEEK, Calendar.MONDAY); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
            for (i in 0..6) {
                val date = (monday.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }
                val dateStart = date.timeInMillis
                val dateEnd = dateStart + 24L * 60L * 60L * 1000L
                val hasEvents = events.any { it.begin < dateEnd && it.end > dateStart }
                val tile = RemoteViews(context.packageName, R.layout.week_day_item)
                tile.setTextViewText(R.id.week_name, weekdays[i])
                tile.setTextViewText(R.id.week_date, date.get(Calendar.DAY_OF_MONTH).toString())
                tile.setTextViewText(R.id.week_dot, if (hasEvents) "•" else "")
                val isToday = date.get(Calendar.YEAR) == day.get(Calendar.YEAR) && date.get(Calendar.DAY_OF_YEAR) == day.get(Calendar.DAY_OF_YEAR)
                tile.setTextColor(R.id.week_date, if (isToday) Color.WHITE else Color.rgb(155, 170, 189))
                views.addView(R.id.week_strip, tile)
            }
            manager.updateAppWidget(id, views)
        }
    }
}
