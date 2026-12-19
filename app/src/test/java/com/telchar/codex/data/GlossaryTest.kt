package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The glossary is complete and finds its words in the guides. */
class GlossaryTest {
    private val codex: Codex by lazy {
        val dir = listOf("src/main/assets/codex", "app/src/main/assets/codex").map(::File).first { it.isDirectory }
        CodexRepository.parse(dir.listFiles()!!.filter { it.name.endsWith(".json") }.sortedBy { it.name }.map { it.readText() })
    }
    private fun t(term: String) = Term(term, "def", emptyList())

    @Test fun glossaryIsCompleteAndLinked() {
        assertTrue(codex.glossary.size >= 100)
        assertEquals(codex.glossary.size, codex.glossary.map { it.term.lowercase() }.toSet().size)
        codex.glossary.forEach { g ->
            assertTrue("${g.term} has a definition", g.definition.length > 10)
            g.see.forEach { assertTrue("${g.term} links $it", codex.technique(it) != null) }
        }
        assertEquals("sorted A to Z", codex.glossary.map { it.term.lowercase() }.sorted(), codex.glossary.map { it.term.lowercase() })
    }

    @Test fun findsWholeWordsPluralsAndAccents() {
        val g = listOf(t("Girdle"), t("Bur"), t("Table"), t("Champlevé"), t("Hard solder"))
        val found = Glossary.termsIn(listOf("Cut the seat with burs so the GIRDLE sits level. Use a timetable. Champleve and hard solder."), g).map { it.term }
        assertEquals(listOf("Bur", "Girdle", "Champlevé", "Hard solder"), found)
        assertTrue(Glossary.termsIn(listOf("burnish the tablet"), g).isEmpty())
    }

    @Test fun mostGuidesHaveWordsToDefine() {
        val counts = codex.techniques.map { Glossary.termsIn(Glossary.textOf(it), codex.glossary).size }
        assertTrue("guides with glossary words: ${counts.count { it > 0 }} of ${counts.size}", counts.count { it > 0 } >= codex.techniques.size * 0.9)
    }

    @Test fun searchFindsTermsAndDefinitions() {
        assertEquals("Sprue", Glossary.search("sprue", codex.glossary).first().term)
        assertTrue(Glossary.search("blue-black", codex.glossary).any { it.term == "Shakudo" })
        assertEquals(codex.glossary.size, Glossary.search("", codex.glossary).size)
    }
}
