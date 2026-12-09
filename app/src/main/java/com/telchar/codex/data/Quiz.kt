package com.telchar.codex.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

/** One multiple-choice question, with the technique or age it teaches so the answer can link back. */
data class Question(val prompt: String, val context: String, val options: List<String>, val answer: Int, val techniqueId: String? = null, val eraId: String? = null)

/**
 * Practice questions written from the Codex itself: the bench figures in each technique, which
 * technique a description belongs to, and which age a hallmark comes from. Wrong answers are drawn
 * from the same kind of figure (temperatures against temperatures) and never from the same technique,
 * and never a number too close to the right one, so there is exactly one defensible answer.
 */
object Quiz {
    private val NUM = Regex("\\d+(?:[.,]\\d+)?")

    /** What sort of figure a value is, so distractors are like for like. */
    fun kind(v: String): String = when {
        "°C" in v -> "temp"
        Regex("\\bmm\\b").containsMatchIn(v) -> "mm"
        "%" in v -> "pct"
        "‰" in v -> "fine"
        Regex("\\bmin\\b|\\bsec|\\bhours?\\b|\\bh\\b").containsMatchIn(v) -> "time"
        Regex("\\bg\\b|\\bml\\b").containsMatchIn(v) -> "mass"
        else -> "text"
    }

    private fun firstNumber(v: String) = NUM.find(v)?.value?.replace(',', '.')?.toDoubleOrNull()

    private fun tooClose(a: String, b: String): Boolean {
        if (a.trim().equals(b.trim(), ignoreCase = true)) return true
        val x = firstNumber(a) ?: return false; val y = firstNumber(b) ?: return false
        return abs(x - y) / max(1e-9, max(abs(x), abs(y))) < 0.12
    }

    private fun specQuestion(t: Technique, all: List<Technique>, r: Random): Question? {
        val s = t.specs.filter { it.value.length in 2..48 }.shuffled(r).firstOrNull { kind(it.value) != "text" } ?: return null
        val k = kind(s.value)
        val pool = all.filter { it.id != t.id }.flatMap { o -> o.specs.map { it.value } }.filter { kind(it) == k && it.length <= 48 }.distinct().shuffled(r)
        val wrong = mutableListOf<String>()
        for (v in pool) { if (wrong.size == 3) break; if (!tooClose(v, s.value) && wrong.none { tooClose(it, v) }) wrong += v }
        if (wrong.size < 3) return null
        val opts = (wrong + s.value).shuffled(r)
        return Question(s.key, t.title, opts, opts.indexOf(s.value), techniqueId = t.id)
    }

    /** Hides the technique's own name in its summary so the question isn't given away. */
    fun mask(summary: String, title: String): String {
        var out = summary
        title.split(Regex("[^\\p{L}]+")).filter { it.length > 3 }.forEach { w ->
            out = out.replace(Regex("\\b${Regex.escape(w.take(maxOf(5, (w.length * 0.6).toInt())))}\\p{L}*", RegexOption.IGNORE_CASE), "▢▢▢")
        }
        return out
    }

    private fun whichTechnique(t: Technique, all: List<Technique>, r: Random): Question? {
        if (t.summary.length < 40) return null
        val others = all.filter { it.id != t.id }.shuffled(r).take(3).map { it.title }
        if (others.size < 3) return null
        val opts = (others + t.title).shuffled(r)
        return Question("Which technique is this?", mask(t.summary, t.title), opts, opts.indexOf(t.title), techniqueId = t.id)
    }

    private fun whichAge(e: Era, eras: List<Era>, r: Random): Question? {
        val h = e.hallmarks.shuffled(r).firstOrNull() ?: return null
        val others = eras.filter { it.id != e.id && h !in it.hallmarks }.shuffled(r).take(3).map { it.name }
        if (others.size < 3) return null
        val opts = (others + e.name).shuffled(r)
        return Question("Which age is this a hallmark of?", h, opts, opts.indexOf(e.name), eraId = e.id)
    }

    /** A round of up to [n] questions, mostly bench figures, from the given techniques (and all ages). */
    fun round(techniques: List<Technique>, all: List<Technique>, eras: List<Era>, n: Int = 10, seed: Long = System.nanoTime(), withAges: Boolean = true): List<Question> {
        val r = Random(seed)
        val out = mutableListOf<Question>()
        val ts = techniques.shuffled(r); if (ts.isEmpty()) return emptyList()
        var i = 0
        while (out.size < n && i < ts.size * 3) {
            val t = ts[i % ts.size]
            val q = when {
                withAges && eras.size >= 4 && i % 5 == 4 -> whichAge(eras.random(r), eras, r)
                i % 3 == 2 -> whichTechnique(t, all, r)
                else -> specQuestion(t, all, r)
            }
            if (q != null && out.none { it.prompt == q.prompt && it.context == q.context }) out += q
            i++
        }
        return out
    }
}
