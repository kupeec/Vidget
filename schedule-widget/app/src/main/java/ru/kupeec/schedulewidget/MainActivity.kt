package ru.kupeec.schedulewidget

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.CalendarContract
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val requestCalendar = 41
    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildShell()
        if (!CalendarRepository.hasPermission(this)) {
            requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), requestCalendar)
        } else renderSchedule()
    }

    private fun buildShell() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(16))
            setBackgroundColor(Color.rgb(16, 21, 29))
        }
        val title = TextView(this).apply {
            text = "Моё расписание"
            textSize = 26f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        root.addView(title)
        val subtitle = TextView(this).apply {
            text = "События из календарей, синхронизированных с телефоном"
            textSize = 13f
            setTextColor(Color.rgb(155, 170, 189))
            setPadding(0, dp(6), 0, dp(18))
        }
        root.addView(subtitle)
        val add = Button(this).apply {
            text = "+ Добавить событие"
            setOnClickListener { startActivity(Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)) }
        }
        root.addView(add, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(12), 0, dp(20)) }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    private fun renderSchedule() {
        content.removeAllViews()
        val events = CalendarRepository.events(this, System.currentTimeMillis(), 14)
        if (events.isEmpty()) {
            addText(if (CalendarRepository.hasPermission(this)) "На ближайшие две недели событий нет." else "Нужен доступ к календарю.", 15f, Color.WHITE, 20)
            return
        }
        var lastDay = ""
        events.forEach { event ->
            val day = java.text.SimpleDateFormat("EEEE, d MMMM", java.util.Locale("ru")).format(java.util.Date(event.begin))
            if (day != lastDay) {
                addText(day.replaceFirstChar { it.uppercase() }, 14f, Color.rgb(108, 168, 255), 12)
                lastDay = day
            }
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                setBackgroundColor(Color.rgb(32, 43, 57))
            }
            val name = TextView(this).apply { text = event.title; textSize = 16f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD }
            card.addView(name)
            val details = TextView(this).apply {
                text = CalendarRepository.formatTime(event) + if (event.location.isNotBlank()) "\n${event.location}" else ""
                textSize = 12f
                setTextColor(Color.rgb(155, 170, 189))
                setPadding(0, dp(5), 0, 0)
            }
            card.addView(details)
            card.setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.withAppendedPath(CalendarContract.Events.CONTENT_URI, event.id.toString()))) }
            content.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })
        }
    }

    private fun addText(value: String, size: Float, color: Int, top: Int) {
        val view = TextView(this).apply { text = value; textSize = size; setTextColor(color); setPadding(0, dp(top), 0, dp(8)) }
        content.addView(view)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == requestCalendar && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            ScheduleWidgetProvider.refreshAll(this)
            renderSchedule()
        } else if (requestCode == requestCalendar) {
            Toast.makeText(this, "Без доступа к календарю виджет не сможет показать события", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::content.isInitialized && CalendarRepository.hasPermission(this)) {
            renderSchedule()
            ScheduleWidgetProvider.refreshAll(this)
        }
    }
}
