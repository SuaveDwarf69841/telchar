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
        if (id !in _mastered.value) logEvent('m', id)
        _mastered.value = _mastered.value.toggle(id)
        prefs.edit().putStringSet("mastered", _mastered.value).apply()
    }

    fun toggleMarked(id: String) {
        _marked.value = _marked.value.toggle(id)
        prefs.edit().putStringSet("marked", _marked.value).apply()
    }

    fun toggleStep(techniqueId: String, index: Int) {
        if ("$techniqueId#$index" !in _stepChecks.value) logEvent('s', techniqueId)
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

    // ---- The forge: a daily activity log for daily quests, streaks and achievements ----

    private val _log = mutableStateOf(readLog())
    /** Per day ("yyyy-MM-dd"): what the smith did. */
    val log: State<Map<String, DayLog>> = _log
    private val _daily = mutableStateOf(prefs.getStringSet("daily", emptySet())!!.toSet())
    /** Days on which all three daily quests were cleared. */
    val daily: State<Set<String>> = _daily
    private val _achievements = mutableStateOf(prefs.getStringSet("ach", emptySet())!!.toSet())
    val achievements: State<Set<String>> = _achievements
    private val _questsDone = mutableStateOf(prefs.getInt("questsDone", 0))
    val questsDone: State<Int> = _questsDone

    private val _loot = mutableStateOf(prefs.getString("loot", "")!!.split('|').filter { it.isNotBlank() })
    /** Titles won, in the order they dropped. */
    val loot: State<List<String>> = _loot
    private val _title = mutableStateOf(prefs.getString("title", null))
    val title: State<String?> = _title
    fun addLoot(name: String) { _loot.value = _loot.value + name; _title.value = name; prefs.edit().putString("loot", _loot.value.joinToString("|")).putString("title", name).apply() }
    fun equip(name: String) { _title.value = name; prefs.edit().putString("title", name).apply() }

    private val _sessions = mutableStateOf(prefs.getString("sessions", "")!!.split(',').mapNotNull { it.toIntOrNull() })
    /** Finished forge-timer sessions, in minutes. */
    val sessions: State<List<Int>> = _sessions
    fun sessionDone(minutes: Int) { _sessions.value = _sessions.value + minutes; prefs.edit().putString("sessions", _sessions.value.joinToString(",")).apply(); logEvent('t', "") }

    data class Challenge(val id: String, val text: String, val until: Long)
    private val _challenge = mutableStateOf(prefs.getString("challenge", null)?.split('|')?.takeIf { it.size == 3 }?.let { Challenge(it[0], it[1], it[2].toLong()) })
    /** A 20-minute challenge from "Roll the forge". */
    val challenge: State<Challenge?> = _challenge
    fun setChallenge(c: Challenge) { _challenge.value = c; prefs.edit().putString("challenge", "${c.id}|${c.text.replace('|', '/')}|${c.until}").apply() }

    /** Records that a guide in this discipline was opened today. */
    fun opened(discipline: String) = logEvent('o', discipline)

    fun setTodaySkillQuest(id: String) = update { it.copy(quest = id) }
    fun claimDaily(day: String) { _daily.value = _daily.value + day; prefs.edit().putStringSet("daily", _daily.value).apply() }
    fun unlock(name: String) { _achievements.value = _achievements.value + name; prefs.edit().putStringSet("ach", _achievements.value).apply() }
    private val _weekly = mutableStateOf(prefs.getStringSet("weekly", emptySet())!!.toSet())
    /** Weeks (their Monday, "yyyy-MM-dd") whose weekly quests were all cleared. */
    val weekly: State<Set<String>> = _weekly
    fun claimWeekly(week: String) { _weekly.value = _weekly.value + week; prefs.edit().putStringSet("weekly", _weekly.value).apply() }

    private val _bosses = mutableStateOf(prefs.getStringSet("bosses", emptySet())!!.toSet())
    /** Masterwork skills defeated as bosses, so each pays its bounty once. */
    val bosses: State<Set<String>> = _bosses
    fun bossDefeated(id: String) { _bosses.value = _bosses.value + id; prefs.edit().putStringSet("bosses", _bosses.value).apply() }

    private val _bonus = mutableStateOf(prefs.getInt("bonusExp", 0))
    /** EXP from one-off rewards such as sudden quests. */
    val bonus: State<Int> = _bonus
    fun addBonus(exp: Int) { _bonus.value += exp; prefs.edit().putInt("bonusExp", _bonus.value).apply() }

    fun questFinished() { _questsDone.value += 1; prefs.edit().putInt("questsDone", _questsDone.value).apply() }

    private fun logEvent(kind: Char, id: String) {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        update { e ->
            var n = when (kind) {
                's' -> e.copy(steps = e.steps + 1, stepped = e.stepped + id)
                'm' -> e.copy(mastered = e.mastered + 1)
                't' -> e.copy(timers = e.timers + 1)
                else -> e.copy(opened = e.opened + id)
            }
            if (kind != 'o') {
                if (hour >= 22 || hour < 4) n = n.copy(night = true)
                if (hour in 4..6) n = n.copy(early = true)
            }
            n
        }
    }

    private fun update(change: (DayLog) -> DayLog) {
        val key = today()
        _log.value = _log.value + (key to change(_log.value[key] ?: DayLog()))
        val json = org.json.JSONObject()
        _log.value.forEach { (k, e) ->
            json.put(k, org.json.JSONObject().put("s", e.steps).put("m", e.mastered).put("d", org.json.JSONArray(e.opened.toList()))
                .put("ids", org.json.JSONArray(e.stepped.toList())).put("q", e.quest ?: "").put("night", e.night).put("early", e.early).put("t", e.timers))
        }
        prefs.edit().putString("log", json.toString()).apply()
    }

    private fun readLog(): Map<String, DayLog> = runCatching {
        val json = org.json.JSONObject(prefs.getString("log", "{}")!!)
        json.keys().asSequence().associateWith { k ->
            val o = json.getJSONObject(k)
            fun set(name: String) = o.optJSONArray(name)?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }.orEmpty()
            DayLog(o.optInt("s"), o.optInt("m"), set("d"), set("ids"), o.optString("q").ifBlank { null }, o.optBoolean("night"), o.optBoolean("early"), o.optInt("t"))
        }
    }.getOrDefault(emptyMap())

    private fun Set<String>.toggle(id: String) = if (id in this) this - id else this + id
}

/** One day of work at the bench. */
data class DayLog(
    val steps: Int = 0,
    val mastered: Int = 0,
    val opened: Set<String> = emptySet(),
    val stepped: Set<String> = emptySet(),
    val quest: String? = null,
    val night: Boolean = false,
    val early: Boolean = false,
    val timers: Int = 0,
) {
    val active get() = steps > 0 || mastered > 0 || timers > 0
}

fun today(): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
