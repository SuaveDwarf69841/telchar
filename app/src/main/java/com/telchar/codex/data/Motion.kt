package com.telchar.codex.data

/**
 * Timing for diagrams that draw themselves: items appear one after another in the order they are
 * written in the content, which is the order an author would sketch them on paper.
 */
object Motion {
    /** Milliseconds each item takes to draw. */
    const val STEP_MS = 320

    /** How much of item [index] is drawn, 0 to 1, when the playhead is at [p] items. */
    fun reveal(p: Float, index: Int): Float = (p - index).coerceIn(0f, 1f)

    /** Number of separate pen-down strokes (move commands) in an SVG path. */
    fun contours(d: String): Int = d.count { it == 'M' || it == 'm' }

    /** Total play time for a figure with [items] items. */
    fun durationMs(items: Int): Int = (items * STEP_MS).coerceIn(600, 9000)
}
