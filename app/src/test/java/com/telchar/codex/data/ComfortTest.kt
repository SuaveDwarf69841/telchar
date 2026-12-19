package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ComfortTest {
    @Test fun readTimeIsAtLeastAMinuteAndRoundsUp() {
        assertEquals(1, Comfort.readMinutes(0))
        assertEquals(1, Comfort.readMinutes(180))
        assertEquals(2, Comfort.readMinutes(181))
        assertEquals(5, Comfort.readMinutes(900))
    }

    @Test fun wordsAreCountedAcrossBlocks() {
        assertEquals(7, Comfort.wordCount(listOf("Anneal the  wire", "until it glows dull\n")))
        assertEquals(0, Comfort.wordCount(listOf("", "   ")))
    }
}
