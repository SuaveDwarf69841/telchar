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

    @Test fun fixesResolve() {
        assertTrue(codex.fixes.size >= 20)
        assertTrue(codex.fixes.map { it.symptom }.toSet().size == codex.fixes.size)
        codex.fixes.forEach { f -> f.ids.forEach { assertTrue("${f.symptom} links to $it", codex.technique(it) != null) } }
    }

    @Test fun pathsResolve() = codex.paths.forEach { p ->
        p.steps.forEach { assertTrue("${p.id} has $it", codex.technique(it) != null) }
    }

    @Test fun skillTreeCoversEverySkill() {
        val tree = codex.tree!!
        assertTrue(tree.nodes.map { it.id }.toSet() == codex.techniques.map { it.id }.toSet())
        assertTrue(tree.nodes.map { it.q to it.r }.toSet().size == tree.nodes.size)
        tree.nodes.forEach { n -> n.req.forEach { assertTrue("${n.id} needs $it", tree.node(it) != null) } }
    }

    @Test fun ranksClimbWithMastery() {
        val tree = codex.tree!!
        val disc = { id: String -> codex.technique(id)?.discipline }
        val ids = codex.disciplines.map { it.id }
        assertTrue(tree.standing(emptySet(), disc, ids).index == 0)
        assertTrue(tree.standing(tree.core.toSet(), disc, ids).rank.name == "Apprentice")
        assertTrue(tree.standing(tree.nodes.map { it.id }.toSet(), disc, ids).index == tree.ranks.lastIndex)
        assertTrue(tree.state("workshop-safety", emptySet()) == SkillTree.State.Ready)
    }

    @Test fun goalRoutesPutPrerequisitesFirst() {
        val tree = codex.tree!!
        tree.projects.forEach { p ->
            val r = tree.route(p.goal)
            assertTrue("${p.name} ends with its goal", p.goal.all { it in r })
            r.forEachIndexed { i, id -> tree.node(id)!!.req.forEach { assertTrue("$id after $it", r.indexOf(it) in 0 until i) } }
        }
    }
}
