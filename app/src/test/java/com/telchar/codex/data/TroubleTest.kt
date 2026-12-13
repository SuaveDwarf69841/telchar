package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every problem in the troubleshooter is complete, points at real guides and can be found by what you see. */
class TroubleTest {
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

    @Test fun guidesShowTheirProblems() {
        assertTrue(codex.troublesFor("silver-soldering").size >= 3)
    }
}
