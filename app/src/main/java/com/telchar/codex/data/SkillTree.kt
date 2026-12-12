package com.telchar.codex.data

import kotlin.math.min
import kotlin.math.sqrt

/** One skill on the hexagon grid, at axial coordinates (q, r). */
data class TreeNode(val id: String, val q: Int, val r: Int, val req: List<String>, val up: String?) {
    /** Centre of the hexagon, in units of the hexagon's radius (pointy-top layout). */
    val x: Float get() = (sqrt(3.0) * (q + r / 2.0)).toFloat()
    val y: Float get() = (1.5 * r).toFloat()
}

data class Rank(val name: String, val rule: String, val blurb: String, val letter: String = "")
/** A ready-made goal: something to make and the skills it needs. */
data class Project(val name: String, val goal: List<String>)

data class TreeModule(val discipline: String, val x: Float, val y: Float, val a0: Float = 0f, val span: Float = 0f, val reach: Float = 0f)

/** The skill tree: core skills at the centre, each discipline's wedge around them, masterworks at the edge. */
data class SkillTree(
    val core: List<String>,
    val capstones: List<String>,
    val ranks: List<Rank>,
    val modules: List<TreeModule>,
    val nodes: List<TreeNode>,
    val projects: List<Project> = emptyList(),
) {
    private val byId = nodes.associateBy { it.id }
    fun node(id: String) = byId[id]

    /** Every skill the goal builds on, prerequisites first, ending with the goal skills themselves. */
    fun route(goal: List<String>): List<String> {
        val out = mutableListOf<String>(); val seen = mutableSetOf<String>()
        fun visit(id: String) {
            if (!seen.add(id)) return
            node(id)?.req?.forEach(::visit)
            out += id
        }
        goal.filter { node(it) != null }.forEach(::visit)
        return out
    }

    enum class State { Mastered, Ready, Locked }

    fun state(id: String, mastered: Set<String>): State = when {
        id in mastered -> State.Mastered
        (node(id)?.req ?: emptyList()).all { it in mastered } -> State.Ready
        else -> State.Locked
    }

    data class Standing(val rank: Rank, val index: Int, val next: Rank?, val nextProgress: Float, val mastered: Int, val total: Int)

    /** Works out the smith's rank. Each rule is a list of parts joined by '+', and all parts must be met. */
    fun standing(mastered: Set<String>, disciplineOf: (String) -> String?, disciplines: List<String>): Standing {
        val got = nodes.count { it.id in mastered }
        val coreGot = core.count { it in mastered }
        val perDisc = disciplines.map { d -> nodes.count { it.id !in core && disciplineOf(it.id) == d && it.id in mastered } }
        val caps = capstones.count { it in mastered }
        fun part(p: String): Float {
            val k = p.substringBefore(':')
            val v = p.substringAfter(':', "0").toFloatOrNull() ?: 0f
            return when (k) {
                "start" -> 1f
                "core" -> if (core.isEmpty()) 1f else coreGot.toFloat() / core.size
                "each" -> if (perDisc.isEmpty()) 1f else perDisc.sumOf { min(it, v.toInt()) }.toFloat() / (v * perDisc.size)
                "share" -> min(1f, got / kotlin.math.ceil(nodes.size * v))
                "capstones" -> if (capstones.isEmpty()) 1f else caps.toFloat() / capstones.size
                else -> 0f
            }
        }
        fun progress(rule: String) = rule.split('+').minOf { part(it) }
        var i = 0
        while (i + 1 < ranks.size && progress(ranks[i + 1].rule) >= 1f) i++
        val next = ranks.getOrNull(i + 1)
        return Standing(ranks[i], i, next, next?.let { progress(it.rule) } ?: 1f, got, nodes.size)
    }
}
