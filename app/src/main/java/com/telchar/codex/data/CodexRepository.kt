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
            val disciplines = mutableListOf<Discipline>()
            val techniques = mutableListOf<Technique>()
            val eras = mutableListOf<Era>()
            val tables = mutableListOf<RefTable>()
            val assets = context.assets
            val files = assets.list("codex").orEmpty().filter { it.endsWith(".json") }.sorted()
            for (file in files) {
                val text = assets.open("codex/$file").bufferedReader().use { it.readText() }
                val root = JSONObject(text)
                root.optJSONArray("disciplines")?.forEachObject { disciplines += it.toDiscipline() }
                root.optJSONArray("techniques")?.forEachObject { techniques += it.toTechnique() }
                root.optJSONArray("eras")?.forEachObject { eras += it.toEra() }
                root.optJSONArray("tables")?.forEachObject { tables += it.toTable() }
            }
            return Codex(
                disciplines = disciplines,
                techniques = techniques,
                eras = eras.sortedBy { it.startYear },
                tables = tables,
            ).also { cached = it }
        }
    }

    private inline fun JSONArray.forEachObject(block: (JSONObject) -> Unit) {
        for (i in 0 until length()) block(getJSONObject(i))
    }

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else List(length()) { getString(it) }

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
        optJSONArray("steps")?.forEachObject { steps += Step(it.getString("t"), it.getString("d")) }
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
        )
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
