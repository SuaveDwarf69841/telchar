package com.telchar.codex.data

import java.text.Normalizer

/** Finds the glossary's bench words in a guide's text. */
object Glossary {
    /** Lower case with accents removed, so "champleve" finds "Champlevé". */
    fun fold(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

    private val patterns = HashMap<String, Regex>()
    private fun pattern(term: String) = patterns.getOrPut(term) {
        // whole words only, allowing a plural: "burs", "flasks", "patinas"
        Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(fold(term)) + "(?:s|es)?(?![\\p{L}\\p{N}])")
    }

    /** The terms that appear in [texts], in the order they first appear. */
    fun termsIn(texts: List<String>, glossary: List<Term>): List<Term> {
        val hay = fold(texts.joinToString("\n"))
        return glossary.mapNotNull { t -> pattern(t.term).find(hay)?.let { it.range.first to t } }.sortedBy { it.first }.map { it.second }
    }

    /** Every piece of text a technique shows. */
    fun textOf(t: Technique): List<String> =
        listOf(t.summary) + t.steps.flatMap { listOf(it.title, it.detail) } + t.specs.flatMap { listOf(it.key, it.value) } +
            t.tools + t.materials + t.pitfalls + t.tips + t.safety + t.practice + t.checks

    /** Terms whose text matches every word of [query]. */
    fun search(query: String, glossary: List<Term>): List<Term> {
        val words = fold(query).split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return glossary
        return glossary.filter { t -> val hay = fold(t.term + " " + t.definition); words.all { it in hay } }
            .sortedByDescending { fold(it.term).startsWith(words.first()) }
    }
}
