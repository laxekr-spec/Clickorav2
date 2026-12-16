package com.clickora.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

object TelegramActionScheduler {
    const val ACTION_SEND = "com.clickora.app.SCHEDULED_SEND"
    const val ACTION_CALLBACK = "com.clickora.app.SCHEDULED_CALLBACK"
    private const val PREFS = "clickora_scheduled_actions"

    fun scheduleSend(context: Context, accountId: String, chatId: Long, text: String, atMillis: Long): String =
        schedule(context, ACTION_SEND, accountId, chatId, 0L, "", text, atMillis)

    fun scheduleCallback(context: Context, accountId: String, chatId: Long, messageId: Long, buttonText: String, atMillis: Long): String =
        schedule(context, ACTION_CALLBACK, accountId, chatId, messageId, buttonText, "", atMillis)

    private fun schedule(context: Context, action: String, account: String, chat: Long, message: Long, button: String, text: String, at: Long): String {
        require(at > System.currentTimeMillis()) { "Выбери время в будущем" }
        val id = System.currentTimeMillis().toString() + "_" + chat
        val intent = Intent(context, ScheduledTelegramActionReceiver::class.java).setAction(action)
            .putExtra("id", id).putExtra("account", account).putExtra("chat", chat)
            .putExtra("message", message).putExtra("button", button).putExtra("text", text)
        val pending = PendingIntent.getBroadcast(context, id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= 23) alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        else alarm.set(AlarmManager.RTC_WAKEUP, at, pending)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val list = try { JSONArray(prefs.getString("items", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
        list.put(JSONObject().put("id", id).put("at", at).put("kind", if (action == ACTION_SEND) "send" else "callback")
            .put("chat", chat).put("message", message).put("account", account).put("text", text).put("button", button))
        prefs.edit().putString("items", list.toString()).apply()
        return id
    }

    fun restore(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val old = try { JSONArray(prefs.getString("items", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
        val remaining = JSONArray()
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (i in 0 until old.length()) {
            val item = old.optJSONObject(i) ?: continue
            val at = item.optLong("at", 0L)
            if (at <= System.currentTimeMillis()) continue
            val id = item.optString("id")
            val kind = item.optString("kind")
            val action = if (kind == "send") ACTION_SEND else ACTION_CALLBACK
            val intent = Intent(context, ScheduledTelegramActionReceiver::class.java).setAction(action)
                .putExtra("id", id)
                .putExtra("account", item.optString("account"))
                .putExtra("chat", item.optLong("chat"))
                .putExtra("message", item.optLong("message"))
                .putExtra("button", item.optString("button"))
                .putExtra("text", item.optString("text"))
            val pending = PendingIntent.getBroadcast(
                context, id.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (Build.VERSION.SDK_INT >= 23) alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            else alarm.set(AlarmManager.RTC_WAKEUP, at, pending)
            remaining.put(item)
        }
        prefs.edit().putString("items", remaining.toString()).apply()
    }

    internal fun markFinished(context: Context, id: String, status: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val old = try { JSONArray(prefs.getString("items", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
        val next = JSONArray()
        for (i in 0 until old.length()) {
            val item = old.getJSONObject(i)
            if (item.optString("id") != id) next.put(item)
        }
        prefs.edit().putString("items", next.toString()).putString("last_status", status).apply()
    }
}

class ScheduledTelegramActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val id = intent.getStringExtra("id").orEmpty()
            try {
                TelegramRuntime.start(context.applicationContext)
                val account = intent.getStringExtra("account").orEmpty()
                check(TelegramRuntime.awaitReady(account, 60_000L)) { "Telegram не подключился к назначенному времени" }
                val chat = intent.getLongExtra("chat", 0L)
                when (intent.action) {
                    TelegramActionScheduler.ACTION_SEND -> {
                        TelegramRuntime.sendText(chat, intent.getStringExtra("text").orEmpty(), account)
                        TelegramActionScheduler.markFinished(context, id, "Отложенное сообщение отправлено")
                    }
                    TelegramActionScheduler.ACTION_CALLBACK -> {
                        TelegramRuntime.clickCallbackForMessage(account, chat, intent.getLongExtra("message", 0L), intent.getStringExtra("button").orEmpty())
                        TelegramActionScheduler.markFinished(context, id, "Отложенная callback-кнопка нажата")
                    }
                    else -> TelegramActionScheduler.markFinished(context, id, "Неизвестное действие")
                }
            } catch (e: Exception) {
                TelegramActionScheduler.markFinished(context, id, "Ошибка отложенного действия: ${e.message ?: "неизвестно"}")
            } finally { pending.finish() }
        }
    }
}
