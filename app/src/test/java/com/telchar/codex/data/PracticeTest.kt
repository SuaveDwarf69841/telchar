package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Grading attempts against a guide's self-checks, and keeping them across launches. */
class PracticeTest {
    private fun tech(checks: Int) = Technique(
        id = "t", discipline = "silver", title = "T", level = 1, time = "", summary = "",
        tools = emptyList(), materials = emptyList(), steps = emptyList(), specs = emptyList(),
        pitfalls = emptyList(), tips = emptyList(), safety = emptyList(), eras = emptyList(), related = emptyList(),
        practice = listOf("Make a ring"), checks = (1..checks).map { "check $it" },
    )

    @Test fun gradeIsShareOfChecksPassed() {
        val t = tech(4)
        assertEquals(0f, Practice.grade(Attempt(1, "t", 0, emptySet(), 30, ""), t))
        assertEquals(0.5f, Practice.grade(Attempt(1, "t", 0, setOf(0, 2), 30, ""), t))
        assertEquals(1f, Practice.grade(Attempt(1, "t", 0, setOf(0, 1, 2, 3), 30, ""), t))
        assertEquals("out-of-range checks don't count", 0.25f, Practice.grade(Attempt(1, "t", 0, setOf(0, 9), 30, ""), t))
        assertEquals("a guide with no checks counts any logged attempt", 1f, Practice.grade(Attempt(1, "t", -1, emptySet(), 30, ""), tech(0)))
    }

    @Test fun provenNeedsOneAttemptPassingEveryCheck() {
        val t = tech(2)
        val partial = Attempt(1, "t", 0, setOf(0), 30, "")
        assertFalse(Practice.proven(listOf(partial), t))
        assertTrue(Practice.proven(listOf(partial, Attempt(2, "t", 0, setOf(0, 1), 60, "")), t))
        assertFalse("another technique's attempt doesn't count", Practice.proven(listOf(Attempt(3, "x", 0, setOf(0, 1), 60, "")), t))
    }

    @Test fun verdictsClimbWithGrade() {
        assertEquals("Keep at it", Practice.verdict(0.2f))
        assertEquals("Getting it", Practice.verdict(0.5f))
        assertEquals("Nearly there", Practice.verdict(0.8f))
        assertEquals("Bench-proven", Practice.verdict(1f))
    }

    @Test fun storeFormatRoundTrips() {
        val list = listOf(Attempt(1702000000000, "annealing", 1, setOf(0, 2), 45, "Too hot at the seam, \"quote\" and ; | chars"), Attempt(5, "bezel-setting", -1, emptySet(), 15, ""))
        assertEquals(list, Practice.read(Practice.write(list)))
        assertTrue(Practice.read("not json").isEmpty())
        assertTrue(Practice.read("[]").isEmpty())
    }
}
