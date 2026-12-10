package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LeitnerTest {
    @Test fun newCardsAreDue() = assertTrue(Leitner.due(null, 100))

    @Test fun knowingMovesUpAndWaits() {
        val c = Leitner.grade(null, true, 100)
        assertEquals(1, c.box)
        assertFalse(Leitner.due(c, 100))
        assertTrue(Leitner.due(c, 101))
        val c2 = Leitner.grade(c, true, 101)
        assertFalse(Leitner.due(c2, 103))
        assertTrue(Leitner.due(c2, 104))
    }

    @Test fun missingDropsToTheFirstBox() = assertEquals(0, Leitner.grade(Card(4, 1), false, 50).box)

    @Test fun topBoxIsCapped() = assertEquals(Leitner.TOP, Leitner.grade(Card(Leitner.TOP, 1), true, 99).box)

    @Test fun sessionPutsMissedCardsBeforeNewOnes() {
        val cards = mapOf("b" to Card(2, 0), "c" to Card(0, 9), "d" to Card(1, 10))
        assertEquals(listOf("c", "b", "a"), Leitner.session(listOf("a", "b", "c", "d"), cards, 10, 3))
    }

    @Test fun encodingRoundTrips() {
        val cards = mapOf("Bezel | strip" to Card(3, 20000), "Flux" to Card(0, 19999))
        assertEquals(cards, Leitner.decode(Leitner.encode(cards)))
    }

    @Test fun boxesCountUnseenAsNew() = assertEquals(listOf(2, 0, 1, 0, 0, 0), Leitner.boxes(listOf("a", "b", "c"), mapOf("c" to Card(2, 0))).toList())
}
