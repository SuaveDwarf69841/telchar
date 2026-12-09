package com.telchar.codex.ui.forge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot

/** Checks the Studio's solid modelling against figures a bench jeweller can verify by hand. */
class StudioGeometryTest {
    private fun vol(o: SObj) = Geo3D.volume(Studio.world(o))

    private fun openEdges(t: DoubleArray): Int {
        val ix = Indexed.of(t); val e = HashMap<Long, Int>()
        for (i in ix.f.indices step 3) for (k in 0 until 3) {
            val a = ix.f[i + k]; val b = ix.f[i + (k + 1) % 3]; if (a == b) continue
            val key = if (a < b) (a.toLong() shl 32) or b.toLong() else (b.toLong() shl 32) or a.toLong()
            e[key] = (e[key] ?: 0) + 1
        }
        return e.values.count { it % 2 != 0 }
    }

    @Test fun everyPartIsAClosedOutwardSolid() {
        for ((k, _) in Studio.PRIMITIVES + Studio.PARTS) {
            val s = when (k) { "plate" -> "oval"; "shank" -> "comfort"; "gem", "bezel", "gallery", "cutter" -> "round"; "text" -> "LOVE"; else -> "" }
            val t = Studio.world(SObj(1, k, k, Studio.defaults(k), s = s))
            assertTrue("$k has volume", Geo3D.volume(t) > 0.1)
            openEdges(t).let { assertTrue("$k has $it open edges", it == 0) }
            assertTrue("$k has an inside-out shell", Csg.shells(t).none { Geo3D.volume(it) < 0 })
        }
    }

    @Test fun boxVolumeIsExact() {
        assertEquals(1000.0, vol(SObj(1, "b", "box", mapOf("w" to 10.0, "h" to 10.0, "d" to 10.0))), 1.0)
    }

    @Test fun ringSizeSevenHasTheTradeInsideDiameter() {
        assertEquals(17.32, Geo3D.ringId(7.0), 0.05)
    }

    @Test fun oneCaratRoundIsAboutSixAndAHalfMillimetres() {
        assertEquals(1.0, Studio.carats("round", 6.5, 0), 0.08)
    }

    @Test fun subtractRemovesTheOverlap() {
        val a = Studio.world(SObj(1, "a", "box", mapOf("w" to 10.0, "h" to 10.0, "d" to 10.0)))
        val b = Studio.world(SObj(2, "b", "box", mapOf("w" to 10.0, "h" to 10.0, "d" to 10.0), x = 5.0))
        assertEquals(500.0, Geo3D.volume(Csg.subtract(a, b)), 2.0)
        assertEquals(1500.0, Geo3D.volume(Csg.union(a, b)), 2.0)
        assertEquals(500.0, Geo3D.volume(Csg.intersect(a, b)), 2.0)
    }

    @Test fun arrayedCuttersCutEverySeat() {
        // 26 overlapping cutters in one object used to corrupt the result
        var s = Scene(); StudioLessons.ALL.first { it.title.startsWith("Full eternity") }.steps.forEach { st -> st.act?.let { s = it(s) } }
        val band = s.objs.first { it.mat == "metal" && !it.hidden }
        val v = vol(band)
        assertTrue("band lost metal to its seats: $v", v in 120.0..340.0)
        assertEquals(26, Studio.schedule(s).sumOf { it.count })
        assertTrue(Studio.stoneClashes(s).isEmpty())
    }

    @Test fun everyLessonRunsAndLeavesMetal() {
        StudioLessons.ALL.forEach { l ->
            var s = Scene(); l.steps.forEach { st -> st.act?.let { s = it(s) } }
            val metal = s.objs.filter { it.mat == "metal" && !it.hidden }.sumOf { vol(it) }
            assertTrue("${l.title} has $metal mm3 of metal", metal > 50)
        }
    }

    @Test fun templatesHaveNoStoneClashesOrFingerProblems() {
        Studio.TEMPLATES.forEach { (k, _) ->
            val s = Studio.template(k)
            assertTrue("$k clashes", Studio.stoneClashes(s).isEmpty())
            Studio.fingerClearance(s).forEach { (g, d) -> assertTrue("$k ${g.name} $d mm from the finger", d >= 0.5) }
        }
    }

    @Test fun bentStripClosesOnSize() {
        val s = Studio.template("band"); val o = s.objs.first()
        assertEquals(7.0, Studio.ringUs(o)!!, 0.1)
        val blank = (Geo3D.ringId(7.0) + 1.7) * PI
        assertTrue(abs(blank - o.n("w")) < 0.5)
    }

    @Test fun flowAndArrayOnCurveFollowThePath() {
        val path = listOf(-10.0 to 0.0, -5.0 to 4.0, 0.0 to 0.0, 5.0 to -4.0, 10.0 to 0.0)
        val strip = SObj(1, "s", "strip", mapOf("w" to 20.0, "h" to 1.0, "d" to 3.0, "res" to 0.5), mods = listOf(Mod("flow", 1.0, 0.0)), path = path)
        val bb = Studio.boundsOf(Studio.world(strip))
        assertTrue("flowed strip should swing sideways", bb[5] - bb[2] > 6)
        assertEquals(60.0, vol(strip), 4.0)
        val beads = SObj(2, "b", "bead", mods = listOf(Mod("alongpath", 12.0, 0.0)), path = path)
        assertEquals(12 * vol(SObj(3, "b", "bead")), vol(beads), 0.5)
    }

    @Test fun ringSizeSurvivesBaking() {
        var s = Scene(); StudioLessons.ALL[0].steps.forEach { st -> st.act?.let { s = it(s) } }
        val c = Studio.fingerClearance(s)
        assertTrue(c.isNotEmpty()); assertTrue(c.all { it.second > 0.5 })
    }

    @Test fun objRoundTripKeepsTheSolid() {
        val s = Studio.template("solitaire")
        val w = s.objs.associate { it.id to Studio.world(it) }
        val back = Studio.parseObj(Studio.toObj(s, w))
        assertEquals(w.values.sumOf { Geo3D.volume(it) }, Geo3D.volume(back), 0.5)
    }

    @Test fun cutListGivesBenchLengths() {
        val s = Scene().add(SObj(0, "Ring", "jumpring", mapOf("id" to 4.0, "wire" to 0.8))).add(SObj(0, "Strip", "strip", mapOf("w" to 59.7, "h" to 1.7, "d" to 4.0, "res" to 0.4)))
        val c = Studio.cutList(s)
        assertEquals(4.8 * PI, c.first { it.part == "Ring" }.length, 0.01)
        assertEquals(59.7, c.first { it.part == "Strip" }.length, 0.01)
        val halo = Studio.cutList(Studio.template("filigree"))
        assertTrue(halo.any { it.part == "Scrolls" && it.qty == 6 })
    }

    @Test fun graduatedRowShrinksTowardTheEnds() {
        val rail = listOf(-15.0 to 0.0, 0.0 to 6.0, 15.0 to 0.0)
        val g = Studio.gemsAlongRail(rail, "round", 4.0, 0.2, 0, endSize = 2.0)
        assertTrue(g.size >= 7)
        val sizes = g.map { it.n("size") }; val mid = sizes.indexOf(sizes.max())
        assertEquals(4.0, sizes[mid], 0.01)
        assertTrue(sizes.first() < 3.0 && sizes.last() < 3.0)
        assertTrue(Studio.stoneClashes(g.fold(Scene()) { s, o -> s.add(o) }, 0.15).isEmpty())
    }

    @Test fun beadsSitBetweenNeighbouringStones() {
        val row = Studio.gemsAlongRail(listOf(-6.0 to 0.0, 6.0 to 0.0), "round", 1.5, 0.15, 0)
        val beads = Studio.paveBeads(row)
        assertEquals(row.size - 1, beads.size)
        beads.forEach { b -> assertTrue(row.any { abs(it.x - b.x) < 1.0 }) }
    }

    @Test fun shankFitsATargetWeight() {
        val s = Studio.template("solitaire"); val shank = s.objs.first { it.kind == "shank" }
        val now = Studio.metalGrams(s)
        val fit = Studio.fitShankToWeight(s, shank, now + 1.0)!!
        assertEquals(now + 1.0, Studio.metalGrams(s.replace(fit)), 0.05)
        assertTrue(fit.n("tTop") > shank.n("tTop"))
    }

    @Test fun specSheetListsMetalStonesAndSize() {
        val t = Studio.specSheet(Studio.template("trilogy"))
        assertTrue(t, t.contains("METAL") && t.contains("STONES") && t.contains("Ring size: US 7.00") && t.contains("3 stones"))
    }

    @Test fun inscriptionCutsIntoTheInsideOfTheBand() {
        for (profile in listOf("flat", "comfort")) {
            val band = SObj(1, "b", "shank", mapOf("us" to 7.0, "wTop" to 3.0, "wBot" to 2.5, "tTop" to 1.8, "tBot" to 1.5), s = profile)
            val bw = Studio.world(band); val iw = Studio.world(Studio.inscription(band, "Forever yours")!!)
            val removed = Geo3D.volume(bw) - Geo3D.volume(Csg.subtract(bw, iw))
            assertTrue("$profile removed $removed", removed in 3.0..5.5)
        }
    }

    @Test fun clawsReachDownIntoTheShank() {
        for (k in listOf("solitaire", "halo", "trilogy")) {
            val s = Studio.template(k); val shank = Studio.world(s.objs.first { it.kind == "shank" })
            s.objs.filter { it.kind == "prong" }.forEach { p ->
                assertTrue("$k ${p.name} doesn't touch the shank", Geo3D.volume(Csg.intersect(Studio.world(p), shank)) > 0.05)
            }
        }
    }

    @Test fun eternityStonesFaceOutward() {
        val s = Studio.template("eternity"); val g = s.objs.first { it.kind == "gem" }
        // a lone stone at the top of the array, table up: its copy sits at the top centre of the ring
        val one = Studio.world(g.copy(mods = listOf(g.mods[0].copy(a = 1.0))))
        val b = Studio.boundsOf(one)
        assertTrue("stone should sit square on top", abs((b[0] + b[3]) / 2) < 0.05 && b[4] - b[1] < b[3] - b[0])
    }

    @Test fun everyConfiguratorStyleBuildsCleanly() {
        for ((style, _) in Configurator.STYLES) {
            val s = Configurator.build(Config(style = style))
            assertTrue("$style has no metal", s.objs.any { it.mat == "metal" })
            assertTrue("$style stones clash", Studio.stoneClashes(s).isEmpty())
            assertTrue("$style culets too near the finger", Studio.fingerClearance(s).none { it.second < 0.5 })
        }
    }

    @Test fun configuratorClawsTouchTheirShank() {
        for (style in listOf("solitaire", "trilogy")) for (setting in listOf("claws", "basket")) {
            val s = Configurator.build(Config(style = style, setting = setting, claws = 4))
            val shank = Studio.world(s.objs.first { it.kind == "shank" })
            s.objs.filter { it.kind == "prong" }.forEach { p ->
                assertTrue("$style/$setting ${p.name} floats", Geo3D.volume(Csg.intersect(Studio.world(p), shank)) > 0.05)
            }
        }
    }

    @Test fun clawTipsStopJustOverTheCrown() {
        val s = Studio.template("solitaire"); val g = s.objs.first { it.kind == "gem" }
        val table = Studio.boundsOf(Studio.world(g))[4]
        val d = Geo3D.gemDims(g.s.ifEmpty { "round" }, g.n("size"))
        s.objs.filter { it.kind == "prong" }.forEach { p ->
            val top = Studio.boundsOf(Studio.world(p))[4]
            assertTrue("${p.name} tip $top should clear the girdle", top > g.y + d.girdle + 0.2)
            assertTrue("${p.name} tip $top should sit below the table $table", top < table - 0.3)
        }
    }

    @Test fun clawsAreMirroredOnEveryCut() {
        val twoWay = setOf("round", "oval", "cabochon", "princess", "cushion", "emerald", "asscher", "radiant", "baguette", "marquise")
        for (cut in Studio.CUTS) for (k in listOf(3, 4, 5, 6, 8)) for (size in listOf(4.0, 8.0)) {
            val g = SObj(1, "g", "gem", mapOf("size" to size), s = cut, mat = "gem", y = 5.0)
            val ps = Studio.gemKit(g, "prongs", k).map { doubleArrayOf(it.x, it.z) }
            fun err(mx: Double, mz: Double) = ps.maxOf { p -> ps.minOf { q -> hypot(p[0] * mx - q[0], p[1] * mz - q[1]) } }
            assertTrue("$cut $k claws not mirrored side to side", err(-1.0, 1.0) < 0.01)
            if (cut in twoWay && k % 2 == 0) assertTrue("$cut $k claws not mirrored end to end", err(1.0, -1.0) < 0.01)
            val gap = ps.indices.minOf { i -> ps.indices.filter { it != i }.minOf { j -> hypot(ps[i][0] - ps[j][0], ps[i][1] - ps[j][1]) } }
            assertTrue("$cut $k claws at $size mm crowd together ($gap mm)", gap > 0.5)
        }
    }

    @Test fun extraClawLengthIsLeftOnForTrimming() {
        val base = Configurator.build(Config(style = "solitaire"))
        val long = Configurator.build(Config(style = "solitaire", clawExtra = 1.5))
        fun tip(s: Scene) = s.objs.filter { it.kind == "prong" }.maxOf { Studio.boundsOf(Studio.world(it))[4] }
        assertTrue("claws should be 1.5 mm longer", abs(tip(long) - tip(base) - 1.5) < 0.05)
    }

    @Test fun sceneSurvivesJson() {
        val s = Studio.template("trilogy")
        val r = Studio.fromJson(Studio.toJson(s))
        assertEquals(s.objs.size, r.objs.size)
        assertEquals(s.objs.sumOf { vol(it) }, r.objs.sumOf { vol(it) }, 0.01)
    }
}
