package com.personalcontrol.center.core.common

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

enum class LogLevel { INFO, WARN, ERROR }

data class LogEntry(
    val timestampMs: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
)

@Singleton
class AppLogger @Inject constructor() {
    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    fun info(tag: String, message: String) = append(LogLevel.INFO, tag, message)
    fun warn(tag: String, message: String) = append(LogLevel.WARN, tag, message)
    fun error(tag: String, message: String, throwable: Throwable? = null) {
        val fullMessage = if (throwable != null) "$message: ${throwable.message}" else message
        append(LogLevel.ERROR, tag, fullMessage)
    }

    fun clear() {
        _entries.value = emptyList()
    }

    private fun append(level: LogLevel, tag: String, message: String) {
        val safeTag = "PCC/$tag"
        when (level) {
            LogLevel.INFO -> Log.i(safeTag, message)
            LogLevel.WARN -> Log.w(safeTag, message)
            LogLevel.ERROR -> Log.e(safeTag, message)
        }
        val entry = LogEntry(
            timestampMs = System.currentTimeMillis(),
            level = level,
            tag = tag,
            message = message,
        )
        _entries.update { current ->
            (listOf(entry) + current).take(MAX_ENTRIES)
        }
    }

    companion object {
        private const val MAX_ENTRIES = 200
    }
}
