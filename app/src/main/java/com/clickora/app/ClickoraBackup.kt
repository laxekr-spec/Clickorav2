package com.clickora.app

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/**
 * Exports user configuration only. Telegram authorization material is deliberately
 * excluded because its encryption key lives in Android Keystore and cannot be moved
 * safely to another installation.
 */
object ClickoraBackup {
    private const val SCHEMA = 1
    private val preferenceFiles = listOf(
        "clickora",
        "clickora_monitor",
        "clickora_monitor_stats",
        "clickora_accounts",
        "clickora_scheduled_actions",
        "clickora_migrations"
    )

    fun export(context: Context, uri: Uri) {
        val root = JSONObject()
            .put("format", "clickora-backup")
            .put("schema", SCHEMA)
            .put("createdAt", System.currentTimeMillis())
        val prefsJson = JSONObject()
        preferenceFiles.forEach { name ->
            val values = context.getSharedPreferences(name, Context.MODE_PRIVATE).all
            val entries = JSONObject()
            values.forEach { (key, value) ->
                val encoded = when (value) {
                    is String -> JSONObject().put("type", "string").put("value", value)
                    is Boolean -> JSONObject().put("type", "boolean").put("value", value)
                    is Int -> JSONObject().put("type", "int").put("value", value)
                    is Long -> JSONObject().put("type", "long").put("value", value)
                    is Float -> JSONObject().put("type", "float").put("value", value.toDouble())
                    is Set<*> -> JSONObject().put("type", "stringSet")
                        .put("value", JSONArray(value.filterIsInstance<String>()))
                    else -> null
                }
                if (encoded != null) entries.put(key, encoded)
            }
            prefsJson.put(name, entries)
        }
        root.put("preferences", prefsJson)
        val output = context.contentResolver.openOutputStream(uri)
            ?: error("Не удалось открыть файл для записи")
        output.bufferedWriter(Charsets.UTF_8).use { it.write(root.toString(2)) }
    }

    fun import(context: Context, uri: Uri) {
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Не удалось открыть файл резервной копии")
        val root = input.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
        require(root.optString("format") == "clickora-backup") {
            "Это не резервная копия Clickora"
        }
        require(root.optInt("schema", -1) == SCHEMA) {
            "Версия резервной копии не поддерживается"
        }
        val allPrefs = root.getJSONObject("preferences")
        preferenceFiles.forEach { name ->
            val entries = allPrefs.optJSONObject(name) ?: return@forEach
            val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            val keys = entries.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val item = entries.getJSONObject(key)
                when (item.optString("type")) {
                    "string" -> editor.putString(key, item.optString("value"))
                    "boolean" -> editor.putBoolean(key, item.optBoolean("value"))
                    "int" -> editor.putInt(key, item.optInt("value"))
                    "long" -> editor.putLong(key, item.optLong("value"))
                    "float" -> editor.putFloat(key, item.optDouble("value").toFloat())
                    "stringSet" -> {
                        val array = item.optJSONArray("value") ?: JSONArray()
                        val set = (0 until array.length()).map { array.getString(it) }.toSet()
                        editor.putStringSet(key, set)
                    }
                }
            }
            check(editor.commit()) { "Не удалось восстановить настройки $name" }
        }
        TelegramActionScheduler.restore(context)
    }
}
