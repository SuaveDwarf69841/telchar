package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** Plays quizzes written from the real Codex content and checks every question is fair. */
class QuizTest {
    private val codex: Codex by lazy {
        val dir = listOf("src/main/assets/codex", "app/src/main/assets/codex").map(::File).first { it.isDirectory }
        CodexRepository.parse(dir.listFiles()!!.filter { it.name.endsWith(".json") }.sortedBy { it.name }.map { it.readText() })
    }

    @Test fun contentLoads() {
        assertTrue(codex.techniques.size >= 30)
        assertTrue(codex.eras.size >= 10)
    }

    @Test fun glossaryLoadsAndLinksResolve() {
        assertTrue(codex.glossary.size >= 80)
        codex.glossary.forEach { g -> g.see.forEach { assertTrue("${g.term} links to $it", codex.technique(it) != null) } }
    }

    @Test fun everyRoundIsFullAndFair() {
        repeat(40) { seed ->
            val qs = Quiz.round(codex.techniques, codex.techniques, codex.eras, 10, seed.toLong())
            assertEquals(10, qs.size)
            qs.forEach { q ->
                assertEquals("four options for ${q.prompt}", 4, q.options.size)
                assertEquals("options repeat in ${q.prompt}: ${q.options}", 4, q.options.distinct().size)
                assertTrue(q.answer in 0..3)
            }
        }
    }

    @Test fun figureQuestionsUseLikeForLikeAnswers() {
        repeat(30) { seed ->
            Quiz.round(codex.techniques, codex.techniques, codex.eras, 10, seed.toLong(), withAges = false)
                .filter { it.prompt != "Which technique is this?" }
                .forEach { q -> val k = Quiz.kind(q.options[q.answer]); q.options.forEach { assertEquals("${q.prompt}: ${q.options}", k, Quiz.kind(it)) } }
        }
    }

    @Test fun aSingleDisciplineStillMakesARound() {
        val one = codex.techniquesFor(codex.disciplines.first().id)
        assertTrue(Quiz.round(one, codex.techniques, codex.eras, 10, 3).size >= 8)
    }

    @Test fun maskHidesTheTitle() {
        val m = Quiz.mask("Granulation fuses tiny granules to a surface without solder.", "Granulation")
        assertTrue(m, "ranul" !in m)
    }

    @Test fun streakCountsBackFromTodayOrYesterday() {
        val t = LocalDate.of(2026, 12, 10)
        assertEquals(3, Streaks.count(setOf("2026-12-10", "2026-12-09", "2026-12-08", "2026-12-05"), t))
        assertEquals(2, Streaks.count(setOf("2026-12-09", "2026-12-08"), t))
        assertEquals(0, Streaks.count(setOf("2026-12-07"), t))
    }
}
