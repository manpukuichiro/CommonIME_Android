package com.manpukuichiro.commonime

import org.junit.Assert.*
import org.junit.Test

class ShiftStateTest {
    private var time = 1000L
    private val shift = ShiftState { time }
    @Test fun oneTapCapitalizesOnlyTheNextCharacter() {
        assertFalse(shift.capital)
        assertFalse(shift.consume())
        shift.tap()
        assertTrue(shift.capital)
        assertEquals("shift_on", shift.symbol)
        assertTrue(shift.consume())
        assertFalse(shift.capital)
        assertEquals("shift", shift.symbol)
        assertFalse(shift.consume())
    }
    @Test fun quickSecondTapLocksUntilTappedAgain() {
        shift.tap(); time += 300; shift.tap()
        assertEquals("shift_lock", shift.symbol)
        repeat(3) { assertFalse(shift.consume()); assertTrue(shift.capital) }
        time += 100; shift.tap()
        assertFalse(shift.capital)
    }
    @Test fun slowSecondTapTurnsOff() {
        shift.tap(); time += 301; shift.tap()
        assertFalse(shift.capital)
        time += 100; shift.tap()
        assertEquals("shift_on", shift.symbol)
    }
    @Test fun aNewTapAfterTypingDoesNotLock() {
        shift.tap(); shift.consume(); time += 100; shift.tap()
        assertEquals("shift_on", shift.symbol)
    }
    @Test fun resetClearsEveryMode() {
        shift.tap(); shift.tap(); shift.reset()
        assertFalse(shift.capital)
    }
}
