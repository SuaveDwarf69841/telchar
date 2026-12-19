package com.telchar.codex.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Loads every JSON file in assets/codex and merges them into one [Codex].
 * Each file may contain any of the top-level arrays:
 * "disciplines", "techniques", "eras", "tables".
 * The same files feed the web preview, so content lives in one place.
 */
object CodexRepository {
    @Volatile
    private var cached: Codex? = null

    fun load(context: Context): Codex {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val assets = context.assets
            val files = assets.list("codex").orEmpty().filter { it.endsWith(".json") }.sorted()
            return parse(files.map { f -> assets.open("codex/$f").bufferedReader().use { it.readText() } }).also { cached = it }
        }
    }

    /** Merges the content files, in order, into one Codex. Kept free of Android so tests can read the real content. */
    fun parse(texts: List<String>): Codex {
        val disciplines = mutableListOf<Discipline>()
        val paths = mutableListOf<LearningPath>()
        val techniques = mutableListOf<Technique>()
        val eras = mutableListOf<Era>()
        val tables = mutableListOf<RefTable>()
        val glossary = mutableListOf<Term>()
        val troubles = mutableListOf<Trouble>()
        val styles = mutableListOf<Style>()
        var tree: SkillTree? = null
        val fixes = mutableListOf<Fix>()
        // photos kept in their own file, keyed by technique id, so pictures never have to touch the guide files
        val photosFor = mutableMapOf<String, MutableList<Photo>>()
        for (text in texts) {
            val root = JSONObject(text)
            root.optJSONArray("disciplines")?.forEachObject { disciplines += it.toDiscipline() }
            root.optJSONArray("paths")?.forEachObject {
                paths += LearningPath(
                    it.getString("id"), it.getString("name"), it.optString("glyph", "I"),
                    java.lang.Long.parseLong(it.optString("accent", "5FE3D6").removePrefix("#"), 16) or 0xFF000000,
                    it.optString("blurb"), it.optJSONArray("steps").strings(),
                )
            }
            root.optJSONArray("techniques")?.forEachObject { techniques += it.toTechnique() }
            root.optJSONArray("eras")?.forEachObject { eras += it.toEra() }
            root.optJSONArray("tables")?.forEachObject { tables += it.toTable() }
            root.optJSONObject("tree")?.let { tree = it.toTree() }
            root.optJSONArray("fixes")?.forEachObject { fixes += Fix(it.getString("group"), it.getString("sym"), it.getString("why"), it.getString("fix"), it.optJSONArray("ids").strings()) }
            root.optJSONArray("styles")?.forEachObject {
                styles += Style(
                    it.getString("id"), it.getString("name"), it.optString("period"), it.optString("era"), it.optString("region"),
                    it.optString("look"), it.optJSONArray("recognise").strings(), it.optJSONArray("techniques").strings(), it.optString("note"),
                )
            }
            root.optJSONArray("troubles")?.forEachObject { o ->
                val causes = mutableListOf<Trouble.Cause>()
                o.optJSONArray("causes")?.forEachObject { causes += Trouble.Cause(it.getString("c"), it.getString("fix")) }
                troubles += Trouble(o.getString("id"), o.getString("area"), o.getString("symptom"), o.optString("sign"), causes, o.optJSONArray("prevent").strings(), o.optJSONArray("see").strings())
            }
            root.optJSONArray("glossary")?.forEachObject { glossary += Term(it.getString("term"), it.getString("def"), it.optJSONArray("see").strings()) }
            root.optJSONObject("photos")?.let { map ->
                map.keys().forEach { id -> photosFor.getOrPut(id) { mutableListOf() } += parsePhotos(map.optJSONArray(id)) }
            }
        }
        if (photosFor.isNotEmpty()) {
            for (i in techniques.indices) {
                val extra = photosFor[techniques[i].id] ?: continue
                techniques[i] = techniques[i].copy(photos = (techniques[i].photos + extra).distinctBy { it.src })
            }
        }
        return Codex(disciplines = disciplines, paths = paths, techniques = techniques, eras = eras.sortedBy { it.startYear }, tables = tables, glossary = glossary.sortedBy { it.term.lowercase() }, tree = tree, troubles = troubles, styles = styles, fixes = fixes)
    }

    private inline fun JSONArray.forEachObject(block: (JSONObject) -> Unit) {
        for (i in 0 until length()) block(getJSONObject(i))
    }

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else List(length()) { getString(it) }

    private fun JSONObject.toTree(): SkillTree {
        val ranks = mutableListOf<Rank>()
        optJSONArray("ranks")?.forEachObject { ranks += Rank(it.getString("name"), it.getString("rule"), it.optString("blurb"), it.optString("letter")) }
        val modules = mutableListOf<TreeModule>()
        optJSONArray("modules")?.forEachObject { modules += TreeModule(it.getString("discipline"), it.getDouble("x").toFloat(), it.getDouble("y").toFloat(), it.optDouble("a0", 0.0).toFloat(), it.optDouble("span", 0.0).toFloat(), it.optDouble("reach", 0.0).toFloat()) }
        val nodes = mutableListOf<TreeNode>()
        optJSONArray("nodes")?.forEachObject {
            nodes += TreeNode(it.getString("id"), it.getInt("q"), it.getInt("r"), it.optJSONArray("req").strings(), it.optString("up").ifEmpty { null })
        }
        val projects = mutableListOf<Project>()
        optJSONArray("projects")?.forEachObject { projects += Project(it.getString("name"), it.optJSONArray("goal").strings()) }
        return SkillTree(optJSONArray("core").strings(), optJSONArray("capstones").strings(), ranks, modules, nodes, projects)
    }

    private fun JSONObject.toDiscipline() = Discipline(
        id = getString("id"),
        name = getString("name"),
        glyph = optString("glyph", "◆"),
        tagline = optString("tagline"),
        blurb = optString("blurb"),
        accent = java.lang.Long.parseLong(optString("accent", "5FE3D6").removePrefix("#"), 16) or 0xFF000000,
    )

    private fun JSONObject.toTechnique(): Technique {
        val steps = mutableListOf<Step>()
        optJSONArray("steps")?.forEachObject { steps += Step(it.getString("t"), it.getString("d"), it.optInt("f", -1)) }
        val specs = mutableListOf<Spec>()
        optJSONArray("specs")?.let { arr ->
            for (i in 0 until arr.length()) {
                val pair = arr.getJSONArray(i)
                specs += Spec(pair.getString(0), pair.getString(1))
            }
        }
        return Technique(
            id = getString("id"),
            discipline = getString("discipline"),
            title = getString("title"),
            level = optInt("level", 1),
            time = optString("time"),
            summary = optString("summary"),
            tools = optJSONArray("tools").strings(),
            materials = optJSONArray("materials").strings(),
            steps = steps,
            specs = specs,
            pitfalls = optJSONArray("pitfalls").strings(),
            tips = optJSONArray("tips").strings(),
            safety = optJSONArray("safety").strings(),
            eras = optJSONArray("eras").strings(),
            related = optJSONArray("related").strings(),
            figures = parseFigures(optJSONArray("figs")),
            videos = optJSONArray("videos")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { v -> Video(v.getString("title"), v.getString("url"), v.optString("by")) } } } ?: emptyList(),
            videoQuery = optString("vq"),
            heat = parseHeat(optJSONArray("heat")),
            prereqs = optJSONArray("prereqs").strings(),
            practice = optJSONArray("practice").strings(),
            checks = optJSONArray("checks").strings(),
            why = optString("why"),
            variations = optJSONArray("variations").strings(),
            pitfallFigures = optJSONArray("pf")?.let { a -> List(a.length()) { a.getInt(it) } } ?: emptyList(),
            photos = parsePhotos(optJSONArray("photos")),
        )
    }

    private fun parsePhotos(arr: JSONArray?): List<Photo> {
        if (arr == null) return emptyList()
        val out = mutableListOf<Photo>()
        arr.forEachObject { out += Photo(it.getString("src"), it.optString("cap"), it.optString("credit"), it.optString("lic"), it.optString("url")) }
        return out
    }

    private fun parseHeat(arr: JSONArray?): List<HeatMark> {
        if (arr == null) return emptyList()
        return List(arr.length()) {
            val h = arr.getJSONArray(it)
            HeatMark(h.getString(0), h.getInt(1), h.optString(2, "ember"))
        }
    }

    private fun parseFigures(arr: JSONArray?): List<Figure> {
        if (arr == null) return emptyList()
        val out = mutableListOf<Figure>()
        arr.forEachObject { f ->
            val items = mutableListOf<FigItem>()
            f.optJSONArray("items")?.forEachObject { o -> figItem(o)?.let { items += it } }
            out += Figure(f.optString("cap"), f.optDouble("w", 320.0).toFloat(), f.optDouble("h", 180.0).toFloat(), items)
        }
        return out
    }

    /** Circles, rects and lines are turned into SVG path strings so the renderer only handles paths and text. */
    private fun figItem(o: JSONObject): FigItem? {
        if (o.has("t")) {
            return FigText(
                o.getString("t"), o.optDouble("x").toFloat(), o.optDouble("y").toFloat(),
                o.optString("c", "ink"), o.optString("a", "s"), o.optDouble("z", 11.0).toFloat(),
            )
        }
        val d = when {
            o.has("p") -> o.getString("p")
            o.has("c") -> o.getJSONArray("c").let { a ->
                val cx = a.getDouble(0); val cy = a.getDouble(1); val r = a.getDouble(2)
                "M${cx - r},$cy a$r,$r 0 1,0 ${2 * r},0 a$r,$r 0 1,0 ${-2 * r},0 Z"
            }
            o.has("r") -> o.getJSONArray("r").let { a ->
                val x = a.getDouble(0); val y = a.getDouble(1); val w = a.getDouble(2); val h = a.getDouble(3)
                "M$x,$y h$w v$h h${-w} Z"
            }
            o.has("l") -> o.getJSONArray("l").let { a -> "M${a.getDouble(0)},${a.getDouble(1)} L${a.getDouble(2)},${a.getDouble(3)}" }
            else -> return null
        }
        val fill = if (o.has("f")) o.getString("f") else null
        val stroke = if (o.has("s")) o.getString("s") else if (fill == null) "ink" else null
        return FigPath(d, stroke, fill, o.optDouble("w", 1.5).toFloat(), o.optBoolean("d", false), o.optDouble("o", 1.0).toFloat())
    }

    private fun JSONObject.toEra() = Era(
        id = getString("id"),
        name = getString("name"),
        period = optString("period"),
        startYear = optInt("start", 0),
        region = optString("region"),
        summary = optString("summary"),
        hallmarks = optJSONArray("hallmarks").strings(),
        materials = optJSONArray("materials").strings(),
        techniques = optJSONArray("techniques").strings(),
        iconic = optJSONArray("iconic").strings(),
        figure = optJSONObject("fig")?.let { f -> parseFigures(JSONArray().put(f)).firstOrNull() },
    )

    private fun JSONObject.toTable(): RefTable {
        val rows = mutableListOf<List<String>>()
        optJSONArray("rows")?.let { arr ->
            for (i in 0 until arr.length()) rows += arr.getJSONArray(i).strings()
        }
        return RefTable(
            id = getString("id"),
            title = getString("title"),
            group = optString("group", "Reference"),
            note = optString("note"),
            columns = optJSONArray("columns").strings(),
            rows = rows,
        )
    }
}
