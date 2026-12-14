package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Diagrams draw item by item, and most strokes in the codex can be drawn on like a pen. */
class MotionTest {
    @Test fun itemsRevealInOrder() {
        assertEquals(0f, Motion.reveal(0f, 0))
        assertEquals(0.5f, Motion.reveal(2.5f, 2))
        assertEquals(1f, Motion.reveal(2.5f, 1))
        assertEquals(0f, Motion.reveal(2.5f, 3))
    }

    @Test fun contoursCountPenDowns() {
        assertEquals(1, Motion.contours("M0 0 L10 10"))
        assertEquals(2, Motion.contours("M0 0 L10 10 m5 5 l1 1"))
    }

    @Test fun durationStaysWatchable() {
        assertEquals(600, Motion.durationMs(1))
        assertEquals(10 * Motion.STEP_MS, Motion.durationMs(10))
        assertEquals(9000, Motion.durationMs(500))
    }

    @Test fun mostFiguresHaveSomethingToAnimate() {
        val dir = listOf("src/main/assets/codex", "app/src/main/assets/codex").map(::File).first { it.isDirectory }
        val codex = CodexRepository.parse(dir.listFiles()!!.filter { it.name.endsWith(".json") }.sortedBy { it.name }.map { it.readText() })
        val figs = codex.techniques.flatMap { it.figures }
        assertTrue(figs.isNotEmpty())
        assertTrue("most figures have several items", figs.count { it.items.size > 1 } >= figs.size * 0.9)
    }
}
