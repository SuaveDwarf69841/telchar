package com.telchar.codex.data

import java.time.LocalDate

/** Streak counting, kept apart so it can be tested without a phone. */
object Streaks {
    fun count(days: Set<String>, today: LocalDate): Int {
        var d = if (today.toString() in days) today else today.minusDays(1)
        var n = 0
        while (d.toString() in days) { n++; d = d.minusDays(1) }
        return n
    }
}
