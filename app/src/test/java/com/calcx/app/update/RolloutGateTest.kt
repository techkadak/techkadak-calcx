package com.calcx.app.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RolloutGateTest {

    @Test
    fun `bucket is stable for same seed`() {
        val a = RolloutGate.bucket("com.calcx.app#12#fingerprint")
        val b = RolloutGate.bucket("com.calcx.app#12#fingerprint")
        assertThat(a).isEqualTo(b)
        assertThat(a).isIn(0..99)
    }

    @Test
    fun `bucket differs across different seeds in practice`() {
        val set = (0 until 50).map { RolloutGate.bucket("seed-$it") }.toSet()
        assertThat(set.size).isGreaterThan(10)
    }

    @Test
    fun `rollout 100 always eligible`() {
        assertThat(RolloutGate.isEligible("any", 100)).isTrue()
        assertThat(RolloutGate.isEligible("any", null)).isTrue()
    }

    @Test
    fun `rollout 0 never eligible`() {
        assertThat(RolloutGate.isEligible("any", 0)).isFalse()
    }

    @Test
    fun `rollout between 0 and 100 is deterministic and bounded`() {
        var yes = 0
        var no = 0
        repeat(1000) { i ->
            if (RolloutGate.isEligible("dev-$i", 30)) yes++ else no++
        }
        assertThat(yes + no).isEqualTo(1000)
        assertThat(yes).isGreaterThan(0)
        assertThat(no).isGreaterThan(0)
    }
}
