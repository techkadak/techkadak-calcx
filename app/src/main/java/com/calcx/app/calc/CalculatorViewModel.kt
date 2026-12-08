package com.calcx.app.calc

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.calcx.app.data.HistoryStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.math.BigDecimal
import javax.inject.Inject

enum class CalcMode { BASIC, SCIENTIFIC }

data class CalcUiState(
    val display: String = "0",
    val expression: String = "",
    val history: List<CalcHistoryEntity> = emptyList(),
    val mode: CalcMode = CalcMode.BASIC,
    val error: String? = null
)

@HiltViewModel
class CalculatorViewModel @Inject constructor(
    private val historyStore: HistoryStore
) : ViewModel() {

    private val _state = MutableStateFlow(CalcUiState())
    val state: StateFlow<CalcUiState> = _state.asStateFlow()

    val history: StateFlow<List<CalcHistoryEntity>> = MutableStateFlow(emptyList())

    private val tokens = mutableListOf<CalculatorEngine.Token>()
    private val tokenText = mutableListOf<String>()

    init {
        viewModelScope.launch {
            _state.value = _state.value.copy(history = historyStore.getAll())
        }
    }

    fun refreshHistory() {
        viewModelScope.launch {
            _state.value = _state.value.copy(history = historyStore.getAll())
        }
    }

    fun inputDigit(digit: String) {
        val cur = _state.value
        if (cur.display == "0") {
            if (digit == "0") return
            updateDisplay(digit, digit)
        } else {
            updateDisplay(cur.display + digit, cur.expression + digit)
        }
    }

    fun inputDecimal() {
        val cur = _state.value
        if (cur.display.contains(".")) return
        updateDisplay(cur.display + ".", cur.expression + ".")
    }

    fun inputOperator(kind: CalculatorEngine.OpKind) {
        val cur = _state.value
        val symbol = kind.symbol
        addToken(symbol)
        val newExpr = cur.expression + " $symbol "
        val newDisplay = when (kind) {
            CalculatorEngine.OpKind.ADD, CalculatorEngine.OpKind.SUB,
            CalculatorEngine.OpKind.MUL, CalculatorEngine.OpKind.DIV -> "0"
            else -> cur.display
        }
        pushToken(CalculatorEngine.Token.Op(kind), newExpr, newDisplay)
    }

    fun inputSqrt() {
        val cur = _state.value
        pushToken(
            CalculatorEngine.Token.Op(CalculatorEngine.OpKind.SQRT),
            cur.expression + " √(",
            "√("
        )
    }

    fun inputParenthesis(open: Boolean) {
        val cur = _state.value
        if (open) {
            pushToken(CalculatorEngine.Token.LParen, cur.expression + "(", "(")
        } else {
            pushToken(CalculatorEngine.Token.RParen, cur.expression + ")", ")")
        }
    }

    fun inputClear() {
        tokens.clear()
        tokenText.clear()
        _state.value = _state.value.copy(display = "0", expression = "", error = null)
    }

    fun inputBackspace() {
        if (tokens.isEmpty()) return
        val removed = tokens.removeAt(tokens.lastIndex)
        tokenText.removeAt(tokenText.lastIndex)
        val expr = tokenText.joinToString(" ")
        val display = when (removed) {
            is CalculatorEngine.Token.Number -> restoredDisplay(expr)
            else -> "0"
        }
        _state.value = _state.value.copy(display = display, expression = expr)
    }

    fun evaluate() {
        val current = _state.value
        if (tokens.isEmpty()) return
        val result = CalculatorEngine.evaluate(tokens)
        if (result.error != null) {
            _state.value = current.copy(error = result.error)
            return
        }
        val value = result.value ?: return
        val formatted = CalculatorEngine.format(value)
        viewModelScope.launch {
            historyStore.insert(
                CalcHistoryEntity(
                    expression = current.expression.ifBlank { formatted },
                    result = formatted
                )
            )
            refreshHistory()
        }
        _state.value = current.copy(
            display = formatted,
            expression = formatted,
            error = null
        )
        tokens.clear()
        tokenText.clear()
        tokenText.add(formatted)
        tokens.add(CalculatorEngine.Token.Number(value))
    }

    fun switchMode(mode: CalcMode) {
        _state.value = _state.value.copy(mode = mode)
    }

    private fun updateDisplay(display: String, expression: String) {
        _state.value = _state.value.copy(display = display, expression = expression)
        if (expression.isNotEmpty()) {
            rebuildTokensFromExpression(expression)
        }
    }

    private fun rebuildTokensFromExpression(expr: String) {
        tokens.clear()
        tokenText.clear()
        val parts = expr.split(" ")
        for (p in parts) {
            if (p.isBlank()) continue
            when (p) {
                "+" -> { tokens.add(CalculatorEngine.Token.Op(CalculatorEngine.OpKind.ADD)); tokenText.add("+") }
                "−" -> { tokens.add(CalculatorEngine.Token.Op(CalculatorEngine.OpKind.SUB)); tokenText.add("−") }
                "×" -> { tokens.add(CalculatorEngine.Token.Op(CalculatorEngine.OpKind.MUL)); tokenText.add("×") }
                "÷" -> { tokens.add(CalculatorEngine.Token.Op(CalculatorEngine.OpKind.DIV)); tokenText.add("÷") }
                "(" -> { tokens.add(CalculatorEngine.Token.LParen); tokenText.add("(") }
                ")" -> { tokens.add(CalculatorEngine.Token.RParen); tokenText.add(")") }
                "√(" -> { tokens.add(CalculatorEngine.Token.Op(CalculatorEngine.OpKind.SQRT)); tokenText.add("√(") }
                else -> {
                    val num = p.replace(",", "").toBigDecimalOrNull()
                    if (num != null) {
                        tokens.add(CalculatorEngine.Token.Number(num))
                        tokenText.add(CalculatorEngine.format(num))
                    }
                }
            }
        }
    }

    private fun addToken(symbol: String) {
        val last = tokens.lastOrNull()
        if (last is CalculatorEngine.Token.Op) return
    }

    private fun pushToken(token: CalculatorEngine.Token, expr: String, text: String) {
        when (token) {
            is CalculatorEngine.Token.Op -> {
                val last = tokens.lastOrNull()
                if (last is CalculatorEngine.Token.Op) return
            }
            else -> {}
        }
        tokens.add(token)
        tokenText.add(text)
        _state.value = _state.value.copy(expression = expr, error = null)
    }

    private fun restoredDisplay(expr: String): String {
        val lastNum = tokens.lastOrNull()
        return when (lastNum) {
            is CalculatorEngine.Token.Number -> CalculatorEngine.format(lastNum.value)
            else -> "0"
        }
    }
}
