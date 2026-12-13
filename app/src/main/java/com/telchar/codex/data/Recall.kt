package com.telchar.codex.data

import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import kotlin.random.Random

/**
 * Recall: spaced-repetition drills built from the codex itself.
 *
 * Reading a guide feels like learning, but what sticks is what you pull back out of memory later.
 * Every spec, heat mark and warning in a guide becomes a four-choice card, and a Leitner schedule
 * brings each card back just as it is about to fade: tomorrow, then in 3, 7, 14, 30 and 60 days.
 */
data class RecallCard(
    val id: String,
    val techniqueId: String,
    val kind: Kind,
    val prompt: String,
    val answer: String,
    /** Four choices, the answer among them, in a fixed shuffled order. */
    val options: List<String>,
    /** For a style card, the style it describes; empty for technique cards. */
    val styleId: String = "",
) {
    enum class Kind(val label: String) { Spec("Spec"), Heat("Heat"), Pitfall("Warning"), Style("Identify the style") }
}

object Recall {
    /** Days until a card in each box is due again. Box 0 is a card that has just been missed. */
    val intervals = intArrayOf(0, 1, 3, 7, 14, 30, 60)
    val topBox get() = intervals.lastIndex
    /** A card in this box or higher is held well enough to count as learned. */
    const val LEARNED_BOX = 4

    data class Entry(val box: Int, val due: Long)

    /** Where a card goes after an answer given on [today] (days since the epoch). */
    fun next(entry: Entry?, correct: Boolean, today: Long): Entry {
        val box = if (correct) ((entry?.box ?: 0) + 1).coerceAtMost(topBox) else 1
        return Entry(box, today + intervals[box])
    }

    /** All the cards one technique can teach. */
    fun cardsFor(t: Technique, codex: Codex): List<RecallCard> {
        val out = mutableListOf<RecallCard>()
        t.specs.forEachIndexed { i, s ->
            if (s.value.isBlank() || s.value.length > 90) return@forEachIndexed
            val sameKey = codex.techniques.filter { it.id != t.id }.flatMap { o -> o.specs.filter { it.key.equals(s.key, true) }.map { it.value } }
            val sameDisc = codex.techniquesFor(t.discipline).filter { it.id != t.id }.flatMap { o -> o.specs.map { it.value } }
            val any = codex.techniques.filter { it.id != t.id }.flatMap { o -> o.specs.map { it.value } }
            card("${t.id}:s:$i", t, RecallCard.Kind.Spec, "${s.key}?", s.value, listOf(sameKey, sameDisc, any))?.let(out::add)
        }
        t.heat.forEachIndexed { i, h ->
            val answer = "${h.tempC} °C"
            val temps = codex.techniques.flatMap { o -> o.heat.map { it.tempC } }.distinct()
                .filter { kotlin.math.abs(it - h.tempC) >= 30 }
                .sortedBy { kotlin.math.abs(it - h.tempC) }.map { "$it °C" }
            val spread = listOf(h.tempC - 150, h.tempC - 80, h.tempC + 80, h.tempC + 150).filter { it > 0 }.map { "$it °C" }
            card("${t.id}:h:$i", t, RecallCard.Kind.Heat, "At what temperature: ${h.label.trimEnd('.')}?", answer, listOf(temps.take(6), spread))?.let(out::add)
        }
        t.pitfalls.forEachIndexed { i, p ->
            if (p.length > 160) return@forEachIndexed
            val elsewhere = codex.techniques.filter { it.discipline != t.discipline }.flatMap { it.pitfalls }.filter { it.length <= 160 }
            card("${t.id}:p:$i", t, RecallCard.Kind.Pitfall, "Which of these mistakes does this guide warn you about?", p, listOf(elsewhere))?.let(out::add)
        }
        return out
    }

    /** Prefix that marks a style card's id, e.g. "style.art-deco:r:0". */
    const val STYLE = "style."

    /** "Which style is this?" One card per feature, with other styles as the wrong choices. */
    fun cardsFor(st: Style, codex: Codex): List<RecallCard> {
        val unlike = codex.styles.filter { it.id != st.id && it.era != st.era && it.techniques.none { t -> t in st.techniques } }.map { it.name }
        val others = codex.styles.filter { it.id != st.id }.map { it.name }
        return st.recognise.mapIndexedNotNull { i, f ->
            val id = "$STYLE${st.id}:r:$i"
            card(id, null, RecallCard.Kind.Style, "Which style shows this? ${f.trimEnd('.')}.", st.name, listOf(unlike, others))?.copy(styleId = st.id)
        }
    }

    /** Finds a card by its id, technique or style. */
    fun cardById(id: String, codex: Codex): RecallCard? {
        val source = id.substringBefore(':')
        val cards = if (source.startsWith(STYLE)) codex.style(source.removePrefix(STYLE))?.let { cardsFor(it, codex) }
        else codex.technique(source)?.let { cardsFor(it, codex) }
        return cards?.firstOrNull { it.id == id }
    }

    /** "Identify the period": style cards that are due first, then new ones, shuffled by day. */
    fun styleDrill(codex: Codex, entries: Map<String, Entry>, today: Long, limit: Int = 12): List<RecallCard> {
        val all = codex.styles.flatMap { cardsFor(it, codex) }
        val due = all.filter { entries[it.id]?.let { e -> e.due <= today } == true }
        val fresh = all.filter { it.id !in entries }.shuffled(Random(today))
        return (due + fresh).take(limit)
    }

    /**
     * Builds a card with three wrong choices taken, in order of preference, from [pools].
     * The picks and the order depend only on the card's id, so a card looks the same each time it is shown.
     */
    private fun card(id: String, t: Technique?, kind: RecallCard.Kind, prompt: String, answer: String, pools: List<List<String>>): RecallCard? {
        val rnd = Random(id.hashCode())
        val wrong = mutableListOf<String>()
        val norm = { s: String -> s.lowercase().filter { it.isLetterOrDigit() } }
        for (pool in pools) {
            for (v in pool.distinct().shuffled(rnd)) {
                if (wrong.size == 3) break
                if (norm(v) == norm(answer) || wrong.any { norm(it) == norm(v) } || v.isBlank()) continue
                wrong += v
            }
        }
        if (wrong.size < 3) return null
        return RecallCard(id, t?.id ?: "", kind, prompt, answer, (wrong + answer).shuffled(rnd))
    }

    /**
     * Today's session: every card that is due, then up to [newCards] cards not yet seen from the
     * [studied] techniques, at most [limit] in all.
     */
    fun session(
        codex: Codex,
        studied: List<String>,
        entries: Map<String, Entry>,
        today: Long,
        newCards: Int = 8,
        limit: Int = 20,
    ): List<RecallCard> {
        val due = entries.filter { it.value.due <= today }.entries.sortedWith(compareBy({ it.value.due }, { it.value.box })).map { it.key }
        val dueCards = due.mapNotNull { cardById(it, codex) }
        val fresh = studied.distinct().mapNotNull(codex::technique).flatMap { cardsFor(it, codex) }.filter { it.id !in entries }
        // spread new cards across techniques rather than taking every card of the first one
        val spread = fresh.groupBy { it.techniqueId }.values.let { groups ->
            val out = mutableListOf<RecallCard>()
            var i = 0
            while (out.size < fresh.size) { groups.forEach { g -> g.getOrNull(i)?.let(out::add) }; i++ }
            out
        }
        return (dueCards + spread.take(newCards)).take(limit)
    }

    /** How many seen cards are due on [today]. */
    fun dueCount(entries: Map<String, Entry>, today: Long) = entries.count { it.value.due <= today }
}

/** Where every recall card sits in the schedule, kept across launches. */
class RecallStore(context: Context) {
    private val prefs = context.getSharedPreferences("telchar_recall", Context.MODE_PRIVATE)

    private val _entries = mutableStateOf(read(prefs.getString("cards", "")!!))
    val entries: State<Map<String, Recall.Entry>> = _entries

    private val _reviewed = mutableStateOf(prefs.getString("reviewed", "")!!.let { s -> s.substringBefore('=') to (s.substringAfter('=', "0").toIntOrNull() ?: 0) })
    /** Cards answered today. */
    val reviewedToday: Int get() = _reviewed.value.let { if (it.first == today()) it.second else 0 }

    fun answer(cardId: String, correct: Boolean) {
        val e = Recall.next(_entries.value[cardId], correct, epochDay())
        _entries.value = _entries.value + (cardId to e)
        _reviewed.value = today() to reviewedToday + 1
        prefs.edit().putString("cards", write(_entries.value)).putString("reviewed", "${_reviewed.value.first}=${_reviewed.value.second}").apply()
    }

    companion object {
        fun epochDay(): Long = java.time.LocalDate.now().toEpochDay()

        fun write(m: Map<String, Recall.Entry>) = m.entries.joinToString(";") { "${it.key}=${it.value.box},${it.value.due}" }

        fun read(s: String): Map<String, Recall.Entry> = s.split(';').mapNotNull { part ->
            val id = part.substringBefore('=', "").ifBlank { return@mapNotNull null }
            val (box, due) = part.substringAfter('=').split(',').let { (it.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null) to (it.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null) }
            id to Recall.Entry(box.coerceIn(0, Recall.topBox), due)
        }.toMap()
    }
}
