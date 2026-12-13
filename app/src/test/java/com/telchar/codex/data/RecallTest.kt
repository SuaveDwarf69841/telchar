package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks that every recall card is answerable and that the schedule spaces cards out. */
class RecallTest {
    private val codex: Codex by lazy {
        val dir = listOf("src/main/assets/codex", "app/src/main/assets/codex").map(::File).first { it.isDirectory }
        CodexRepository.parse(dir.listFiles()!!.filter { it.name.endsWith(".json") }.sortedBy { it.name }.map { it.readText() })
    }

    @Test fun everyCardHasFourDistinctChoicesIncludingTheAnswer() {
        val cards = codex.techniques.flatMap { Recall.cardsFor(it, codex) } + codex.styles.flatMap { Recall.cardsFor(it, codex) }
        assertTrue("the codex yields hundreds of cards (got ${cards.size})", cards.size >= 500)
        assertEquals("card ids are unique", cards.size, cards.map { it.id }.toSet().size)
        cards.forEach { c ->
            assertEquals("${c.id} has four choices", 4, c.options.size)
            assertEquals("${c.id} choices are distinct", 4, c.options.toSet().size)
            assertEquals("${c.id} has its answer once", 1, c.options.count { it == c.answer })
        }
    }

    @Test fun cardsAreStable() {
        val t = codex.techniques.first { it.specs.size >= 2 }
        assertEquals(Recall.cardsFor(t, codex), Recall.cardsFor(t, codex))
    }

    @Test fun everyKindOfCardAppears() {
        val kinds = (codex.techniques.flatMap { Recall.cardsFor(it, codex) } + codex.styles.flatMap { Recall.cardsFor(it, codex) } +
            codex.glossary.mapNotNull { Recall.cardFor(it, codex) } + codex.troubles.mapNotNull { Recall.cardFor(it, codex) }).map { it.kind }.toSet()
        assertEquals(RecallCard.Kind.values().toSet(), kinds)
    }

    @Test fun leitnerScheduleSpacesOutAndResets() {
        var e: Recall.Entry? = null
        val gaps = mutableListOf<Long>()
        repeat(8) { e = Recall.next(e, true, 100).also { gaps += it.due - 100 } }
        assertEquals(listOf(1L, 3, 7, 14, 30, 60, 60, 60), gaps)
        val missed = Recall.next(e, false, 100)
        assertEquals(1, missed.box); assertEquals(101L, missed.due)
    }

    @Test fun sessionPutsDueCardsFirstAndAddsNewOnes() {
        val t = codex.techniques.first { Recall.cardsFor(it, codex).size >= 3 }
        val first = Recall.cardsFor(t, codex).first()
        val entries = mapOf(first.id to Recall.Entry(2, 50))
        val s = Recall.session(codex, listOf(t.id), entries, today = 60)
        assertEquals(first.id, s.first().id)
        assertTrue(s.drop(1).none { it.id == first.id })
        assertTrue(s.size > 1)
        assertTrue("nothing due and nothing studied gives an empty session", Recall.session(codex, emptyList(), emptyMap(), 60).isEmpty())
    }

    @Test fun styleCardsAreFoundByIdAndDrilled() {
        val st = codex.styles.first()
        val cards = Recall.cardsFor(st, codex)
        assertEquals(st.recognise.size, cards.size)
        cards.forEach { assertEquals(it, Recall.cardById(it.id, codex)); assertEquals(st.name, it.answer); assertEquals(st.id, it.styleId) }
        val t = codex.techniques.first { Recall.cardsFor(it, codex).isNotEmpty() }
        Recall.cardsFor(t, codex).forEach { assertEquals(it, Recall.cardById(it.id, codex)) }
        val drill = Recall.styleDrill(codex, mapOf(cards.first().id to Recall.Entry(1, 5)), today = 10)
        assertEquals(cards.first().id, drill.first().id)
        assertTrue(drill.size in 2..12)
        assertTrue(drill.all { it.kind == RecallCard.Kind.Style })
    }

    @Test fun wordAndTroubleCardsAreValidAndFoundById() {
        val words = codex.glossary.mapNotNull { Recall.cardFor(it, codex) }
        val troubles = codex.troubles.mapNotNull { Recall.cardFor(it, codex) }
        assertTrue("most words make a card (${words.size})", words.size >= codex.glossary.size * 0.7)
        assertEquals(codex.troubles.size, troubles.size)
        (words + troubles).forEach { c ->
            assertEquals(4, c.options.toSet().size)
            assertTrue(c.answer in c.options)
            assertTrue("${c.id} has no store separators", c.id.none { it in ";=," })
            assertEquals(c, Recall.cardById(c.id, codex))
        }
        words.forEach { assertTrue("${it.id} doesn't give the word away", Glossary.fold(it.answer) !in Glossary.fold(it.prompt)) }
    }

    @Test fun studiedGuidesBringTheirWordsAndTroubles() {
        val extras = Recall.extrasFor(setOf("silver-soldering"), codex)
        assertTrue(extras.any { it.kind == RecallCard.Kind.Word })
        assertTrue(extras.any { it.kind == RecallCard.Kind.Trouble })
        val s = Recall.session(codex, listOf("silver-soldering"), emptyMap(), 10, newCards = 200, limit = 200)
        assertTrue(s.any { it.kind == RecallCard.Kind.Word } && s.any { it.kind == RecallCard.Kind.Trouble })
    }

    @Test fun storeFormatRoundTrips() {
        val m = mapOf("annealing:s:0" to Recall.Entry(3, 20500), "bezel-setting:h:1" to Recall.Entry(0, 20480))
        assertEquals(m, RecallStore.read(RecallStore.write(m)))
        assertTrue(RecallStore.read("").isEmpty())
        assertTrue(RecallStore.read("garbage;x=1").isEmpty())
    }
}
