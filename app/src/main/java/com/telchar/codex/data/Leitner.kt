package com.telchar.codex.data

/** Where one flashcard sits: its box (0 = new or missed) and the epoch day it was last seen. */
data class Card(val box: Int, val seen: Long)

/**
 * Spaced repetition in the old card-box way: a card you know moves up a box and comes back later,
 * a card you miss drops to the first box and comes back tomorrow.
 */
object Leitner {
    /** Days to wait before a card in each box is due again. */
    val GAP = intArrayOf(0, 1, 3, 7, 14, 30)
    val TOP = GAP.size - 1

    fun due(card: Card?, today: Long) = card == null || today - card.seen >= GAP[card.box.coerceIn(0, TOP)]

    fun grade(card: Card?, knew: Boolean, today: Long) =
        Card(if (knew) ((card?.box ?: 0) + 1).coerceAtMost(TOP) else 0, today)

    /** Up to [n] due cards: missed and seen cards first (lowest box first), then new ones in order. */
    fun session(keys: List<String>, cards: Map<String, Card>, today: Long, n: Int): List<String> {
        val dueSeen = keys.filter { it in cards && due(cards[it], today) }.sortedBy { cards[it]!!.box }
        val fresh = keys.filter { it !in cards }
        return (dueSeen + fresh).take(n)
    }

    /** How many cards sit in each box, with unseen cards counted in box 0. */
    fun boxes(keys: List<String>, cards: Map<String, Card>): IntArray {
        val out = IntArray(GAP.size)
        keys.forEach { out[(cards[it]?.box ?: 0).coerceIn(0, TOP)]++ }
        return out
    }

    fun encode(cards: Map<String, Card>) = cards.entries.joinToString("\n") { "${it.value.box}|${it.value.seen}|${it.key}" }

    fun decode(s: String): Map<String, Card> = s.lines().mapNotNull { line ->
        val p = line.split('|', limit = 3)
        if (p.size < 3) null else runCatching { p[2] to Card(p[0].toInt(), p[1].toLong()) }.getOrNull()
    }.toMap()
}
