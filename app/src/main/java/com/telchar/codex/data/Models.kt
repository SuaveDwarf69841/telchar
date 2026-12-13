package com.telchar.codex.data

data class Discipline(
    val id: String,
    val name: String,
    val glyph: String,
    val tagline: String,
    val blurb: String,
    val accent: Long,
)

data class Step(val title: String, val detail: String, val figure: Int = -1)

data class Spec(val key: String, val value: String)

/** A vector diagram defined in content JSON, drawn on a w × h canvas. */
data class Figure(val caption: String, val w: Float, val h: Float, val items: List<FigItem>)

sealed interface FigItem
data class FigPath(
    val d: String,
    val stroke: String?,
    val fill: String?,
    val width: Float,
    val dashed: Boolean,
    val opacity: Float,
) : FigItem
data class FigText(val text: String, val x: Float, val y: Float, val color: String, val anchor: String, val size: Float) : FigItem

/** A point on the heat scale for a technique, e.g. "Hard solder flows" at 760 °C. */
data class HeatMark(val label: String, val tempC: Int, val color: String)

data class Technique(
    val id: String,
    val discipline: String,
    val title: String,
    val level: Int,
    val time: String,
    val summary: String,
    val tools: List<String>,
    val materials: List<String>,
    val steps: List<Step>,
    val specs: List<Spec>,
    val pitfalls: List<String>,
    val tips: List<String>,
    val safety: List<String>,
    val eras: List<String>,
    val related: List<String>,
    val figures: List<Figure> = emptyList(),
    val heat: List<HeatMark> = emptyList(),
    /** Hand-picked videos, and the words to search for more. */
    val videos: List<Video> = emptyList(),
    val videoQuery: String = "",
    /** Techniques to learn before this one. */
    val prereqs: List<String> = emptyList(),
    /** Graded practice exercises, as a teacher would set them. */
    val practice: List<String> = emptyList(),
    /** How to judge your own work without a teacher. */
    val checks: List<String> = emptyList(),
    /** Why the method works: the metal or stone behaviour behind the steps. */
    val why: String = "",
    /** Other ways to reach the same result. */
    val variations: List<String> = emptyList(),
    /** Right-and-wrong figures (indexes into figures) shown with the common failures. */
    val pitfallFigures: List<Int> = emptyList(),
)

data class Era(
    val id: String,
    val name: String,
    val period: String,
    val startYear: Int,
    val region: String,
    val summary: String,
    val hallmarks: List<String>,
    val materials: List<String>,
    val techniques: List<String>,
    val iconic: List<String>,
    val figure: Figure? = null,
)

data class RefTable(
    val id: String,
    val title: String,
    val group: String,
    val note: String,
    val columns: List<String>,
    val rows: List<List<String>>,
)

data class LearningPath(
    val id: String,
    val name: String,
    val glyph: String,
    val accent: Long,
    val blurb: String,
    val steps: List<String>,
)

/** A word from the bench, with the techniques that explain it. */
data class Term(val term: String, val definition: String, val see: List<String>)

data class Codex(
    val disciplines: List<Discipline>,
    val paths: List<LearningPath>,
    val techniques: List<Technique>,
    val eras: List<Era>,
    val tables: List<RefTable>,
    val glossary: List<Term> = emptyList(),
    val tree: SkillTree? = null,
    val fixes: List<Fix> = emptyList(),
) {
    private val techById = techniques.associateBy { it.id }
    private val eraById = eras.associateBy { it.id }
    private val discById = disciplines.associateBy { it.id }

    fun technique(id: String) = techById[id]
    fun era(id: String) = eraById[id]
    fun discipline(id: String) = discById[id]
    fun table(id: String) = tables.firstOrNull { it.id == id }
    fun path(id: String) = paths.firstOrNull { it.id == id }
    fun techniquesFor(disciplineId: String) =
        techniques.filter { it.discipline == disciplineId }.sortedBy { it.level }
}

/** A video worth watching for a guide. */
data class Video(val title: String, val url: String, val by: String = "")

/** A common bench problem: what you see, why it happens, how to fix it, and the guides that teach the fix. */
data class Fix(val group: String, val symptom: String, val why: String, val fix: String, val ids: List<String>)
