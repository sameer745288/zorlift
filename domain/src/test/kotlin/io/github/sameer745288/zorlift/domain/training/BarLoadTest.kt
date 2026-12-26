package io.github.sameer745288.zorlift.domain.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BarLoadTest {
    @Test
    fun `72_5 kg on a 20 kg bar is 25 and 1_25 on each side`() {
        assertEquals(BarLoad(listOf(25_000, 1_250), leftover = 0), loadBar(total = 72_500, bar = 20_000))
    }

    @Test
    fun `the bar alone needs no plates`() {
        assertEquals(BarLoad(emptyList(), leftover = 0), loadBar(total = 20_000, bar = 20_000))
    }

    @Test
    fun `a heavy plate can be used more than once`() {
        assertEquals(
            BarLoad(listOf(25_000, 25_000, 10_000), leftover = 0),
            loadBar(total = 140_000, bar = 20_000),
        )
    }

    @Test
    fun `weight the plates cannot make is reported for the whole bar`() {
        assertEquals(BarLoad(listOf(25_000, 1_250), leftover = 500), loadBar(total = 73_000, bar = 20_000))
    }

    @Test
    fun `an odd gram is not lost`() {
        assertEquals(BarLoad(emptyList(), leftover = 1), loadBar(total = 20_001, bar = 20_000))
    }

    @Test
    fun `less than the bar cannot be loaded`() {
        assertNull(loadBar(total = 17_500, bar = 20_000))
    }

    @Test
    fun `every 2_5 kg step up to 300 kg can be made exactly`() {
        for (total in 20_000..300_000 step 2_500) {
            val load = checkNotNull(loadBar(total, bar = 20_000))
            assertEquals("$total g", 0, load.leftover)
            assertEquals("$total g", total, 20_000 + 2 * load.platesPerSide.sum())
        }
    }
}
