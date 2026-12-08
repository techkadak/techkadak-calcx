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

        fun popOp(op: Token) {
            when (op) {
                is Token.Op -> {
                    val b = output.removeLastOrNull()
                    val a = output.removeLastOrNull()
                    if (a == null || b == null) { onError("Incomplete expression"); return }
                    output.addLast(applyOp(op.kind, a, b, onError))
                }
                Token.LParen -> onError("Unmatched parenthesis")
                else -> { /* ignore */ }
            }
        }

        var prev: Token? = null
        for (tok in tokens) {
            when (tok) {
                is Token.Number -> output.addLast(tok.value)
                is Token.Op -> {
                    val unary = when (tok.kind) {
                        OpKind.NEG -> prev == null || prev is Token.Op || prev == Token.LParen
                        OpKind.SQRT -> prev == null || prev is Token.Op || prev == Token.LParen
                        else -> false
                    }
                    if (unary) {
                        when (tok.kind) {
                            OpKind.NEG -> ops.addLast(tok)
                            OpKind.SQRT -> {
                                val operand = output.removeLastOrNull()
                                if (operand == null) { onError("√ needs operand"); return null }
                                if (operand.signum() < 0) { onError("√ of negative"); return null }
                                output.addLast(sqrt(operand))
                            }
                            else -> ops.addLast(tok)
                        }
                    } else {
                        val prec = precedence(tok.kind)
                        while (ops.isNotEmpty() && ops.last() is Token.Op &&
                            precedence((ops.last() as Token.Op).kind) >= prec
                        ) {
                            popOp(ops.removeLast())
                        }
                        ops.addLast(tok)
                    }
                }
                Token.LParen -> ops.addLast(tok)
                Token.RParen -> {
                    var matched = false
                    while (ops.isNotEmpty() && ops.last() != Token.LParen) {
                        popOp(ops.removeLast())
                    }
                    if (ops.isNotEmpty()) { ops.removeLast(); matched = true }
                    if (!matched) onError("Unmatched parenthesis")
                    // unary negation after close paren handled by natural ordering
                }
            }
            prev = tok
        }
        while (ops.isNotEmpty()) popOp(ops.removeLast())
        return output.lastOrNull()
    }

    private fun precedence(kind: OpKind): Int = when (kind) {
        OpKind.ADD, OpKind.SUB -> 1
        OpKind.MUL, OpKind.DIV -> 2
        OpKind.PERCENT -> 3
        OpKind.POW -> 4
        OpKind.SQRT, OpKind.NEG -> 5
    }

    private fun applyOp(kind: OpKind, a: BigDecimal, b: BigDecimal, onError: (String) -> Unit): BigDecimal =
        when (kind) {
            OpKind.ADD -> a.add(b, MC)
            OpKind.SUB -> a.subtract(b, MC)
            OpKind.MUL -> a.multiply(b, MC)
            OpKind.DIV -> {
                if (b.signum() == 0) { onError("Cannot divide by zero"); BigDecimal.ZERO }
                else a.divide(b, MC)
            }
            OpKind.PERCENT -> a.multiply(b.divide(BigDecimal(100), MC), MC)
            OpKind.POW -> {
                val exp = b.toInt()
                var r = BigDecimal.ONE
                // a^b via repeated multiplication for integer exponents
                repeat(Math.abs(exp)) { r = r.multiply(a, MC) }
                if (exp < 0) BigDecimal.ONE.divide(r, MC) else r
            }
            OpKind.SQRT -> sqrt(a)
            OpKind.NEG -> a.negate()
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
