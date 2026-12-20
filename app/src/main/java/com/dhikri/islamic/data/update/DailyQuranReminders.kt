package com.dhikri.islamic.data.update

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.dhikri.islamic.MainActivity
import java.util.Calendar

object DailyQuranReminders {

    const val ACTION_DAILY_WIRD = "com.dhikri.islamic.ACTION_DAILY_WIRD"
    const val ACTION_FRIDAY_KAHF = "com.dhikri.islamic.ACTION_FRIDAY_KAHF"
    const val ACTION_NIGHTLY_MULK = "com.dhikri.islamic.ACTION_NIGHTLY_MULK"

    const val EXTRA_OPEN_PAGE = "extra_open_page"
    const val EXTRA_OPEN_SURAH_ID = "extra_open_surah_id"
    const val EXTRA_OPEN_AYAH = "extra_open_ayah"

    private const val PREFS_NAME = "dhikri_quran_reminders_prefs"
    private const val KEY_WIRD = "wird_enabled"
    private const val KEY_KAHF = "kahf_enabled"
    private const val KEY_MULK = "mulk_enabled"

    private const val CHANNEL_ID = "dhikri_quran_daily_reminders"
    private const val REQ_WIRD = 4101
    private const val REQ_KAHF = 4102
    private const val REQ_MULK = 4103

    private const val NOTIF_WIRD = 4201
    private const val NOTIF_KAHF = 4202
    private const val NOTIF_MULK = 4203

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_ID,
            "تذكيرات الورد والسنن",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "تذكير الورد اليومي وسورة الكهف يوم الجمعة وسورة الملك قبل النوم"
            enableVibration(true)
        }
        mgr.createNotificationChannel(ch)
    }

    fun isWirdEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_WIRD, false)

    fun isKahfEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_KAHF, false)

    fun isMulkEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_MULK, false)

    fun setWirdEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_WIRD, enabled).apply()
        if (enabled) scheduleWird(context) else cancel(context, REQ_WIRD, ACTION_DAILY_WIRD)
    }

    fun setKahfEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_KAHF, enabled).apply()
        if (enabled) scheduleFridayKahf(context) else cancel(context, REQ_KAHF, ACTION_FRIDAY_KAHF)
    }

    fun setMulkEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_MULK, enabled).apply()
        if (enabled) scheduleNightlyMulk(context) else cancel(context, REQ_MULK, ACTION_NIGHTLY_MULK)
    }

    fun rescheduleAllEnabled(context: Context) {
        ensureChannel(context)
        if (isWirdEnabled(context)) scheduleWird(context)
        if (isKahfEnabled(context)) scheduleFridayKahf(context)
        if (isMulkEnabled(context)) scheduleNightlyMulk(context)
    }

    fun scheduleWird(context: Context) {
        val next = nextDailyMillis(hour = 20, minute = 30)
        scheduleAlarm(context, REQ_WIRD, ACTION_DAILY_WIRD, next)
    }

    fun scheduleFridayKahf(context: Context) {
        val next = nextWeeklyMillis(Calendar.FRIDAY, hour = 9, minute = 0)
        scheduleAlarm(context, REQ_KAHF, ACTION_FRIDAY_KAHF, next)
    }

    fun scheduleNightlyMulk(context: Context) {
        val next = nextDailyMillis(hour = 22, minute = 0)
        scheduleAlarm(context, REQ_MULK, ACTION_NIGHTLY_MULK, next)
    }

    private fun nextDailyMillis(hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis + 15_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    private fun nextWeeklyMillis(dayOfWeek: Int, hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, dayOfWeek)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis + 15_000L) {
                add(Calendar.WEEK_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    private fun scheduleAlarm(context: Context, reqCode: Int, action: String, triggerAtMillis: Long) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply { this.action = action }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }.onFailure {
            runCatching { alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi) }
        }
    }

    private fun cancel(context: Context, reqCode: Int, action: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply { this.action = action }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pi)
        pi.cancel()
    }

    fun showReminderNotification(
        context: Context,
        notifId: Int,
        title: String,
        body: String,
        openPage: Int,
        openSurahId: Int,
        openAyah: Int = 1
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_PAGE, openPage)
            putExtra(EXTRA_OPEN_SURAH_ID, openSurahId)
            putExtra(EXTRA_OPEN_AYAH, openAyah)
        }
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notifId, notif) }
    }

    fun handleAction(context: Context, action: String) {
        when (action) {
            ACTION_DAILY_WIRD -> {
                showReminderNotification(
                    context = context,
                    notifId = NOTIF_WIRD,
                    title = "وردك اليومي من القرآن",
                    body = "دقائق هادئة مع كتاب الله تكمل بها ختمتك اليوم — اضغط للمتابعة.",
                    openPage = 0, // 0 = Home / continue reading
                    openSurahId = 0,
                    openAyah = 0
                )
                if (isWirdEnabled(context)) scheduleWird(context)
            }
            ACTION_FRIDAY_KAHF -> {
                showReminderNotification(
                    context = context,
                    notifId = NOTIF_KAHF,
                    title = "جمعة مباركة • سورة الكهف",
                    body = "نورٌ ما بين الجمعتين — اضغط لفتح سورة الكهف مباشرة.",
                    openPage = 293,
                    openSurahId = 18,
                    openAyah = 1
                )
                if (isKahfEnabled(context)) scheduleFridayKahf(context)
            }
            ACTION_NIGHTLY_MULK -> {
                showReminderNotification(
                    context = context,
                    notifId = NOTIF_MULK,
                    title = "قبل النوم • سورة الملك",
                    body = "لا تنسَ وردك من سورة الملك قبل النوم — اضغط للفتح مباشرة.",
                    openPage = 562,
                    openSurahId = 67,
                    openAyah = 1
                )
                if (isMulkEnabled(context)) scheduleNightlyMulk(context)
            }
        }
    }
}
