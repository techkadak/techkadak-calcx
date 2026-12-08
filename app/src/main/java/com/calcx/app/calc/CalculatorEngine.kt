package com.calcx.app.calc

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Pure Kotlin arithmetic engine for the basic calculator mode.
 * Uses BigDecimal for correct decimal arithmetic. No Android dependencies,
 * so it is fully unit-testable on the JVM.
 */
object CalculatorEngine {

    private val MC = MathContext(34)

    sealed class Token {
        data class Number(val value: BigDecimal) : Token()
        data class Op(val kind: OpKind) : Token()
        object LParen : Token()
        object RParen : Token()
    }

    enum class OpKind(val symbol: String) {
        ADD("+"), SUB("−"), MUL("×"), DIV("÷"), PERCENT("%"),
        POW("xʸ"), SQRT("√"), NEG("±")
    }

    data class EvalResult(
        val value: BigDecimal?,
        val error: String?
    )

    /** Evaluate a token stream. Returns null value + error message on failure. */
    fun evaluate(tokens: List<Token>): EvalResult {
        val errors = mutableListOf<String>()
        val value = try {
            shuntingYard(tokens) { e -> errors.add(e) }
        } catch (e: Exception) {
            errors.add(e.message ?: "Error")
            null
        }
        return EvalResult(value, errors.firstOrNull())
    }

    /** Shunting-yard with support for unary minus, sqrt, power, percent. */
    private fun shuntingYard(tokens: List<Token>, onError: (String) -> Unit): BigDecimal? {
        val output = ArrayDeque<BigDecimal>()
        val ops = ArrayDeque<Token>()

        // Apply the operator at the top of the ops stack. Returns false on error.
        fun popAtom(): Boolean {
            val op = ops.removeLastOrNull() ?: return true
            when (op) {
                is Token.Op -> {
                    when (op.kind) {
                        OpKind.SQRT, OpKind.NEG -> {
                            val operand = output.removeLastOrNull()
                            if (operand == null) { onError("Incomplete expression"); return false }
                            val value = if (op.kind == OpKind.SQRT) {
                                if (operand.signum() < 0) { onError("√ of negative"); return false }
                                sqrt(operand)
                            } else {
                                operand.negate()
                            }
                            output.addLast(value)
                        }
                        else -> {
                            val b = output.removeLastOrNull()
                            val a = output.removeLastOrNull()
                            if (a == null || b == null) { onError("Incomplete expression"); return false }
                            val result = when (op.kind) {
                                OpKind.ADD -> a.add(b, MC)
                                OpKind.SUB -> a.subtract(b, MC)
                                OpKind.MUL -> a.multiply(b, MC)
                                OpKind.DIV -> {
                                    if (b.signum() == 0) { onError("Cannot divide by zero"); return false }
                                    a.divide(b, MC)
                                }
                                OpKind.PERCENT -> a.multiply(b.divide(BigDecimal(100), MC), MC)
                                OpKind.POW -> {
                                    val exp = b.toInt()
                                    var r = BigDecimal.ONE
                                    repeat(Math.abs(exp)) { r = r.multiply(a, MC) }
                                    if (exp < 0) BigDecimal.ONE.divide(r, MC) else r
                                }
                                else -> a
                            }
                            output.addLast(result)
                        }
                    }
                }
                Token.LParen -> { onError("Unmatched parenthesis"); return false }
                else -> {}
            }
            return true
        }

        var prev: Token? = null
        for (tok in tokens) {
            when (tok) {
                is Token.Number -> {
                    output.addLast(tok.value)
                    // Apply a pending unary op (√ or negate) directly to this number.
                    while (ops.isNotEmpty() && ops.last() is Token.Op &&
                        ((ops.last() as Token.Op).kind == OpKind.SQRT ||
                            (ops.last() as Token.Op).kind == OpKind.NEG)
                    ) {
                        if (!popAtom()) return null
                    }
                }
                is Token.Op -> {
                    val unary = when (tok.kind) {
                        OpKind.NEG -> prev == null || prev is Token.Op || prev == Token.LParen
                        OpKind.SQRT -> prev == null || prev is Token.Op || prev == Token.LParen
                        else -> false
                    }
                    if (unary) {
                        if (tok.kind == OpKind.NEG || tok.kind == OpKind.SQRT) {
                            ops.addLast(tok)
                        } else {
                            ops.addLast(Token.Op(OpKind.NEG))
                        }
                    } else {
                        val prec = precedence(tok.kind)
                        while (ops.isNotEmpty() && ops.last() is Token.Op &&
                            precedence((ops.last() as Token.Op).kind) >= prec &&
                            !(tok.kind == OpKind.POW && precedence((ops.last() as Token.Op).kind) == prec)
                        ) {
                            if (!popAtom()) return null
                        }
                        ops.addLast(tok)
                    }
                }
                Token.LParen -> ops.addLast(tok)
                Token.RParen -> {
                    var matched = false
                    while (ops.isNotEmpty() && ops.last() != Token.LParen) {
                        if (!popAtom()) return null
                    }
                    if (ops.isNotEmpty()) { ops.removeLast(); matched = true }
                    if (!matched) { onError("Unmatched parenthesis"); return null }
                    // Apply a unary op (√ / negate) that wrapped the parenthesized group.
                    while (ops.isNotEmpty() && ops.last() is Token.Op &&
                        ((ops.last() as Token.Op).kind == OpKind.SQRT ||
                            (ops.last() as Token.Op).kind == OpKind.NEG)
                    ) {
                        if (!popAtom()) return null
                    }
                }
            }
            prev = tok
        }
        while (ops.isNotEmpty()) {
            if (!popAtom()) return null
        }
        return output.lastOrNull()
    }

    private fun precedence(kind: OpKind): Int = when (kind) {
        OpKind.ADD, OpKind.SUB -> 1
        OpKind.MUL, OpKind.DIV -> 2
        OpKind.PERCENT -> 3
        OpKind.POW -> 4
        OpKind.SQRT, OpKind.NEG -> 5
    }

    private fun sqrt(value: BigDecimal): BigDecimal {
        if (value.signum() == 0) return BigDecimal.ZERO
        var guess = BigDecimal(java.lang.Math.sqrt(value.toDouble()))
        repeat(20) {
            guess = guess.add(value.divide(guess, MC), MC).divide(BigDecimal(2), MC)
        }
        return guess.round(MathContext(16))
    }

    /** Nice display formatting — strips trailing zeros. */
    fun format(value: BigDecimal): String =
        value.stripTrailingZeros().toPlainString().let {
            if (it == "-0") "0" else it
        }

    /** Format with thousands separators for display. */
    fun formatGrouped(value: BigDecimal): String {
        val plain = format(value)
        val neg = plain.startsWith("-")
        val body = if (neg) plain.substring(1) else plain
        val parts = body.split(".")
        val intPart = parts[0]
        val grouped = intPart.reversed().chunked(3).joinToString(",").reversed()
        return (if (neg) "-" else "") + grouped + if (parts.size > 1) ".${parts[1]}" else ""
    }

    fun isInteger(value: BigDecimal): Boolean =
        value.stripTrailingZeros().scale() <= 0
}
