package com.telchar.codex.ui.forge

/* Guided Studio lessons: each step explains the bench reasoning and can do the step for you. */

class LessonStep(val text: String, val doLabel: String? = null, val act: ((Scene) -> Scene)? = null)
class Lesson(val title: String, val codex: String, val intro: String, val steps: List<LessonStep>)

object StudioLessons {
    private fun ringTop(us: Double, t: Double) = Geo3D.ringId(us) / 2 + t

    /** Fuses every visible metal object into one solid, the way a model is prepared for casting. */
    fun unionMetal(s: Scene): Scene {
        val metal = s.objs.filter { it.mat == "metal" && !it.hidden }
        if (metal.size < 2) return s
        // everything else goes in as one soup: Csg batches the pieces that don't touch each other into single passes
        val rest = metal.drop(1).map { Studio.world(it) }
        val t = Csg.union(Studio.world(metal[0]), DoubleArray(rest.sumOf { it.size }).also { o -> var k = 0; rest.forEach { m -> System.arraycopy(m, 0, o, k, m.size); k += m.size } })
        var out = s.replace(SObj(metal[0].id, "Casting", "mesh", Studio.ringTag(metal.firstOrNull { Studio.ringUs(it) != null } ?: metal[0]), baked = Baked(t), mat = "metal"))
        metal.drop(1).forEach { out = out.remove(it.id) }
        return out.select(metal[0].id)
    }

    fun cutAll(s: Scene): Scene {
        val target = s.objs.firstOrNull { it.mat == "metal" && !it.hidden } ?: return s
        var t = Studio.world(target)
        val cutters = s.objs.filter { it.mat == "cutter" && !it.hidden }
        val cw = cutters.map { Studio.world(it) }
        t = Csg.subtract(t, DoubleArray(cw.sumOf { it.size }).also { o -> var k = 0; cw.forEach { m -> System.arraycopy(m, 0, o, k, m.size); k += m.size } })
        var out = s.replace(SObj(target.id, target.name, "mesh", Studio.ringTag(target), baked = Baked(t), mat = "metal"))
        cutters.forEach { c -> out = out.replace(c.copy(hidden = true)) }
        return out.select(target.id)
    }

    /** A gentle sine curve along X, used as the flow path for the wave band. */
    fun wavePath(len: Double, amp: Double, waves: Int): List<Pair<Double, Double>> =
        List(waves * 8 + 1) { i -> val x = -len / 2 + len * i / (waves * 8); x to amp * kotlin.math.sin(2 * kotlin.math.PI * waves * i / (waves * 8)) }

    private val WAVE =
        Lesson(
            "Engine-turned wave band", "Goldsmithing · engine turning and forming",
            "Flow a fluted strip along a wave, then close it into a ring: the Rhino Flow workflow, on a phone.",
            listOf(
                LessonStep("Clear the scene.", "Clear scene") { Scene(metal = it.metal) },
                LessonStep("Add a fine strip 59.7 mm long (US 7 blank, as in the hammered band lesson), 1.6 mm thick and 3 mm wide.", "Add strip") {
                    it.add(SObj(0, "Strip", "strip", mapOf("w" to 59.7, "h" to 1.6, "d" to 3.0, "res" to 0.3)))
                },
                LessonStep("Cut flutes across the top with the Surface pattern modifier: 0.12 mm deep at a 0.7 mm pitch. On a guilloché lathe this is a straight-line rose engine pass.", "Add flutes") { s ->
                    s.selected?.let { o -> s.replace(o.copy(mods = o.mods + Mod("texture", 0.12, 0.7, 0.0))) } ?: s
                },
                LessonStep("Give it a curve to follow: six gentle waves, 1.2 mm either side of centre. Normally you'd draw this in the sketch pad and press 'Use the sketch as curve'.", "Set wave") { s ->
                    s.selected?.let { o -> s.replace(o.copy(path = wavePath(59.7, 1.2, 6))) } ?: s
                },
                LessonStep("Flow the strip along the wave. Local X follows the curve, so the flutes stay square to the edge the whole way.", "Flow") { s ->
                    s.selected?.let { o -> s.replace(o.copy(mods = o.mods + Mod("flow", 1.0, 0.0))) } ?: s
                },
                LessonStep("Bend it round to US 7, lowering it half the thickness so the inside lands on size.", "Bend to ring") { s ->
                    s.selected?.let { o -> s.replace(o.copy(mods = o.mods + Mod("bend", 9.46, -0.8))) } ?: s
                },
                LessonStep("Check the seam at the back in wireframe. If the wave doesn't meet itself, adjust Stretch on Flow until the ends line up: a whole number of waves always closes cleanly."),
            ),
        )

    val ALL: List<Lesson> = listOf(
        Lesson(
            "Solitaire engagement ring", "Stone setting · claw settings",
            "The classic CAD workflow: shank, stone, head, then fuse everything into one casting.",
            listOf(
                LessonStep("Start with an empty scene. CAD jewellers build from the finger outwards.", "Clear scene") { Scene(metal = it.metal) },
                LessonStep("Add a comfort-fit shank, US 7. It tapers from 2.6 mm wide at the top to 2.0 mm at the base so the head has support and the palm side stays comfortable.", "Add shank") {
                    it.add(SObj(0, "Shank", "shank", mapOf("us" to 7.0, "wTop" to 2.6, "wBot" to 2.0, "tTop" to 1.8, "tBot" to 1.5), s = "comfort"))
                },
                LessonStep("Place a 6.5 mm round brilliant (about 1 ct) above the shank. The culet must clear the finger by at least 0.5 mm.", "Add stone") {
                    val top = ringTop(7.0, 1.8)
                    it.add(SObj(0, "Centre stone", "gem", mapOf("size" to 6.5), s = "round", mat = "gem", y = top + 3.4))
                },
                LessonStep("Add six prongs. CAD prongs are made 0.5 mm taller than the crown so the setter has metal to push over.", "Add 6 prongs") { s ->
                    s.objs.lastOrNull { it.kind == "gem" }?.let { g -> s.addAll(Studio.kitOn(s, g, "prongs", 6)).select(g.id) } ?: s
                },
                LessonStep("Tie the prongs together with a gallery rail under the girdle. It stops prongs splaying and lets light in.", "Add gallery") { s ->
                    s.objs.lastOrNull { it.kind == "gem" }?.let { g -> s.addAll(Studio.gemKit(g, "gallery")).select(g.id) } ?: s
                },
                LessonStep("Prongs must reach down into the shank. Select a prong, Move mode with the Y axis, and check it overlaps the band. Then fuse every metal part into one solid: a casting must be one piece.", "Union metal", ::unionMetal),
                LessonStep("Tap 'walls' under the viewport. Red is under 0.5 mm: too thin to cast reliably. Orange and yellow are worth a second look."),
                LessonStep("Export the metal STL with 1.5% shrinkage for a resin print and cast. The stone stays out of the file; the setter adds it after polishing."),
            ),
        ),
        Lesson(
            "Pavé band", "Stone setting · pavé and bead setting",
            "Lay a field of small stones across a wide band, then cut their seats in one go.",
            listOf(
                LessonStep("Clear the scene.", "Clear scene") { Scene(metal = it.metal) },
                LessonStep("Add a flat-profile band 5 mm wide and 1.8 mm thick: pavé needs depth for the seats plus 0.4 mm of metal under them.", "Add band") {
                    it.add(SObj(0, "Band", "shank", mapOf("us" to 7.0, "wTop" to 5.0, "wBot" to 4.0, "tTop" to 1.9, "tBot" to 1.6), s = "flat"))
                },
                LessonStep("Set the stone brush to round, 1.3 mm, with seat cutters on. Select the band, choose Top view, and press 'Pavé field from this view'. Each stone is placed square to the surface with a 0.15 mm gap, the minimum for beads to be raised between stones."),
                LessonStep("Remove any stones that hang over the edges (select, Delete). Leave at least 0.3 mm of metal from the stone to the band edge."),
                LessonStep("Cut every seat at once.", "Cut seats", ::cutAll),
                LessonStep("Raise the beads. A setter cuts a sliver of metal up from each gap with a graver and rounds it over the girdles with a beading tool; in CAD each pair of neighbouring stones gets one shared bead.", "Raise beads") { s ->
                    s.addAll(Studio.paveBeads(s.objs.filter { it.mat == "gem" && !it.hidden }))
                },
                LessonStep("Fuse the beads into the band so the casting is one piece.", "Union metal", ::unionMetal),
                LessonStep("Use section view on X to look at a seat in cross-section: you should see the girdle ledge and the cone for the pavilion with a through-hole for light and cleaning."),
            ),
        ),
        Lesson(
            "Hammered stacking band", "Silversmithing · forging and texturing",
            "Model the strip flat the way you'd cut it from sheet, texture it, then bend it round.",
            listOf(
                LessonStep("Clear the scene.", "Clear scene") { Scene(metal = it.metal) },
                LessonStep("A US 7 ring has a 17.32 mm inside diameter. Blank length is measured along the middle of the wall: (ID + thickness) × π = (17.32 + 1.7) × π ≈ 59.7 mm. Add a fine strip that long, 1.7 mm thick and 4 mm wide.", "Add strip") {
                    it.add(SObj(0, "Strip", "strip", mapOf("w" to 59.7, "h" to 1.7, "d" to 4.0, "res" to 0.4)))
                },
                LessonStep("Soften the sharp edges slightly, as you would with a file and emery.", "Soften") { s -> s.selected?.let { o -> s.replace(o.copy(mods = o.mods + Mod("smooth", 2.0, 0.3))) } ?: s },
                LessonStep("Add the planishing texture: 0.09 mm deep facets about 1.3 mm across, like a polished planishing hammer.", "Hammer") { s -> s.selected?.let { o -> s.replace(o.copy(mods = o.mods + Mod("hammer", 0.09, 1.3))) } ?: s },
                LessonStep("Bend it round. The bend radius is the mid-wall radius, (ID + thickness) / 2 ≈ 9.51 mm, with the strip lowered by half its thickness so the inside lands exactly on size: the same reasoning as cutting a blank.", "Bend to ring") { s -> s.selected?.let { o -> s.replace(o.copy(mods = o.mods + Mod("bend", 9.51, -0.85))) } ?: s },
                LessonStep("Check the weight readout in silver and gold: hammered bands are a popular first commission because the metal cost is predictable."),
                LessonStep("Add a message inside. On a hand-made band you'd stamp or engrave it flat before bending; in CAD the lettering is wrapped to the inside and cut 0.3 mm deep.", "Engrave inside") { s ->
                    s.objs.firstOrNull { it.mat == "metal" && Studio.ringUs(it) != null }?.let { b -> Studio.inscription(b, "ALWAYS")?.let { s.add(it).select(b.id) } } ?: s
                },
                LessonStep("Cut the lettering into the band.", "Cut lettering", ::cutAll),
            ),
        ),
        Lesson(
            "Filigree medallion", "Filigree · frames, scrolls and granules",
            "Traditional filigree is a frame filled with scrolls. Model it the same way, part by part.",
            listOf(
                LessonStep("Clear the scene.", "Clear scene") { Scene(metal = it.metal) },
                LessonStep("The frame is heavier twisted wire: it carries the piece. Add a 10 mm radius rope frame.", "Add frame") { it.add(SObj(0, "Frame", "rope", mapOf("R" to 10.0), y = 10.6)) },
                LessonStep("Scrolls are lighter flattened wire. Add one scroll and repeat it six times round the centre with a polar array.", "Add scrolls") {
                    it.add(SObj(0, "Scrolls", "scroll", mapOf("size" to 6.0, "turns" to 2.0, "wire" to 0.3), y = 10.6, rx = 90.0, mods = listOf(Mod("polar", 6.0, 5.2, 360.0, 1))))
                },
                LessonStep("A granule hides the meeting point in the centre.", "Add granule") { it.add(SObj(0, "Granule", "bead", mapOf("r" to 1.0), y = 9.6)) },
                LessonStep("Add a jump ring to hang it.", "Add jump ring") { it.add(SObj(0, "Jump ring", "jumpring", mapOf("id" to 3.0, "wire" to 0.8), y = 23.2, ry = 90.0)) },
                LessonStep("Every scroll must touch the frame or its neighbour, just as every wire must touch for sweat soldering. Fuse it all.", "Union metal", ::unionMetal),
            ),
        ),
        Lesson(
            "Engraved signet", "Engraving · lettering and seals",
            "A signet face with sunk lettering: subtract the letters from the face.",
            listOf(
                LessonStep("Clear the scene.", "Clear scene") { Scene(metal = it.metal) },
                LessonStep("Add a heavy shank.", "Add shank") { it.add(SObj(0, "Shank", "shank", mapOf("us" to 9.0, "wTop" to 6.0, "wBot" to 3.0, "tTop" to 2.4, "tBot" to 1.8), s = "D-shape")) },
                LessonStep("Add an oval face plate 14 × 12 mm, 2.5 mm thick, sitting on top of the band.", "Add face") {
                    it.add(SObj(0, "Face", "plate", mapOf("l" to 12.0, "w" to 14.0, "t" to 2.5, "bevel" to 0.5), s = "oval", y = ringTop(9.0, 2.4) - 0.6))
                },
                LessonStep("Add lettering 3 mm high, then lay it on the face: rotate X −90 so it lies flat and drop it onto the face. Edit the text in the object panel.", "Add letters") {
                    val y = ringTop(9.0, 2.4) - 0.6 + 2.5
                    it.add(SObj(0, "Monogram", "text", mapOf("h" to 3.0, "wire" to 0.3), s = "LX", rx = -90.0, y = y - 0.35, z = 1.5))
                },
                LessonStep("Select the face, then in Operations choose Subtract and tap the lettering. Use Union instead for raised letters. Seal engraving is cut mirror-reversed so it reads correctly in wax: use Scale X −1 first."),
            ),
        ),
        WAVE,
        Lesson(
            "Bezel-set cabochon pendant", "Stone setting · bezel and tube setting",
            "The oldest setting there is: a strip of fine metal wrapped round the stone and pushed over its dome.",
            listOf(
                LessonStep("Clear the scene.", "Clear scene") { Scene(metal = it.metal) },
                LessonStep("Cut the back plate first: an oval 15.5 × 12.5 mm from 0.7 mm sheet. It is 3.5 mm bigger than the stone so there's a ledge for the bezel to stand on.", "Add back plate") {
                    it.add(SObj(0, "Back plate", "plate", mapOf("l" to 15.5, "w" to 12.5, "t" to 0.7, "bevel" to 0.2), s = "oval"))
                },
                LessonStep("Lay a 12 × 9 mm oval cabochon flat on the plate. Cabochons have no pavilion to seat, so the stone rests on the back plate.", "Add cabochon") {
                    it.add(SObj(0, "Cabochon", "gem", mapOf("size" to 12.0), s = "cabochon", mat = "gem", gem = 0, y = 0.7 + 0.68))
                },
                LessonStep("Wrap the bezel: fine silver or 22k, 0.5 mm thick, sunk 0.1 mm into the plate where the solder will run. Only the bottom third of the dome is covered: enough to hold, and the pusher needs metal to move.", "Add bezel") { s ->
                    s.objs.lastOrNull { it.kind == "gem" }?.let { g ->
                        val k = Studio.gemKit(g, "bezel").first()
                        s.add(k.copy(y = 0.6, p = k.p + ("h" to 2.2))).select(g.id)
                    } ?: s
                },
                LessonStep("Open the readouts: the bench cut list gives the bezel strip length to cut. Measure it with a strip of paper round the real stone too: cabochons vary.", null),
                LessonStep("Add a bail: a 3 mm jump ring from 0.9 mm wire, overlapping the plate edge by 0.6 mm so the solder joint has contact.", "Add bail") {
                    it.add(SObj(0, "Bail", "jumpring", mapOf("id" to 3.0, "wire" to 0.9), z = -7.75 - 2.4 + 0.6, y = 0.35, ry = 90.0))
                },
                LessonStep("Fuse the metal into one piece for casting, or keep the parts separate if you're fabricating it.", "Union metal", ::unionMetal),
            ),
        ),
        Lesson(
            "Full eternity band", "Stone setting · shared-claw and pavé",
            "One stone, one seat cutter and a polar array do the work of twenty-six hand-placed stones.",
            listOf(
                LessonStep("Clear the scene.", "Clear scene") { Scene(metal = it.metal) },
                LessonStep("Add a flat band, US 6.5, 3 mm wide and 2 mm thick all round. An eternity band can't be resized afterwards, so the size is fixed now.", "Add band") {
                    it.add(SObj(0, "Band", "shank", mapOf("us" to 6.5, "wTop" to 3.0, "wBot" to 3.0, "tTop" to 2.0, "tBot" to 2.0), s = "flat"))
                },
                LessonStep("Work out the count. The outside circumference is (ID + 2 × thickness) × π ≈ 66.9 mm. Each 2.2 mm stone needs 0.25 mm for the claw between it and the next, so 66.9 ÷ 2.45 = 27.3: round down to 26 so the gaps stay even.", "Add 26 stones") { s ->
                    val rOut = Geo3D.ringId(6.5) / 2 + 2.0
                    s.add(SObj(0, "Eternity stones", "gem", mapOf("size" to 2.2), s = "round", mat = "gem", mods = listOf(Mod("polar", 26.0, rOut - 0.2, 360.0, 2))))
                },
                LessonStep("The girdle sits 0.2 mm under the surface so there's metal to raise beads or push claws over. Add one seat cutter and give it the same polar array: every seat lines up with its stone.", "Add cutters") { s ->
                    s.objs.lastOrNull { it.kind == "gem" }?.let { g -> s.addAll(Studio.gemKit(g.copy(mods = emptyList()), "cutter").map { it.copy(mods = g.mods) }).select(g.id) } ?: s
                },
                LessonStep("Cut all 26 seats in one subtraction.", "Cut seats", ::cutAll),
                LessonStep("Open the readouts: the stone schedule should read 26 × 2.20 mm and about 1 ct in total, with no clashes, and the finger clearance check stays quiet because the culets are over 0.5 mm above the finger."),
            ),
        ),
    )
}
