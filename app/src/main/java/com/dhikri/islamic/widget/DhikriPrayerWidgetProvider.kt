package com.dhikri.islamic.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.dhikri.islamic.MainActivity
import com.dhikri.islamic.R
import com.dhikri.islamic.domain.util.PrayerTimesCalculator

class DhikriPrayerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.getSharedPreferences("dhikri_prayer_alarm_prefs", Context.MODE_PRIVATE)
        val cityName = prefs.getString("city_name", "عمّان") ?: "عمّان"
        val schedule = runCatching {
            PrayerTimesCalculator.computeSchedule(cityName, System.currentTimeMillis())
        }.getOrNull()

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            5101,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_dhikri_prayer)
            views.setTextViewText(R.id.widget_city, cityName)
            if (schedule != null) {
                views.setTextViewText(R.id.widget_prayer_name, schedule.nextPrayer.nameArabic)
                views.setTextViewText(R.id.widget_prayer_time, schedule.nextPrayer.formatted12h())
            } else {
                views.setTextViewText(R.id.widget_prayer_name, "ذِكري")
                views.setTextViewText(R.id.widget_prayer_time, "--:--")
            }
            views.setOnClickPendingIntent(R.id.widget_root, pi)
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}
