package io.github.makiiii_git.tsunaguruma

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeUseTest {
    @Test
    fun fiveConnectionsAreFree() {
        for (used in 0..4) assertTrue("used=$used", FreeUse.canAutoRun(used, purchased = false))
    }

    @Test
    fun sixthConnectionNeedsPurchase() {
        assertFalse(FreeUse.canAutoRun(5, purchased = false))
        assertTrue(FreeUse.canAutoRun(5, purchased = true))
        assertTrue(FreeUse.canAutoRun(100, purchased = true))
    }

    @Test
    fun remainingNeverGoesBelowZero() {
        assertEquals(5, FreeUse.remaining(0))
        assertEquals(1, FreeUse.remaining(4))
        assertEquals(0, FreeUse.remaining(5))
        assertEquals(0, FreeUse.remaining(9))
    }
}
