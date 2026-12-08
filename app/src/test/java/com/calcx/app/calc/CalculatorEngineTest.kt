package com.calcx.app.calc

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.math.BigDecimal

class CalculatorEngineTest {

    private fun num(v: String) = CalculatorEngine.Token.Number(BigDecimal(v))

    private fun eval(tokens: List<CalculatorEngine.Token>): String? {
        val r = CalculatorEngine.evaluate(tokens)
        return r.error ?: r.value?.let { CalculatorEngine.format(it) }
    }

    @Test
    fun `addition works`() {
        assertThat(eval(listOf(num("2"), op(CalculatorEngine.OpKind.ADD), num("3")))).isEqualTo("5")
    }

    @Test
    fun `subtraction works`() {
        assertThat(eval(listOf(num("10"), op(CalculatorEngine.OpKind.SUB), num("4")))).isEqualTo("6")
    }

    @Test
    fun `multiplication works`() {
        assertThat(eval(listOf(num("6"), op(CalculatorEngine.OpKind.MUL), num("7")))).isEqualTo("42")
    }

    @Test
    fun `division works`() {
        assertThat(eval(listOf(num("10"), op(CalculatorEngine.OpKind.DIV), num("4")))).isEqualTo("2.5")
    }

    @Test
    fun `divide by zero returns error`() {
        val r = CalculatorEngine.evaluate(listOf(num("1"), op(CalculatorEngine.OpKind.DIV), num("0")))
        assertThat(r.value).isNull()
        assertThat(r.error).isNotNull()
    }

    @Test
    fun `operator precedence - multiplication before addition`() {
        assertThat(eval(listOf(num("2"), op(CalculatorEngine.OpKind.ADD), num("3"), op(CalculatorEngine.OpKind.MUL), num("4")))).isEqualTo("14")
    }

    @Test
    fun `parentheses group expressions`() {
        val tokens = listOf(
            CalculatorEngine.Token.LParen,
            num("2"), op(CalculatorEngine.OpKind.ADD), num("3"),
            CalculatorEngine.Token.RParen,
            op(CalculatorEngine.OpKind.MUL), num("4")
        )
        assertThat(eval(tokens)).isEqualTo("20")
    }

    @Test
    fun `percent works`() {
        assertThat(eval(listOf(num("200"), op(CalculatorEngine.OpKind.PERCENT), num("10")))).isEqualTo("20")
    }

    @Test
    fun `sqrt works`() {
        assertThat(eval(listOf(op(CalculatorEngine.OpKind.SQRT), num("16")))).isEqualTo("4")
    }

    @Test
    fun `negative sqrt returns error`() {
        val r = CalculatorEngine.evaluate(listOf(op(CalculatorEngine.OpKind.SQRT), num("-4")))
        assertThat(r.error).isNotNull()
    }

    @Test
    fun `format strips trailing zeros`() {
        assertThat(CalculatorEngine.format(BigDecimal("2.500"))).isEqualTo("2.5")
        assertThat(CalculatorEngine.format(BigDecimal("5"))).isEqualTo("5")
    }

    @Test
    fun `format handles zero`() {
        assertThat(CalculatorEngine.format(BigDecimal("0.000"))).isEqualTo("0")
    }

    private fun op(kind: CalculatorEngine.OpKind) = CalculatorEngine.Token.Op(kind)
}
