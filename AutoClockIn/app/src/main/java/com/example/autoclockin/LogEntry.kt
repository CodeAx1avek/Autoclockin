package com.example.autoclockin

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.lang.reflect.Type
import java.text.SimpleDateFormat
import java.util.*

data class LogEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val message: String,
    val type: LogType = LogType.INFO
) {
    val formattedTime: String
        get() = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestamp))

    val formattedDate: String
        get() = SimpleDateFormat("MMM dd", Locale.getDefault()).format(Date(timestamp))
}

enum class LogType {
    INFO, SUCCESS, WARNING, ERROR
}

object LogManager {
    private val gson = Gson()
    private val logType: Type = object : TypeToken<List<LogEntry>>() {}.type

    fun addLog(prefs: Prefs, message: String, type: LogType = LogType.INFO) {
        val entry = LogEntry(message = message, type = type)
        val logs = getLogs(prefs)
        logs.add(0, entry)
        // Keep only last 100 logs
        if (logs.size > 100) logs.removeLast()
        prefs.logsJson = gson.toJson(logs)
    }

    fun getLogs(prefs: Prefs): MutableList<LogEntry> {
        return gson.fromJson(prefs.logsJson, logType)?.toMutableList() ?: mutableListOf()
    }

    fun clearLogs(prefs: Prefs) {
        prefs.logsJson = "[]"
    }
}