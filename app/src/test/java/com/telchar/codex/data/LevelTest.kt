package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
