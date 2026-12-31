package com.manpukuichiro.commonime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CandidateStripTest {
    @Test
    fun keepsBaseSizeWhenCandidateFits() {
        assertEquals(CandidateStrip.BASE_TEXT_SP, CandidateStrip.fittedTextSp(200f, 800f), 0.001f)
        assertEquals(CandidateStrip.BASE_TEXT_SP, CandidateStrip.fittedTextSp(800f, 800f), 0.001f)
    }

    @Test
    fun shrinksProportionallyAndClampsAtMinimumSp() {
        val mid = CandidateStrip.fittedTextSp(1000f, 800f)
        assertTrue(mid < CandidateStrip.BASE_TEXT_SP && mid > CandidateStrip.MIN_TEXT_SP)
        assertEquals(12.4f, mid, 0.01f)

        // Very long candidates stop shrinking at MIN_TEXT_SP and rely on ellipsis.
        assertEquals(CandidateStrip.MIN_TEXT_SP, CandidateStrip.fittedTextSp(3000f, 800f), 0.001f)
    }
}
