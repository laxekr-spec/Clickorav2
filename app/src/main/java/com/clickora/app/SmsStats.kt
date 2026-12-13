package com.clickora.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.BaseColumns
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Calendar

data class SmsStatsSnapshot(
    val sent: Int = 0,
    val delivered: Int = 0,
    val failed: Int = 0,
    val unknown: Int = 0,
    val threads: Int = 0,
    val todaySent: Int = 0,
    val todayDelivered: Int = 0,
    val todayFailed: Int = 0,
    val todayUnknown: Int = 0,
    val todayThreads: Int = 0,
    val accessError: String? = null,
    val diagnostic: String? = null
)

object SmsStatsReader {
    private data class SmsRow(val id: Long, val type: Int, val date: Long, val dateSent: Long, val threadId: Long, val status: Int)

    private val sourceUris = listOf(
        Telephony.Sms.CONTENT_URI,
        Uri.parse("content://sms/sent"),
        Uri.parse("content://sms/failed")
    )

    fun read(context: Context): SmsStatsSnapshot {
        val permission = context.checkSelfPermission(android.Manifest.permission.READ_SMS)
        if (permission != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return SmsStatsSnapshot(accessError = "READ_SMS не выдан системе для Clickora. Открой настройки приложения → Разрешения → SMS.")
        }

        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val rows = LinkedHashMap<Long, SmsRow>()
        val queryReport = mutableListOf<String>()
        val projection = arrayOf(
            BaseColumns._ID,
            Telephony.Sms.TYPE,
            Telephony.Sms.DATE,
            Telephony.Sms.DATE_SENT,
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.STATUS
        )

        for (uri in sourceUris) {
            try {
                val cursor = context.contentResolver.query(
                    uri,
                    projection,
                    null,
                    null,
                    Telephony.Sms.DATE + " DESC"
                )
                if (cursor == null) {
                    queryReport += "${uri.lastPathSegment ?: "sms"}: cursor=null"
                    continue
                }
                cursor.use {
                    val idCol = it.getColumnIndex(BaseColumns._ID)
                    val typeCol = it.getColumnIndex(Telephony.Sms.TYPE)
                    val dateCol = it.getColumnIndex(Telephony.Sms.DATE)
                    val dateSentCol = it.getColumnIndex(Telephony.Sms.DATE_SENT)
                    val threadCol = it.getColumnIndex(Telephony.Sms.THREAD_ID)
                    val statusCol = it.getColumnIndex(Telephony.Sms.STATUS)
                    if (idCol < 0 || typeCol < 0 || dateCol < 0 || threadCol < 0 || statusCol < 0) {
                        queryReport += "${uri.lastPathSegment ?: "sms"}: нет нужных колонок"
                    } else {
                        var count = 0
                        while (it.moveToNext()) {
                            count++
                            val row = SmsRow(
                                id = it.getLong(idCol),
                                type = it.getInt(typeCol),
                                date = it.getLong(dateCol),
                                dateSent = if (dateSentCol >= 0 && !it.isNull(dateSentCol)) it.getLong(dateSentCol) else 0L,
                                threadId = it.getLong(threadCol),
                                status = it.getInt(statusCol)
                            )
                            rows[row.id] = row
                        }
                        queryReport += "${uri.lastPathSegment ?: "sms"}: $count"
                    }
                }
            } catch (e: SecurityException) {
                queryReport += "${uri.lastPathSegment ?: "sms"}: SecurityException"
            } catch (e: Exception) {
                queryReport += "${uri.lastPathSegment ?: "sms"}: ${e.javaClass.simpleName}"
            }
        }

        var sent = 0
        var delivered = 0
        var failed = 0
        var unknown = 0
        var todaySent = 0
        var todayDelivered = 0
        var todayFailed = 0
        var todayUnknown = 0
        var sentRows = 0
        var failedRows = 0
        var inboxRows = 0
        var outboxRows = 0
        var latestSentAt = 0L
        var latestAnyAt = 0L
        val typeCounts = sortedMapOf<Int, Int>()
        val typeLatestAt = sortedMapOf<Int, Long>()
        val allThreads = HashSet<Long>()
        val todayThreads = HashSet<Long>()

        for (row in rows.values) {
            typeCounts[row.type] = (typeCounts[row.type] ?: 0) + 1
            if (row.date > (typeLatestAt[row.type] ?: 0L)) typeLatestAt[row.type] = row.date
            if (row.date > latestAnyAt) latestAnyAt = row.date
            val today = row.date >= startOfToday
            when (row.type) {
                Telephony.Sms.MESSAGE_TYPE_SENT -> {
                    sentRows++
                    if (row.date > latestSentAt) latestSentAt = row.date
                    if (row.threadId >= 0) {
                        allThreads.add(row.threadId)
                        if (today) todayThreads.add(row.threadId)
                    }
                    if (row.status == Telephony.Sms.STATUS_FAILED) {
                        failed++
                        if (today) todayFailed++
                    } else {
                        sent++
                        if (today) todaySent++
                        if (row.status == Telephony.Sms.STATUS_COMPLETE) {
                            delivered++
                            if (today) todayDelivered++
                        } else {
                            unknown++
                            if (today) todayUnknown++
                        }
                    }
                }
                Telephony.Sms.MESSAGE_TYPE_FAILED -> {
                    failedRows++
                    if (row.threadId >= 0) {
                        allThreads.add(row.threadId)
                        if (today) todayThreads.add(row.threadId)
                    }
                    failed++
                    if (today) todayFailed++
                }
                Telephony.Sms.MESSAGE_TYPE_INBOX -> inboxRows++
                Telephony.Sms.MESSAGE_TYPE_OUTBOX -> outboxRows++
            }
        }

        val typeSummary = typeCounts.entries.joinToString(", ") { (type, count) -> "$type=$count@${typeLatestAt[type] ?: 0L}" }
        val diagnostic = "READ_SMS: выдано. Уникальных: ${rows.size}; SENT(2): $sentRows; FAILED(5): $failedRows; INBOX(1): $inboxRows; OUTBOX(4): $outboxRows; типы [${typeSummary}]; последняя дата в базе: $latestAnyAt; последняя отправка SENT: ${if (latestSentAt > 0) latestSentAt.toString() else "нет"}. Источники: ${queryReport.joinToString("; ")}. Читаются только метаданные."
        return SmsStatsSnapshot(
            sent = sent,
            delivered = delivered,
            failed = failed,
            unknown = unknown,
            threads = allThreads.size,
            todaySent = todaySent,
            todayDelivered = todayDelivered,
            todayFailed = todayFailed,
            todayUnknown = todayUnknown,
            todayThreads = todayThreads.size,
            diagnostic = diagnostic
        )
    }

    fun observe(context: Context, onChanged: () -> Unit): ContentObserver {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = onChanged()
            override fun onChange(selfChange: Boolean, uri: Uri?) = onChanged()
        }
        // Listen to every provider URI queried by read(), not only the base SMS URI.
        sourceUris.distinct().forEach { uri ->
            context.contentResolver.registerContentObserver(uri, true, observer)
        }
        return observer
    }

    fun stopObserve(context: Context, observer: ContentObserver) {
        try {
            context.contentResolver.unregisterContentObserver(observer)
        } catch (_: Exception) {
        }
    }
}

object SmsReportScheduler {
    private const val PREFS = "clickora_sms_report"

    fun schedule(context: Context, hour: Int, minute: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("hour", hour).putInt("minute", minute).putBoolean("enabled", true).apply()
        scheduleNext(context, hour, minute)
    }

    fun scheduleNext(context: Context, hour: Int, minute: Int) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = PendingIntent.getBroadcast(
            context, 7104, Intent(context, SmsDailyReportReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, intent)
    }
}

class SmsDailyReportReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("clickora_sms_report", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("enabled", false)) return
        val pending = goAsync()
        Thread {
            try {
                val s = SmsStatsReader.read(context)
                val report = if (s.accessError != null) "Ежедневный отчёт SMS недоступен: ${s.accessError}" else
                    "Автостатистика SMS за день: отправлено ${s.todaySent}, подтверждено статусом сети ${s.todayDelivered}, ошибок ${s.todayFailed}, без отчёта о доставке ${s.todayUnknown}, диалогов ${s.todayThreads}."
                prefs.edit().putString("last_report", report).putLong("last_report_at", System.currentTimeMillis()).apply()
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
                    NotificationChannel("clickora_sms_daily", "Отчёты Google SMS", NotificationManager.IMPORTANCE_DEFAULT)
                )
                val notification = NotificationCompat.Builder(context, "clickora_sms_daily")
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("Ежедневный отчёт Clickora")
                    .setContentText(report)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(report))
                    .setAutoCancel(true)
                    .build()
                try {
                    NotificationManagerCompat.from(context).notify(7104, notification)
                } catch (_: SecurityException) {
                }
                SmsReportScheduler.scheduleNext(context, prefs.getInt("hour", 20), prefs.getInt("minute", 0))
            } finally {
                pending.finish()
            }
        }.start()
    }
}

class SmsReportBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = context.getSharedPreferences("clickora_sms_report", Context.MODE_PRIVATE)
        if (prefs.getBoolean("enabled", false)) {
            SmsReportScheduler.scheduleNext(context, prefs.getInt("hour", 20), prefs.getInt("minute", 0))
        }
    }
}
