package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LevelTest {
    @Test fun levelsStartFastAndStretchOut() {
        assertEquals(Forge.Level(1, 0, 100), Forge.level(0))
        assertEquals(Forge.Level(1, 99, 100), Forge.level(99))
        assertEquals(Forge.Level(2, 0, 140), Forge.level(100))
        assertEquals(Forge.Level(3, 10, 180), Forge.level(250))
        assertEquals(1, Forge.level(-5).level)
    }

    @Test fun levelNeverGoesBackAsExpGrows() {
        var last = 1
        for (exp in 0..20_000 step 37) {
            val l = Forge.level(exp)
            assertTrue(l.level >= last)
            assertTrue(l.into in 0 until l.need)
            last = l.level
        }
    }

    @Test fun everyAttributeStartsAtTen() {
        val empty = Codex(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        Forge.attributes(empty, emptySet(), emptySet()).forEach { assertEquals(10, it.value) }
    }
}

class WeeklyTest {
    @Test fun weeksStartOnMonday() {
        assertEquals("2026-12-14", Forge.weekOf("2026-12-14")) // a Monday
        assertEquals("2026-12-14", Forge.weekOf("2026-12-20")) // the Sunday after
        assertEquals("2026-12-21", Forge.weekOf("2026-12-21"))
    }

    @Test fun weeklyQuestsCountOnlyThisWeek() {
        val log = mapOf(
            "2026-12-13" to DayLog(steps = 50, mastered = 2, timers = 3), // last week's Sunday
            "2026-12-15" to DayLog(steps = 12, timers = 1),
            "2026-12-16" to DayLog(steps = 20, mastered = 1),
        )
        val q = Forge.weeklyQuests(log, "2026-12-17")
        assertEquals(listOf(2, 30, 1, 1), q.map { it.progress })
        assertEquals(listOf(false, true, true, false), q.map { it.done })
    }

    @Test fun expAddsWeeklyAndBonus() {
        assertEquals(10 + 100 + 50 + 5 + Forge.WEEKLY_EXP + 30, Forge.exp(1, 1, 1, 5, weekly = 1, bonus = 30))
    }
}

class BossTest {
    @Test fun bossHpFallsWithTickedStepsAndCountsTheSeal() {
        val dir = listOf("src/main/assets/codex", "app/src/main/assets/codex").map(::File).first { it.isDirectory }
        val codex = CodexRepository.parse(dir.listFiles()!!.filter { it.name.endsWith(".json") }.sortedBy { it.name }.map { it.readText() })
        val tree = codex.tree ?: return
        val boss = Forge.boss(tree, codex, emptySet(), emptySet())!!
        assertEquals(boss.hp, boss.left)
        assertTrue(boss.sealed >= 0)
        val hit = Forge.boss(tree, codex, emptySet(), setOf("${boss.id}#0"))!!
        assertEquals(boss.hp - 10, hit.left)
        assertEquals(null, Forge.boss(tree, codex, tree.capstones.toSet(), emptySet()))
    }
}
