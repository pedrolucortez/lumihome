package com.personalcontrol.center.core.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

enum class PomodoroPreset(val label: String, val minutes: Int) {
    FOCUS_25("25m", 25),
    FOCUS_50("50m", 50),
    BREAK_5("5m", 5),
}

data class PomodoroState(
    val preset: PomodoroPreset = PomodoroPreset.FOCUS_25,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val endsAtMs: Long? = null,
    val durationSeconds: Int = preset.minutes * 60,
    val completedCount: Int = 0,
    val justFinished: Boolean = false,
    val linkedIssueId: Int? = null,
    val linkedIssueSubject: String? = null,
    val completedHoursToLog: Double? = null,
) {
    fun formatRemaining(): String {
        val m = (remainingSeconds / 60).coerceAtLeast(0)
        val s = (remainingSeconds % 60).coerceAtLeast(0)
        val h = m / 60
        return if (h > 0) "%02d:%02d:%02d".format(h, m % 60, s) else "%02d:%02d".format(m, s)
    }

    fun suggestedLogHours(): Double = if (preset == PomodoroPreset.FOCUS_50) 1.0 else 0.5
}

@Singleton
class PomodoroController @Inject constructor(
    private val alarm: TimerAlarmPlayer,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickJob: Job? = null

    private val _state = MutableStateFlow(PomodoroState())
    val state: StateFlow<PomodoroState> = _state.asStateFlow()

    fun selectPreset(preset: PomodoroPreset) {
        alarm.stop()
        tickJob?.cancel()
        tickJob = null
        _state.update {
            it.copy(
                preset = preset,
                remainingSeconds = preset.minutes * 60,
                durationSeconds = preset.minutes * 60,
                isRunning = false,
                endsAtMs = null,
                justFinished = false,
                completedHoursToLog = null,
            )
        }
    }

    /** Define uma duração livre para o timer da Home. */
    fun selectMinutes(minutes: Int) = selectDuration(minutes * 60)

    fun selectDuration(seconds: Int) {
        alarm.stop()
        require(seconds in 1..86_399)
        tickJob?.cancel()
        tickJob = null
        _state.update {
            it.copy(
                preset = if (seconds == 300) PomodoroPreset.BREAK_5 else PomodoroPreset.FOCUS_25,
                durationSeconds = seconds,
                remainingSeconds = seconds,
                isRunning = false,
                endsAtMs = null,
                justFinished = false,
                linkedIssueId = null,
                linkedIssueSubject = null,
                completedHoursToLog = null,
            )
        }
    }

    fun startFocusForIssue(
        issueId: Int,
        issueSubject: String,
        preset: PomodoroPreset = PomodoroPreset.FOCUS_25,
    ) {
        alarm.stop()
        tickJob?.cancel()
        tickJob = null
        _state.update {
            it.copy(
                preset = preset,
                remainingSeconds = preset.minutes * 60,
                durationSeconds = preset.minutes * 60,
                isRunning = false,
                endsAtMs = null,
                justFinished = false,
                linkedIssueId = issueId,
                linkedIssueSubject = issueSubject,
                completedHoursToLog = null,
            )
        }
        toggleStartPause()
    }

    fun clearLinkedIssue() {
        _state.update {
            it.copy(
                linkedIssueId = null,
                linkedIssueSubject = null,
                completedHoursToLog = null,
            )
        }
    }

    fun toggleStartPause() {
        alarm.stop()
        val current = _state.value
        if (current.isRunning) {
            tickJob?.cancel()
            tickJob = null
            _state.update { it.copy(isRunning = false, endsAtMs = null) }
            return
        }
        val startSeconds = if (current.remainingSeconds <= 0) current.durationSeconds else current.remainingSeconds
        val deadline = System.currentTimeMillis() + startSeconds * 1_000L
        _state.update {
            it.copy(
                endsAtMs = deadline,
                remainingSeconds = startSeconds,
                isRunning = true,
                justFinished = false,
                completedHoursToLog = null,
            )
        }
        tickJob?.cancel()
        tickJob = scope.launch {
            while (true) {
                delay(1_000L)
                var finishedNow = false
                _state.update { s ->
                    if (!s.isRunning) return@update s
                    val next = (((s.endsAtMs ?: deadline) - System.currentTimeMillis() + 999L) / 1_000L).coerceAtLeast(0L).toInt()
                    if (next <= 0) {
                        finishedNow = true
                        val isFocus = s.preset != PomodoroPreset.BREAK_5
                        s.copy(
                            remainingSeconds = 0,
                            endsAtMs = null,
                            isRunning = false,
                            completedCount = s.completedCount + if (isFocus) 1 else 0,
                            justFinished = true,
                            completedHoursToLog = if (isFocus && s.linkedIssueId != null) {
                                s.suggestedLogHours()
                            } else {
                                null
                            },
                        )
                    } else {
                        s.copy(remainingSeconds = next)
                    }
                }
                if (finishedNow) {
                    alarm.start()
                    break
                }
            }
        }
    }

    fun reset() {
        alarm.stop()
        tickJob?.cancel()
        tickJob = null
        _state.update {
            it.copy(
                remainingSeconds = it.durationSeconds,
                isRunning = false,
                endsAtMs = null,
                justFinished = false,
                completedHoursToLog = null,
            )
        }
    }

    fun dismissFinished() {
        alarm.stop()
        _state.update {
            it.copy(
                justFinished = false,
                completedHoursToLog = null,
            )
        }
    }
}
