package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The troubleshooter and the styles atlas are complete, link real guides and can be searched. */
class AtlasTest {
    private val codex: Codex by lazy {
        val dir = listOf("src/main/assets/codex", "app/src/main/assets/codex").map(::File).first { it.isDirectory }
        CodexRepository.parse(dir.listFiles()!!.filter { it.name.endsWith(".json") }.sortedBy { it.name }.map { it.readText() })
    }

    @Test fun troublesAreComplete() {
        assertTrue(codex.troubles.size >= 25)
        assertEquals(codex.troubles.size, codex.troubles.map { it.id }.toSet().size)
        codex.troubles.forEach { tr ->
            assertTrue("${tr.id} has causes", tr.causes.size >= 2)
            assertTrue("${tr.id} has a sign", tr.sign.isNotBlank())
            tr.causes.forEach { assertTrue("${tr.id} cause has a fix", it.cause.isNotBlank() && it.fix.isNotBlank()) }
            assertTrue("${tr.id} links a guide", tr.see.isNotEmpty())
            tr.see.forEach { assertTrue("${tr.id} links $it", codex.technique(it) != null) }
        }
    }

    @Test fun searchFindsBySymptomWords() {
        assertTrue(codex.troubles.filter { it.matches("pits") }.any { it.id == "casting-porosity" })
        assertTrue(codex.troubles.filter { it.matches("grey polish") }.any { it.id == "firescale-shadow" })
        assertTrue(codex.troubles.all { it.matches("") })
        assertTrue(codex.troubles.none { it.matches("zzqx") })
    }

    @Test fun stylesAreCompleteAndLinked() {
        assertTrue(codex.styles.size >= 15)
        assertEquals(codex.styles.size, codex.styles.map { it.id }.toSet().size)
        codex.styles.forEach { st ->
            assertTrue("${st.id} belongs to an age", codex.era(st.era) != null)
            assertTrue("${st.id} can be recognised", st.recognise.size >= 3)
            st.techniques.forEach { assertTrue("${st.id} links $it", codex.technique(it) != null) }
        }
        assertTrue(codex.stylesOf("victorian").size >= 2)
    }

    @Test fun guidesShowTheirProblems() {
        assertTrue(codex.troublesFor("silver-soldering").size >= 3)
    }
}
