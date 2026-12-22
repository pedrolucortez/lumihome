package com.personalcontrol.center.feature.redmine

import com.personalcontrol.center.core.common.NotificationTonePlayer
import com.personalcontrol.center.core.common.SoundEvent
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.data.repository.RedmineRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

data class TimerTarget(val issueId: Int, val subject: String)

data class ActiveRedmineTimer(val issueId: Int, val subject: String, val startedMs: Long)

/** Cronômetro que o usuário pediu para parar, aguardando confirmar quantas horas registrar. */
data class PendingTimerStop(
    val timer: ActiveRedmineTimer,
    val elapsedMs: Long,
    val suggestedHours: Double,
    /** Quando o usuário iniciou outra tarefa com este cronômetro ligado: ela começa após a confirmação. */
    val thenStart: TimerTarget? = null,
)

enum class TimerToggleResult { STARTED, STOP_REQUESTED, SWITCH_REQUESTED }

object RedmineTimerMath {
    /** Arredonda para cima em blocos de 15 min, com mínimo de 15 min (como o Redmine costuma ser apontado). */
    fun roundedHours(elapsedMs: Long): Double {
        val raw = elapsedMs.coerceAtLeast(0L) / 3_600_000.0
        return (ceil(raw * 4.0) / 4.0).coerceAtLeast(0.25)
    }

    fun formatHours(hours: Double): String =
        if (hours % 1.0 == 0.0) hours.toInt().toString() else "%.2f".format(java.util.Locale.US, hours).trimEnd('0')

    fun formatElapsed(elapsedMs: Long): String {
        val totalMin = (elapsedMs.coerceAtLeast(0L) / 60_000L).toInt()
        return if (totalMin >= 60) "${totalMin / 60}h%02dm".format(totalMin % 60) else "${totalMin}m"
    }
}

/**
 * Cronômetro por tarefa do Redmine, compartilhado entre o painel e a tela de detalhes.
 *
 * O início é gravado em DataStore, então o cronômetro sobrevive a fechar o app ou reiniciar o
 * aparelho. Parar nunca registra horas sozinho: abre uma confirmação ([pendingStop]) e, se o
 * lançamento no Redmine falhar, o cronômetro continua ligado para o tempo não se perder.
 */
@Singleton
class RedmineTimerController @Inject constructor(
    private val preferences: UserPreferencesDataStore,
    private val repository: RedmineRepository,
    private val tones: NotificationTonePlayer,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val active: StateFlow<ActiveRedmineTimer?> = preferences.preferences
        .map { prefs ->
            val id = prefs.redmineTimerIssueId
            val startedMs = prefs.redmineTimerStartedMs
            if (id != null && startedMs != null) {
                ActiveRedmineTimer(id, prefs.redmineTimerSubject.orEmpty(), startedMs)
            } else {
                null
            }
        }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, null)

    private val _pendingStop = MutableStateFlow<PendingTimerStop?>(null)
    val pendingStop: StateFlow<PendingTimerStop?> = _pendingStop.asStateFlow()

    /** Liga o cronômetro da tarefa; se já está ligado nela, pede para parar; se está em outra, pede para trocar. */
    suspend fun toggle(target: TimerTarget): TimerToggleResult {
        val current = active.value
        return when {
            current == null -> {
                begin(target)
                TimerToggleResult.STARTED
            }
            current.issueId == target.issueId -> {
                requestStop(thenStart = null)
                TimerToggleResult.STOP_REQUESTED
            }
            else -> {
                requestStop(thenStart = target)
                TimerToggleResult.SWITCH_REQUESTED
            }
        }
    }

    fun requestStop(thenStart: TimerTarget? = null) {
        val timer = active.value ?: return
        val elapsed = (System.currentTimeMillis() - timer.startedMs).coerceAtLeast(0L)
        _pendingStop.value = PendingTimerStop(
            timer = timer,
            elapsedMs = elapsed,
            suggestedHours = RedmineTimerMath.roundedHours(elapsed),
            thenStart = thenStart,
        )
    }

    /** "Continuar": fecha a confirmação e deixa o cronômetro rodando. */
    fun cancelStop() {
        _pendingStop.value = null
    }

    suspend fun confirmStop(hours: Double, activityId: Int?): Result<Unit> {
        val pending = _pendingStop.value
            ?: return Result.failure(IllegalStateException("Nenhum cronômetro para registrar"))
        if (hours <= 0.0) return Result.failure(IllegalArgumentException("Informe um valor de horas válido"))
        val result = repository.logTime(pending.timer.issueId, hours, "Cronômetro do painel", activityId)
        if (result.isSuccess) finish(pending)
        return result
    }

    /** Para o cronômetro sem registrar nada. */
    suspend fun discardStop() {
        val pending = _pendingStop.value ?: return
        finish(pending)
    }

    private suspend fun finish(pending: PendingTimerStop) {
        preferences.clearRedmineTimer()
        _pendingStop.value = null
        val next = pending.thenStart
        if (next != null) begin(next) else tones.play(SoundEvent.TIMER_STOP)
    }

    private suspend fun begin(target: TimerTarget) {
        preferences.setRedmineTimer(target.issueId, target.subject, System.currentTimeMillis())
        tones.play(SoundEvent.TIMER_START)
        // Mesmo comportamento do apontamento manual: tarefa nova passa para "Em andamento".
        scope.launch { repository.autoMoveToInProgressIfNew(target.issueId) }
    }
}
