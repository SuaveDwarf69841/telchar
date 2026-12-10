package com.telchar.codex.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Loads the real Codex content and checks every technique is complete and every link lands. */
class CodexTest {
    private val codex: Codex by lazy {
        val dir = listOf("src/main/assets/codex", "app/src/main/assets/codex").map(::File).first { it.isDirectory }
        CodexRepository.parse(dir.listFiles()!!.filter { it.name.endsWith(".json") }.sortedBy { it.name }.map { it.readText() })
    }

    @Test fun contentLoads() {
        assertTrue(codex.techniques.size >= 50)
        assertTrue(codex.eras.size >= 10)
    }

    @Test fun everyTechniqueIsComplete() = codex.techniques.forEach { t ->
        assertTrue("${t.id} has steps", t.steps.size >= 3)
        assertTrue("${t.id} has tools", t.tools.isNotEmpty())
        assertTrue("${t.id} has a discipline", codex.disciplines.any { it.id == t.discipline })
    }

    @Test fun relatedLinksResolve() = codex.techniques.forEach { t ->
        t.related.forEach { assertTrue("${t.id} links to $it", codex.technique(it) != null) }
    }

    @Test fun prereqsResolve() = codex.techniques.forEach { t ->
        t.prereqs.forEach { assertTrue("${t.id} needs $it", codex.technique(it) != null && it != t.id) }
    }

    @Test fun pathsResolve() = codex.paths.forEach { p ->
        p.steps.forEach { assertTrue("${p.id} has $it", codex.technique(it) != null) }
    }
}
