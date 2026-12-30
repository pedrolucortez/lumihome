package com.personalcontrol.center.feature.lumihome

import android.content.Context
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.MathContext
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class TimerScreenMode { TIMER, STOPWATCH }

data class Calculation(val expression: String, val result: String)
data class CalculatorState(
    val entry: String = "0",
    val accumulator: String? = null,
    val operator: String? = null,
    val fresh: Boolean = true,
    val lastOperator: String? = null,
    val lastOperand: String? = null,
    val expression: String = "",
    val history: List<Calculation> = emptyList(),
) {
    fun press(key: String): CalculatorState {
        if (key == "AC") return CalculatorState(history = history)
        if (entry == "Erro") return if (key.length == 1 && key[0].isDigit()) {
            CalculatorState(history = history).press(key)
        } else this
        if (key.length == 1 && key[0].isDigit()) {
            val next = if (fresh || entry == "0") key else (entry + key).take(16)
            return copy(entry = next, fresh = false, expression = if (operator == null) "" else expression,
                lastOperator = null, lastOperand = null)
        }
        if (key == ",") {
            val next = if (fresh) "0." else if ('.' !in entry) "$entry." else entry
            return copy(entry = next, fresh = false, expression = if (operator == null) "" else expression)
        }
        if (key == "±" || key == "%") {
            val number = entry.toBigDecimalOrNull() ?: return this
            val next = if (key == "±") number.negate() else number.movePointLeft(2)
            return copy(entry = next.stripTrailingZeros().toPlainString(), fresh = false)
        }
        if (key in setOf("+", "−", "×", "÷")) {
            val value = if (operator != null && !fresh && accumulator != null)
                calculate(accumulator, operator, entry) ?: return copy(entry = "Erro", operator = null)
            else if (operator != null && fresh) accumulator ?: entry else entry
            return copy(entry = value, accumulator = value, operator = key, fresh = true,
                expression = "${formatCalculator(value)} $key", lastOperator = null, lastOperand = null)
        }
        if (key == "=") {
            val op = operator ?: lastOperator ?: return this
            val left = if (operator != null) accumulator ?: entry else entry
            val right = if (operator != null) entry else lastOperand ?: return this
            val value = calculate(left, op, right) ?: return copy(entry = "Erro", operator = null)
            val line = "${formatCalculator(left)} $op ${formatCalculator(right)}"
            return copy(entry = value, accumulator = null, operator = null, fresh = true,
                lastOperator = op, lastOperand = right, expression = "$line =",
                history = (listOf(Calculation(line, formatCalculator(value))) + history).take(30))
        }
        return this
    }

    private fun calculate(a: String, op: String, b: String): String? = runCatching {
        val x = a.toBigDecimal()
        val y = b.toBigDecimal()
        val result = when (op) {
            "+" -> x.add(y, MathContext.DECIMAL64)
            "−" -> x.subtract(y, MathContext.DECIMAL64)
            "×" -> x.multiply(y, MathContext.DECIMAL64)
            "÷" -> x.divide(y, MathContext.DECIMAL64)
            else -> error("Operador inválido")
        }
        result.stripTrailingZeros().toPlainString()
    }.getOrNull()
}

internal fun formatCalculator(raw: String): String {
    val number = raw.toBigDecimalOrNull() ?: return raw
    val symbols = DecimalFormatSymbols.getInstance(Locale.forLanguageTag("pt-BR"))
    val format = DecimalFormat("#,##0", symbols)
    val integer = raw.substringBefore('.')
    val formatted = if (integer == "-0") "-0" else format.format(integer.toBigDecimalOrNull() ?: number)
    return if ('.' in raw) "$formatted,${raw.substringAfter('.')}" else formatted
}

data class StopwatchState(val accumulated: Long = 0, val startedAt: Long? = null) {
    fun elapsed(now: Long = SystemClock.elapsedRealtime()) = accumulated + (startedAt?.let { (now - it).coerceAtLeast(0) } ?: 0)
    val running get() = startedAt != null
}

@Singleton
class LumiToolsController @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("lumi_tools", Context.MODE_PRIVATE)
    private val stopwatchMutable = MutableStateFlow(StopwatchState())
    val stopwatch = stopwatchMutable.asStateFlow()
    private val timerScreenModeMutable = MutableStateFlow(TimerScreenMode.TIMER)
    val timerScreenMode = timerScreenModeMutable.asStateFlow()
    private val calculatorMutable = MutableStateFlow(CalculatorState(history = loadHistory()))
    val calculator = calculatorMutable.asStateFlow()

    fun showTimerMode() {
        timerScreenModeMutable.value = TimerScreenMode.TIMER
    }

    fun showStopwatchMode() {
        timerScreenModeMutable.value = TimerScreenMode.STOPWATCH
    }

    fun startStopwatch(resetFirst: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        val current = if (resetFirst) StopwatchState() else stopwatchMutable.value
        stopwatchMutable.value = if (current.running) current else current.copy(startedAt = now)
    }

    fun pauseStopwatch() {
        val current = stopwatchMutable.value
        if (!current.running) return
        val now = SystemClock.elapsedRealtime()
        stopwatchMutable.value = StopwatchState(current.elapsed(now))
    }

    fun toggleStopwatch() {
        val current = stopwatchMutable.value
        val now = SystemClock.elapsedRealtime()
        stopwatchMutable.value = if (current.running) StopwatchState(current.elapsed(now))
            else current.copy(startedAt = now)
    }
    fun resetStopwatch() { stopwatchMutable.value = StopwatchState() }
    fun press(key: String) {
        val previous = calculatorMutable.value
        val next = previous.press(key)
        calculatorMutable.value = next
        if (next.history != previous.history) saveHistory(next.history)
    }
    fun clearHistory() {
        calculatorMutable.value = calculatorMutable.value.copy(history = emptyList())
        saveHistory(emptyList())
    }
    private fun loadHistory(): List<Calculation> = runCatching {
        val array = JSONArray(prefs.getString("history", "[]"))
        (0 until array.length()).map { i ->
            val obj = array.getJSONObject(i)
            Calculation(obj.getString("expression"), obj.getString("result"))
        }
    }.getOrDefault(emptyList())
    private fun saveHistory(history: List<Calculation>) {
        val array = JSONArray()
        history.forEach { array.put(JSONObject().put("expression", it.expression).put("result", it.result)) }
        prefs.edit().putString("history", array.toString()).apply()
    }
}

internal fun formatStopwatch(ms: Long): String {
    val seconds = ms / 1000
    return "%02d:%02d:%02d".format(Locale.US, seconds / 3600, (seconds / 60) % 60, seconds % 60)
}
