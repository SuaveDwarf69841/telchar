package com.telchar.codex.data

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.State

/** Remembers which techniques the smith has mastered or marked, across launches. */
class ProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences("telchar_progress", Context.MODE_PRIVATE)

    private val _mastered = mutableStateOf(prefs.getStringSet("mastered", emptySet())!!.toSet())
    val mastered: State<Set<String>> = _mastered

    private val _marked = mutableStateOf(prefs.getStringSet("marked", emptySet())!!.toSet())
    val marked: State<Set<String>> = _marked

    private val _stepChecks = mutableStateOf(prefs.getStringSet("steps", emptySet())!!.toSet())
    val stepChecks: State<Set<String>> = _stepChecks

    private val _goal = mutableStateOf(prefs.getString("goal", null)?.split(',')?.filter { it.isNotBlank() }.orEmpty())
    /** The skills the smith is working towards; the skill tree lights up the route to them. */
    val goal: State<List<String>> = _goal
    private val _goalName = mutableStateOf(prefs.getString("goalName", null))
    /** The project the goal came from, if it was picked from the list of projects. */
    val goalName: State<String?> = _goalName

    fun setGoal(ids: List<String>, name: String? = null) {
        _goal.value = ids
        _goalName.value = if (ids.isEmpty()) null else name
        prefs.edit().putString("goal", ids.joinToString(",")).putString("goalName", _goalName.value).apply()
    }

    fun toggleMastered(id: String) {
        _mastered.value = _mastered.value.toggle(id)
        prefs.edit().putStringSet("mastered", _mastered.value).apply()
    }

    fun toggleMarked(id: String) {
        _marked.value = _marked.value.toggle(id)
        prefs.edit().putStringSet("marked", _marked.value).apply()
    }

    fun toggleStep(techniqueId: String, index: Int) {
        _stepChecks.value = _stepChecks.value.toggle("$techniqueId#$index")
        prefs.edit().putStringSet("steps", _stepChecks.value).apply()
    }

    fun resetSteps(techniqueId: String) {
        _stepChecks.value = _stepChecks.value.filterNot { it.startsWith("$techniqueId#") }.toSet()
        prefs.edit().putStringSet("steps", _stepChecks.value).apply()
    }

    /** Adds a backup's progress to what is already here. */
    fun addAll(mastered: Collection<String>, marked: Collection<String>, steps: Collection<String>) {
        _mastered.value = _mastered.value + mastered; _marked.value = _marked.value + marked; _stepChecks.value = _stepChecks.value + steps
        prefs.edit().putStringSet("mastered", _mastered.value).putStringSet("marked", _marked.value).putStringSet("steps", _stepChecks.value).apply()
    }

    private fun Set<String>.toggle(id: String) = if (id in this) this - id else this + id
}
