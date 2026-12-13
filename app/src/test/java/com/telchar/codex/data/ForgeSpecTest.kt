package com.telchar.codex.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Starting pieces for the Blender add-on use names it knows and sensible numbers. */
class ForgeSpecTest {
    private val codex: Codex by lazy {
        val dir = listOf("src/main/assets/codex", "app/src/main/assets/codex").map(::File).first { it.isDirectory }
        CodexRepository.parse(dir.listFiles()!!.filter { it.name.endsWith(".json") }.sortedBy { it.name }.map { it.readText() })
    }

    @Test fun everyPresetIsARealGuideWithValidNames() {
        assertTrue(ForgeSpec.techniqueIds.size >= 10)
        ForgeSpec.techniqueIds.forEach { id ->
            val t = codex.technique(id)
            assertTrue("$id is a guide", t != null)
            val s = ForgeSpec.forTechnique(t!!)!!
            assertTrue("$id metal", s.metal in ForgeSpec.metals)
            assertTrue("$id profile", s.profile in ForgeSpec.profiles.map { it.first })
            s.stone?.let { st ->
                assertTrue("$id gem", st.gem in ForgeSpec.gems)
                assertTrue("$id shape", st.shape in ForgeSpec.shapes)
                assertTrue("$id head", st.head in ForgeSpec.heads.map { it.first })
            }
        }
        assertEquals(null, ForgeSpec.forTechnique(codex.technique("annealing")!!))
        assertEquals(ForgeSpec.metals.toSet(), ForgeSpec.density.keys)
    }

    @Test fun sizesAndWeightAreSensible() {
        assertEquals(17.32f, ForgeSpec.diameter(7f), 0.01f)
        val band = ForgeSpec("x", "x")
        assertTrue("a light silver band weighs a couple of grams (${band.shankGrams()})", band.shankGrams() in 1f..4f)
        assertTrue("gold weighs more than silver", band.copy(metal = "18k yellow").shankGrams() > band.shankGrams())
    }

    @Test fun fileHasTheFieldsTheAddOnReads() {
        val t = codex.technique("prong-setting")!!
        val j = JSONObject(ForgeSpec.forTechnique(t)!!.toJson())
        assertEquals(1, j.getInt("telchar_piece"))
        assertEquals("prong-setting", j.getJSONObject("from").getString("id"))
        val shank = j.getJSONObject("shank")
        listOf("us", "profile", "width_top", "width_bottom", "thick_top", "thick_bottom", "metal", "finish").forEach { assertTrue(it, shank.has(it)) }
        val stone = j.getJSONObject("stone")
        listOf("gem", "shape", "size", "ratio", "head").forEach { assertTrue(it, stone.has(it)) }
        assertTrue(JSONObject(ForgeSpec.forTechnique(codex.technique("ring-shank")!!)!!.toJson()).isNull("stone"))
    }
}
