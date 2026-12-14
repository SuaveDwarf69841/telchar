package com.telchar.codex.data

import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject

/**
 * One go at the bench: which exercise you did, which of the guide's self-checks your piece passed,
 * how long it took and what you noticed.
 */
data class Attempt(
    val id: Long,
    val techniqueId: String,
    /** Index into the technique's practice exercises, or -1 for free practice. */
    val exercise: Int,
    /** Indexes of the self-checks the piece passed. */
    val passed: Set<Int>,
    val minutes: Int,
    val note: String,
)

/** Grading and storage format for the practice log, kept free of Android so it can be tested. */
object Practice {
    /** Share of the guide's self-checks this attempt passed, 0 to 1. With no checks, logging it counts as a pass. */
    fun grade(a: Attempt, t: Technique): Float =
        if (t.checks.isEmpty()) 1f else a.passed.count { it in t.checks.indices } / t.checks.size.toFloat()

    /** Proven at the bench: at least one attempt passed every self-check. */
    fun proven(attempts: List<Attempt>, t: Technique) = attempts.any { it.techniqueId == t.id && grade(it, t) >= 1f }

    /** Words for a grade, as a teacher would put it. */
    fun verdict(g: Float) = when {
        g >= 1f -> "Bench-proven"
        g >= 0.75f -> "Nearly there"
        g >= 0.5f -> "Getting it"
        else -> "Keep at it"
    }

    fun write(list: List<Attempt>): String = JSONArray().apply {
        list.forEach { a ->
            put(
                JSONObject().put("id", a.id).put("t", a.techniqueId).put("x", a.exercise)
                    .put("p", JSONArray(a.passed.sorted())).put("m", a.minutes).put("n", a.note),
            )
        }
    }.toString()

    fun read(s: String): List<Attempt> = runCatching {
        val arr = JSONArray(s)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val p = o.optJSONArray("p")
            Attempt(
                o.getLong("id"), o.getString("t"), o.optInt("x", -1),
                (0 until (p?.length() ?: 0)).map { p!!.getInt(it) }.toSet(),
                o.optInt("m"), o.optString("n"),
            )
        }
    }.getOrDefault(emptyList())
}

/** Every logged attempt, newest first, kept across launches. */
class PracticeStore(context: Context) {
    private val prefs = context.getSharedPreferences("telchar_practice", Context.MODE_PRIVATE)

    private val _attempts = mutableStateOf(Practice.read(prefs.getString("attempts", "[]")!!).sortedByDescending { it.id })
    val attempts: State<List<Attempt>> = _attempts

    fun log(a: Attempt) = save(listOf(a) + _attempts.value)
    fun delete(id: Long) = save(_attempts.value.filter { it.id != id })
    fun forTechnique(id: String) = _attempts.value.filter { it.techniqueId == id }

    private fun save(list: List<Attempt>) {
        _attempts.value = list
        prefs.edit().putString("attempts", Practice.write(list)).apply()
    }
}
