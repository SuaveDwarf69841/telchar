package com.telchar.codex.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Game rules on top of progress: EXP, daily quests, streaks and achievements. Keep in step with web/app.js. */
object Forge {
    data class Quest(val text: String, val progress: Int, val need: Int, val technique: String? = null, val discipline: String? = null) {
        val done get() = progress >= need
    }
    data class Achievement(val name: String, val description: String, val glyph: String, val test: (Stats) -> Boolean)
    data class Stats(val steps: Int, val mastered: Int, val core: Boolean, val caps: Int, val allDisciplines: Boolean, val daily: Int, val streak: Int, val night: Boolean, val early: Boolean, val quests: Int, val sessions: Int = 0, val benchDays: Int = 0)

    fun exp(steps: Int, mastered: Int, daily: Int, sessionMinutes: Int = 0) = steps * 10 + mastered * 100 + daily * 50 + sessionMinutes

    private fun seedPick(size: Int, seed: String): Int {
        var h = 7L
        for (c in seed) h = (h * 31 + c.code) and 0xFFFFFFFFL
        return if (size == 0) 0 else (h % size).toInt()
    }

    /** Days in a row with work, where a single missed day doesn't break the run: the forge stays warm for 48 hours. */
    fun streak(log: Map<String, DayLog>): Int {
        val active = log.filterValues { it.active }.keys
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        var n = 0; var miss = 0
        for (i in 0 until 400) {
            if (fmt.format(cal.time) in active) { n++; miss = 0 } else if (i != 0 && ++miss > 1) break
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return n
    }

    /** Every day with any work. It only ever goes up: no streak to break, nothing to lose. Keep in step with benchDays() in web/app.js. */
    fun benchDays(log: Map<String, DayLog>): Int = log.count { it.value.active }

    /** This week, Monday to Sunday: (letter, worked, isToday, isLater). Nothing is ever marked as missed. */
    data class WeekDay(val letter: Char, val worked: Boolean, val today: Boolean, val later: Boolean)
    fun week(log: Map<String, DayLog>): List<WeekDay> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        val todayKey = fmt.format(cal.time)
        val back = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7      // days since Monday
        cal.add(Calendar.DAY_OF_YEAR, -back)
        return "MTWTFSS".mapIndexed { i, l ->
            val k = fmt.format(cal.time); cal.add(Calendar.DAY_OF_YEAR, 1)
            WeekDay(l, log[k]?.active == true, k == todayKey, i > back)
        }
    }

    /** Today's three quests. The skill quest is chosen once a day from skills that are ready to learn. */
    fun dailyQuests(codex: Codex, tree: SkillTree, log: Map<String, DayLog>, mastered: Set<String>, chooseSkill: (String) -> Unit): List<Quest> {
        val day = today()
        val e = log[day] ?: DayLog()
        val disc = codex.disciplines[seedPick(codex.disciplines.size, day + "disc")]
        val back = if (daysAway(log) >= 3) lastStepped(log)?.takeIf { codex.technique(it) != null } else null
        val skill = back ?: e.quest?.takeIf { codex.technique(it) != null } ?: run {
            val ready = tree.nodes.map { it.id }.filter { tree.state(it, mastered) == SkillTree.State.Ready }.ifEmpty { tree.core }
            ready[seedPick(ready.size, day + "skill")].also { if (log[day] != null) chooseSkill(it) }
        }
        return listOf(
            Quest("Check off 5 steps in any guide", minOf(e.steps, 5), 5),
            Quest("Open a ${disc.name} guide", if (disc.id in e.opened) 1 else 0, 1, discipline = disc.id),
            Quest(if (back != null) "Welcome back! Pick up ${codex.technique(skill)?.title} where you left off" else "Practise ${codex.technique(skill)?.title}: check one of its steps", if (skill in e.stepped) 1 else 0, 1, technique = skill),
        )
    }

    val achievements = listOf(
        Achievement("First spark", "Check off your first step", "✦") { it.steps >= 1 },
        Achievement("Hammer rhythm", "Check off 50 steps", "⚒") { it.steps >= 50 },
        Achievement("A thousand blows", "Check off 500 steps", "⚒") { it.steps >= 500 },
        Achievement("Tempered", "Master your first skill", "◆") { it.mastered >= 1 },
        Achievement("Foundation stone", "Master every core skill", "⬢") { it.core },
        Achievement("Ten in the fire", "Master 10 skills", "◆") { it.mastered >= 10 },
        Achievement("Fifty forged", "Master 50 skills", "◆") { it.mastered >= 50 },
        Achievement("All-rounder", "Master a skill in every discipline", "✺") { it.allDisciplines },
        Achievement("Masterwork", "Master a masterwork skill", "★") { it.caps >= 1 },
        Achievement("Daily clear", "Clear all three daily quests", "☀") { it.daily >= 1 },
        Achievement("Seven fires", "Clear the daily quests on 7 days", "☀") { it.daily >= 7 },
        Achievement("Keeping it warm", "Work at the bench on 3 different days", "🔥") { it.benchDays >= 3 },
        Achievement("Eternal flame", "Work at the bench on 14 different days", "🔥") { it.benchDays >= 14 },
        Achievement("Night smith", "Work after 10 PM", "☾") { it.night },
        Achievement("Dawn hammer", "Work before 7 AM", "☼") { it.early },
        Achievement("Quest complete", "Finish a quest route", "⚑") { it.quests >= 1 },
        Achievement("Stoked", "Finish a forge timer session", "⏱") { it.sessions >= 1 },
        Achievement("Deep work", "Finish 10 forge timer sessions", "⏱") { it.sessions >= 10 },
    )

    fun stats(codex: Codex, tree: SkillTree, steps: Int, mastered: Set<String>, daily: Int, log: Map<String, DayLog>, quests: Int, sessions: Int = 0) = Stats(
        steps = steps, mastered = mastered.size, core = tree.core.all { it in mastered }, caps = tree.capstones.count { it in mastered },
        allDisciplines = codex.disciplines.all { d -> mastered.any { codex.technique(it)?.discipline == d.id } }, daily = daily,
        streak = streak(log), night = log.values.any { it.night }, early = log.values.any { it.early }, quests = quests, sessions = sessions, benchDays = benchDays(log),
    )

    val titles = listOf(
        "Spark-touched", "Ember Novice", "Flamebearer", "Wire-whisperer", "Saw-singer", "Solder Seer", "Keeper of the Pickle", "Anvil-born",
        "Gem-warden", "Hammer of Dawn", "Bezel Knight", "Filigree Weaver", "Enamel Alchemist", "Grain-caller", "Lord of the Crucible", "Burnisher of Stars",
        "Mithril Hand", "Forge-sworn", "The Unquenched", "Master of the Hidden Seat",
    )

    /** A title dropped by mastering this skill, if any: always for a masterwork, otherwise about one skill in four. */
    fun rollLoot(id: String, capstone: Boolean, owned: List<String>): String? {
        var h = 11L
        for (c in id) h = (h * 33 + c.code) and 0xFFFFFFFFL
        if (!capstone && h % 4 != 0L) return null
        val left = titles.filter { it !in owned }
        return if (left.isEmpty()) null else left[(h % left.size).toInt()]
    }

    /** One tiny action that gets you to the bench, built from the guide's own tool and material lists. */
    fun firstStep(t: Technique): String {
        val parts = listOfNotNull(t.tools.firstOrNull(), t.materials.firstOrNull()).map { it.replaceFirstChar { c -> c.lowercase() } }
        return if (parts.isEmpty()) "Read step 1. That's all." else "Put ${parts.joinToString(" and ")} on the bench, then read step 1. That's all."
    }

    fun daysAway(log: Map<String, DayLog>): Int {
        val last = log.filter { it.value.active && it.key != today() }.keys.maxOrNull() ?: return 0
        val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(last) ?: return 0
        return ((System.currentTimeMillis() - d.time) / 86_400_000L).toInt()
    }

    fun lastStepped(log: Map<String, DayLog>): String? =
        log.filter { it.value.stepped.isNotEmpty() && it.key != today() }.maxByOrNull { it.key }?.value?.stepped?.lastOrNull()
}
